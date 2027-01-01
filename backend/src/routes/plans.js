const { z } = require('zod');
const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');
const { getOwnedGym } = require('../lib/gymAccess');

const router = express.Router();

// GET /plans/gym/:gymId — public: the fee plans a gym offers
router.get('/gym/:gymId', async (req, res) => {
  const plans = await prisma.membershipPlan.findMany({
    where: { gymId: req.params.gymId },
    orderBy: { pricePaise: 'asc' },
  });
  res.json(plans);
});

// POST /plans — the gym's owner adds a fee plan
router.post('/', requireAuth, requireRole('OWNER'), async (req, res) => {
  const input = z.object({
    gymId: z.string().min(1).max(100),
    name: z.string().trim().min(1).max(80),
    price: z.number().min(0).max(21474836.47).multipleOf(0.01),
    durationDays: z.number().int().min(1).max(3650).default(30),
    perks: z.string().max(1000).nullish(),
  }).strict().safeParse(req.body);
  if (!input.success) return res.status(400).json({ error: 'Invalid plan, price or duration' });
  const { gymId, name, price, durationDays, perks } = input.data;

  const gym = await getOwnedGym(req.user.id, gymId);
  if (!gym) return res.status(403).json({ error: 'You can only add plans to your own gym' });

  const plan = await prisma.membershipPlan.create({
    data: {
      gymId,
      name: String(name).trim(),
      pricePaise: Math.round(price * 100),
      durationDays,
      perks: perks || null,
    },
  });
  res.status(201).json(plan);
});

module.exports = router;
