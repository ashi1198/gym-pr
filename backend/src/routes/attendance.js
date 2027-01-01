const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');
const { getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// POST /attendance/check-in
// Body: { gymId } — the gymId is what the gym's QR code encodes; the member is
// taken from the JWT so a scanned QR can't be used to check someone else in.
// You must hold an active, unexpired membership at that gym.
router.post('/check-in', requireAuth, async (req, res) => {
  const gymId = req.body?.gymId;
  if (typeof gymId !== 'string' || !/^[A-Za-z0-9_-]{1,100}$/.test(gymId)) {
    return res.status(400).json({ error: 'Valid gymId required' });
  }
  const memberId = req.user.id;
  const [status, result] = await prisma.$transaction(async tx => {
    await tx.$queryRaw`SELECT id FROM "Membership" WHERE "gymId" = ${gymId} AND "memberId" = ${memberId} FOR UPDATE`;
    const member = await tx.membership.findUnique({ where: { gymId_memberId: { gymId, memberId } } });
    const scannedAt = new Date();
    if (!member || member.status !== 'active' || member.startDate > scannedAt ||
        (member.endDate && member.endDate <= scannedAt)) {
      return [403, { error: 'An active membership is required to check in' }];
    }
    const gym = await tx.gym.findUnique({ where: { id: gymId } });
    const localDay = new Intl.DateTimeFormat('sv-SE', { timeZone: gym.timeZone || 'UTC' }).format(scannedAt);
    const where = { gymId, memberId, localDay };
    const previous = await tx.attendance.findFirst({ where });
    if (previous) return [200, { ...previous, alreadyCheckedIn: true }];
    const record = await tx.attendance.create({ data: { ...where, scannedAt } });
    return [201, { ...record, alreadyCheckedIn: false }];
  });
  res.status(status).json(result);
});

// GET /attendance/me?gymId=... — my recent check-ins
router.get('/me', requireAuth, async (req, res) => {
  const { gymId } = req.query;
  const records = await prisma.attendance.findMany({
    where: { memberId: req.user.id, ...(gymId ? { gymId: String(gymId) } : {}) },
    orderBy: { scannedAt: 'desc' },
    take: 120,
  });
  res.json(records);
});

// GET /attendance/gym/:gymId?from=&to= — owner view of check-ins
router.get('/gym/:gymId', requireAuth, requireRole('OWNER'), async (req, res) => {
  const gym = await getOwnedGym(req.user.id, req.params.gymId);
  if (!gym) return res.status(403).json({ error: 'Not your gym' });

  const { from, to } = req.query;
  if ([from, to].some(x => x !== undefined && (typeof x !== 'string' || !Number.isFinite(Date.parse(x))))) {
    return res.status(400).json({ error: 'Invalid attendance date' });
  }
  const records = await prisma.attendance.findMany({
    where: {
      gymId: gym.id,
      ...(req.query.today === 'true' && {
        localDay: new Intl.DateTimeFormat('sv-SE', { timeZone: gym.timeZone || 'UTC' }).format(new Date()),
      }),
      ...(from || to
        ? {
            scannedAt: {
              ...(from ? { gte: new Date(from) } : {}),
              ...(to ? { lte: new Date(to) } : {}),
            },
          }
        : {}),
    },
    include: { member: { select: { id: true, name: true } } },
    orderBy: { scannedAt: 'desc' },
    take: 200,
  });
  res.json(records);
});

module.exports = router;
