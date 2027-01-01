const { z } = require('zod');
const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');

const router = express.Router();

// Public gym listings expose counts only. Individual results belong on
// the authenticated leaderboard, including when a gym has just one member.
async function decorate(gyms) {
  if (!gyms.length) return [];
  const now = new Date();
  const counts = await prisma.membership.groupBy({
    by: ['gymId'],
    where: { gymId: { in: gyms.map(g => g.id) }, status: 'active', startDate: { lte: now }, OR: [{ endDate: null }, { endDate: { gt: now } }] },
    _count: { _all: true },
  });
  const countBy = new Map(counts.map(c => [c.gymId, c._count._all]));
  return gyms.map(({ ownerId, bookingCapacity, ...g }) => ({ ...g, memberCount: countBy.get(g.id) || 0, topPr: null }));
}

// POST /gyms — owner creates an additional gym under their account
router.post('/', requireAuth, requireRole('OWNER'), async (req, res) => {
  const input = z.object({
    name: z.string().trim().min(1).max(120), address: z.string().max(300).nullish(),
    lat: z.number().min(-90).max(90).optional(), lng: z.number().min(-180).max(180).optional(),
    timeZone: z.string().max(80).default('UTC'),
  }).strict().safeParse(req.body);
  if (!input.success) return res.status(400).json({ error: 'Invalid gym' });
  const { name, address, lat, lng, timeZone } = input.data;
  try { new Intl.DateTimeFormat('en', { timeZone }); } catch {
    return res.status(400).json({ error: 'Invalid time zone' });
  }
  const gym = await prisma.gym.create({
    data: { name, address, lat, lng, timeZone, ownerId: req.user.id },
  });
  res.status(201).json(gym);
});

// GET /gyms/mine — gyms owned by the logged-in owner (must come before /:id)
router.get('/mine', requireAuth, requireRole('OWNER'), async (req, res) => {
  const gyms = await prisma.gym.findMany({ where: { ownerId: req.user.id }, orderBy: { createdAt: 'asc' } });
  res.json(await decorate(gyms));
});

// GET /gyms/:id — one gym with its fee plans
router.get('/:id', async (req, res) => {
  const gym = await prisma.gym.findUnique({
    where: { id: req.params.id },
    include: { plans: { orderBy: { pricePaise: 'asc' } } },
  });
  if (!gym) return res.status(404).json({ error: 'Gym not found' });
  const [decorated] = await decorate([gym]);
  res.json(decorated);
});

// Cursor is the last returned gym ID. The client keeps the same search and location.
const number = z.string().trim().min(1).max(30).pipe(z.coerce.number());
router.get('/', async (req, res) => {
  const input = z.object({
    search: z.string().trim().max(100).default(''),
    after: z.string().regex(/^[a-zA-Z0-9_-]{1,100}$/).optional(),
    limit: z.string().regex(/^(?:[1-9]|[1-9][0-9]|100)$/).default('50'),
    lat: number.pipe(z.number().min(-90).max(90)).optional(),
    lng: number.pipe(z.number().min(-180).max(180)).optional(),
    radiusKm: number.pipe(z.number().positive().max(500)).optional(),
  }).strict().safeParse(req.query);
  if (!input.success) return res.status(400).json({ error: 'Invalid gym filters' });
  const { search, after, lat, lng, radiusKm, limit } = input.data;
  if ((lat == null) !== (lng == null) || (lat == null && radiusKm != null)) {
    return res.status(400).json({ error: 'Provide both coordinates' });
  }
  const take = Number(limit);
  let rows;
  if (lat == null) {
    const literal = search.replace(/[\\%_]/g, '\\$&');
    const contains = { contains: literal, mode: 'insensitive' };
    rows = await prisma.gym.findMany({
      where: search ? { OR: [{ name: contains }, { address: contains }] } : {},
      orderBy: [{ name: 'asc' }, { id: 'asc' }],
      ...(after && { cursor: { id: after }, skip: 1 }), take: take + 1,
    });
  } else {
    const radius = radiusKm ?? 15;
    // Bounding latitude narrows the indexed range. Exact spherical distance handles the date line.
    rows = await prisma.$queryRaw`
      WITH nearby AS (
        SELECT *, 6371 * acos(least(1.0, greatest(-1.0,
          sin(radians(lat)) * sin(radians(${lat}::float8)) +
          cos(radians(lat)) * cos(radians(${lat}::float8)) * cos(radians(lng - ${lng}::float8))
        ))) AS "distanceKm"
        FROM "Gym" WHERE lat BETWEEN ${lat - radius / 110} AND ${lat + radius / 110} AND lng IS NOT NULL
        AND (strpos(lower(name), lower(${search})) > 0 OR strpos(lower(address), lower(${search})) > 0)
      )
      SELECT * FROM nearby WHERE "distanceKm" <= ${radius}
        AND (${after ?? null}::text IS NULL OR ("distanceKm", id) >
          (SELECT "distanceKm", id FROM nearby WHERE id = ${after ?? null}))
      ORDER BY "distanceKm", id LIMIT ${take + 1}`;
  }
  if (rows.length > take) res.set('X-Next-Cursor', rows[take - 1].id);
  res.json(await decorate(rows.slice(0, take)));
});

module.exports = router;
