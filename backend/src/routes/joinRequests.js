const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');
const { getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// POST /join-requests — a member asks to join a gym (owner approves later)
router.post('/', requireAuth, async (req, res) => {
  const { gymId, planId } = req.body || {};
  if (typeof gymId !== 'string' || !gymId || (planId != null && typeof planId !== 'string')) {
    return res.status(400).json({ error: 'Invalid gym or plan' });
  }

  const gym = await prisma.gym.findUnique({ where: { id: gymId } });
  if (!gym) return res.status(404).json({ error: 'Gym not found' });
  if (gym.ownerId === req.user.id) return res.status(400).json({ error: 'You own this gym' });

  if (planId) {
    const plan = await prisma.membershipPlan.findUnique({ where: { id: planId } });
    if (!plan || plan.gymId !== gymId) return res.status(400).json({ error: 'That plan does not belong to this gym' });
  }

  const existingMembership = await prisma.membership.findUnique({
    where: { gymId_memberId: { gymId, memberId: req.user.id } },
  });
  if (existingMembership && existingMembership.status === 'active') {
    return res.status(409).json({ error: 'You are already a member of this gym' });
  }

  const pending = await prisma.joinRequest.findFirst({
    where: { gymId, memberId: req.user.id, status: 'PENDING' },
  });
  if (pending) return res.status(409).json({ error: 'You already have a pending request for this gym' });

  const request = await prisma.joinRequest.create({
    data: { gymId, memberId: req.user.id, planId: planId || null },
  });
  res.status(201).json(request);
});

// GET /join-requests/me — my requests and their status
router.get('/me', requireAuth, async (req, res) => {
  const requests = await prisma.joinRequest.findMany({
    where: { memberId: req.user.id },
    include: { gym: true, plan: true },
    orderBy: { createdAt: 'desc' },
  });
  res.json(requests);
});

// GET /join-requests/gym/:gymId — owner: pending requests for their gym
router.get('/gym/:gymId', requireAuth, requireRole('OWNER'), async (req, res) => {
  const gym = await getOwnedGym(req.user.id, req.params.gymId);
  if (!gym) return res.status(403).json({ error: 'Not your gym' });

  const requests = await prisma.joinRequest.findMany({
    where: { gymId: gym.id, status: 'PENDING' },
    include: {
      member: { select: { id: true, name: true } },
      plan: true,
    },
    orderBy: { createdAt: 'asc' },
  });
  res.json(requests);
});

async function loadOwnedRequest(req, res) {
  const request = await prisma.joinRequest.findUnique({ where: { id: req.params.id }, include: { plan: true } });
  if (!request) {
    res.status(404).json({ error: 'Request not found' });
    return null;
  }
  const gym = await getOwnedGym(req.user.id, request.gymId);
  if (!gym) {
    res.status(403).json({ error: 'Not your gym' });
    return null;
  }
  if (request.status !== 'PENDING') {
    res.status(409).json({ error: `Request was already ${request.status.toLowerCase()}` });
    return null;
  }
  return request;
}

// PATCH /join-requests/:id/approve — creates the membership
router.patch('/:id/approve', requireAuth, requireRole('OWNER'), async (req, res) => {
  const request = await loadOwnedRequest(req, res);
  if (!request) return;

  const days = request.plan ? request.plan.durationDays : 30;
  const endDate = new Date(Date.now() + days * 86400000);
  const membershipData = {
    planType: request.plan ? request.plan.name : 'Standard',
    feePaise: request.plan?.pricePaise ?? 0,
    planId: request.planId,
    startDate: new Date(),
    endDate,
    status: 'active',
  };

  const [updated] = await prisma.$transaction([
    prisma.joinRequest.update({
      where: { id: request.id, status: 'PENDING' },
      data: { status: 'APPROVED', decidedAt: new Date() },
    }),
    prisma.membership.upsert({
      where: { gymId_memberId: { gymId: request.gymId, memberId: request.memberId } },
      update: membershipData,
      create: { gymId: request.gymId, memberId: request.memberId, ...membershipData },
    }),
  ]);
  res.json(updated);
});

// PATCH /join-requests/:id/reject
router.patch('/:id/reject', requireAuth, requireRole('OWNER'), async (req, res) => {
  const request = await loadOwnedRequest(req, res);
  if (!request) return;
  const updated = await prisma.joinRequest.update({
    where: { id: request.id, status: 'PENDING' },
    data: { status: 'REJECTED', decidedAt: new Date() },
  });
  res.json(updated);
});

module.exports = router;
