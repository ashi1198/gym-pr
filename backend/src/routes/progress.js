const express = require('express');
const prisma = require('../lib/prisma');
const { requireAuth } = require('../middleware/auth');
const { computeProgress, computeGymRanks } = require('../lib/progress');

const router = express.Router();

// GET /progress/me — points, league, streak and achievements for the logged-in member.
// Everything is computed from existing PR + attendance rows, so there is no
// separate points table to keep in sync.
router.get('/me', requireAuth, async (req, res) => {
  const userId = req.user.id;

  const [prRecords, attendance] = await Promise.all([
    prisma.prRecord.findMany({
      where: { memberId: userId },
      include: { exercise: { select: { id: true, name: true, unit: true } } },
      orderBy: { recordedAt: 'asc' },
    }),
    prisma.attendance.findMany({ where: { memberId: userId }, select: { localDay: true, gym: { select: { timeZone: true } } }, orderBy: { scannedAt: 'desc' } }),
  ]);

  // Return one best per competitor, gym and exercise from Postgres.
  const exerciseIds = [...new Set(prRecords.map(r => r.exerciseId))];
  const groups = exerciseIds.length ? await prisma.prRecord.groupBy({
    by: ['memberId', 'gymId', 'exerciseId'],
    where: { exerciseId: { in: exerciseIds }, gymId: { not: null } },
    _max: { value: true },
  }) : [];
  const records = groups.map(({ _max, ...key }) => ({ ...key, value: _max.value }));
  const ranks = computeGymRanks({ userId, records });
  // A travelling member's most recent gym defines "today" for the streak.
  const timeZone = attendance[0]?.gym?.timeZone || 'UTC';
  const today = new Intl.DateTimeFormat('sv-SE', { timeZone }).format(new Date());
  const progress = computeProgress({
    prRecords,
    attendanceDates: attendance.map((a) => a.localDay),
    ranks, now: new Date(today + "T12:00:00"),
  });
  res.json(progress);
});

module.exports = router;
