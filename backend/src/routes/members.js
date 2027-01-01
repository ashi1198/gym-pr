const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');
const { getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// POST /members/enroll — a gym's owner adds an existing user as a member directly
// (members normally join through /join-requests instead)
router.post('/enroll', requireAuth, requireRole('OWNER'), async (req, res) => {
  const { gymId, memberId, planType, feeAmount, endDate } = req.body || {};
  if (typeof gymId !== 'string' || typeof memberId !== 'string' || typeof planType !== 'string' ||
      !planType.trim() || !Number.isFinite(feeAmount) || feeAmount < 0 || feeAmount > 21474836.47 ||
      Math.round(feeAmount * 100) / 100 !== feeAmount || (endDate && !Number.isFinite(Date.parse(endDate)))) {
    return res.status(400).json({ error: 'Invalid membership' });
  }
  const gym = await getOwnedGym(req.user.id, gymId);
  if (!gym) return res.status(403).json({ error: 'Not your gym' });

  const membership = await prisma.membership.create({
    data: { gymId, memberId, planType, feePaise: Math.round(feeAmount * 100), endDate },
  });

  res.status(201).json(membership);
});

// GET /members/gym/:gymId — owner: list members of their gym
router.get('/gym/:gymId', requireAuth, requireRole('OWNER'), async (req, res) => {
  const gym = await getOwnedGym(req.user.id, req.params.gymId);
  if (!gym) return res.status(403).json({ error: 'Not your gym' });
  const memberships = await prisma.membership.findMany({
    where: { gymId: gym.id },
    include: { member: { select: { id: true, name: true } } },
  });
  res.json(memberships);
});

// GET /members/me/memberships — a member's own memberships across gyms
router.get('/me/memberships', requireAuth, async (req, res) => {
  const memberships = await prisma.membership.findMany({
    where: { memberId: req.user.id },
    include: { gym: true },
  });
  res.json(memberships);
});

module.exports = router;
