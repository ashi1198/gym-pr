const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth } = require('../middleware/auth');
const { getActiveMembership, getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// Optional gym and proof. Serialize personal best updates even for solo records.
router.post('/', requireAuth, async (req, res) => {
  const { z } = require('zod');
  const id = z.string().regex(/^[A-Za-z0-9_-]{1,100}$/);
  const input = z.object({
    exerciseId: id, gymId: id.nullish(), proofId: z.string().uuid().nullish(),
    videoUrl: z.literal('none').optional(), value: z.number().positive().max(1000000),
  }).strict().safeParse(req.body);
  if (!input.success) return res.status(400).json({ error: 'Invalid record or proof' });
  const { exerciseId, gymId = null, proofId, value } = input.data;
  const memberId = req.user.id;
  const [status, result] = await prisma.$transaction(async tx => {
    await tx.$queryRaw`SELECT id FROM "User" WHERE id = ${memberId} FOR UPDATE`;
    if (gymId) {
      await tx.$queryRaw`SELECT id FROM "Membership" WHERE "memberId" = ${memberId} AND "gymId" = ${gymId} FOR SHARE`;
      const gym = await tx.gym.findUnique({ where: { id: gymId } });
      const m = await tx.membership.findUnique({ where: { gymId_memberId: { gymId, memberId } } });
      const now = new Date();
      if (gym?.ownerId !== memberId && (!m || m.status !== 'active' || m.startDate > now ||
          (m.endDate && m.endDate <= now))) return [403, { error: 'Active gym membership required' }];
    }
    const exercise = await tx.exercise.findUnique({ where: { id: exerciseId } });
    if (!exercise || (exercise.unit === 'REPS' && !Number.isInteger(value))) {
      return [400, { error: 'Unknown exercise or invalid repetitions' }];
    }
    const best = await tx.prRecord.aggregate({ where: { memberId, exerciseId }, _max: { value: true } });
    const previousBest = best._max.value;
    if (previousBest !== null && value <= previousBest) {
      return [400, { error: `That doesn't beat your current best of ${previousBest} on ${exercise.name}` }];
    }
    if (proofId) {
      const proof = await tx.proof.findFirst({
        where: { id: proofId, authorId: memberId, record: null, createdAt: { gt: new Date(Date.now() - 86400000) } },
        select: { id: true },
      });
      if (!proof) return [400, { error: 'Missing, expired or previously attached proof' }];
    }
    const record = await tx.prRecord.create({
      data: { memberId, exerciseId, gymId, value, proofId },
      select: { id: true, exerciseId: true, gymId: true, recordedAt: true, value: true },
    });
    return [201, { ...record, previousBest, evidenceStatus: proofId ? 'PENDING' : 'NONE' }];
  });
  res.status(status).json(result);
});

// Group in Postgres before limiting. Rank labels preserve the Android DTO
// without disclosing another athlete's identity, gym or proof location.
router.get('/leaderboard', requireAuth, async (req, res) => {
  const { exerciseId, gymId, limit = '50' } = req.query;
  const validId = value => typeof value === 'string' && /^[a-zA-Z0-9_-]{1,100}$/.test(value);
  if (!validId(exerciseId) || (gymId !== undefined && !validId(gymId)) ||
      typeof limit !== 'string' || !/^(?:[1-9]|[1-4][0-9]|50)$/.test(limit)) {
    return res.status(400).json({ error: 'Provide a valid exercise, optional gym and limit from 1 to 50' });
  }
  if (gymId && !(await getOwnedGym(req.user.id, gymId)) &&
      !(await getActiveMembership(req.user.id, gymId))) {
    return res.status(403).json({ error: 'Active membership or gym ownership required' });
  }

  const best = await prisma.prRecord.groupBy({
    by: ['memberId'],
    where: { exerciseId, ...(gymId ? { gymId } : {}) },
    _max: { value: true },
    orderBy: [{ _max: { value: 'desc' } }, { memberId: 'asc' }],
    take: Number(limit),
  });
  res.json(best.map((row, index) => {
    const label = 'Athlete ' + (index + 1);
    const id = 'rank-' + (index + 1);
    const memberId = row.memberId === req.user.id ? req.user.id : id;
    return { id, memberId, value: row._max.value, videoUrl: '', member: { id: memberId, name: label }, gym: null };
  }));
});

router.get('/member/:memberId', requireAuth, async (req, res) => {
  if (req.params.memberId !== req.user.id) {
    return res.status(403).json({ error: 'Record history is private' });
  }
  const records = await prisma.prRecord.findMany({
    where: { memberId: req.user.id },
    select: {
      id: true, exerciseId: true, gymId: true, value: true, recordedAt: true,
      proof: { select: { status: true } }, exercise: true, gym: { select: { id: true, name: true } },
    },
    orderBy: [{ recordedAt: 'desc' }, { id: 'asc' }],
  });
  res.json(records.map(({ proof, ...row }) => ({ ...row, evidenceStatus: proof?.status ?? 'NONE' })));
});

module.exports = router;
