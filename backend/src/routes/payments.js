const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');
const { getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// Payment simulation is confined to the test process. No client or owner can settle an order.
router.post('/initiate', requireAuth, async (req, res) => {
  if (process.env.NODE_ENV !== 'test') return res.status(503).json({ error: 'Online payment is not enabled' });
  const gymId = req.body?.gymId;
  if (typeof gymId !== 'string' || !gymId) return res.status(400).json({ error: 'gymId required' });
  const memberId = req.user.id;
  const [status, data] = await prisma.$transaction(async tx => {
    await tx.$queryRaw`SELECT id FROM "Membership" WHERE "gymId" = ${gymId} AND "memberId" = ${memberId} FOR UPDATE`;
    const m = await tx.membership.findUnique({ where: { gymId_memberId: { gymId, memberId } } });
    if (!m || m.status !== 'active') return [403, { error: 'Membership required' }];
    const plan = m.planId && await tx.membershipPlan.findUnique({ where: { id: m.planId } });
    if (!plan || plan.gymId !== gymId || m.feePaise <= 0 || plan.pricePaise !== m.feePaise) {
      return [409, { error: 'Membership plan needs review' }];
    }
    const pending = await tx.payment.findFirst({ where: { memberId, gymId, status: 'pending' } });
    if (pending) return [200, pending];
    return [201, await tx.payment.create({ data: {
      gymId, memberId, amountPaise: m.feePaise, planId: plan.id, durationDays: plan.durationDays,
      method: 'sandbox', status: 'pending',
    } })];
  });
  res.status(status).json(data);
});

router.post('/:id/confirm', requireAuth, (req, res) =>
  res.status(403).json({ error: 'Payment confirmation is provider-only' }));

// GET /payments/me
router.get('/me', requireAuth, async (req, res) => {
  const payments = await prisma.payment.findMany({
    where: { memberId: req.user.id },
    orderBy: { createdAt: 'desc' },
    take: 50,
  });
  res.json(payments);
});

// GET /payments/gym/:gymId — owner view of fee payments
router.get('/gym/:gymId', requireAuth, requireRole('OWNER'), async (req, res) => {
  const gym = await getOwnedGym(req.user.id, req.params.gymId);
  if (!gym) return res.status(403).json({ error: 'Not your gym' });
  const payments = await prisma.payment.findMany({
    where: { gymId: gym.id },
    include: { member: { select: { id: true, name: true } } },
    orderBy: { createdAt: 'desc' },
    take: 100,
  });
  res.json(payments);
});

module.exports = router;
