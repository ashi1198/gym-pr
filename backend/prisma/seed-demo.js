// Fills the database with demo gyms, plans, members, PRs and attendance so every
// screen has something to show.  Run:  npm run seed:demo
// Safe to re-run: it first removes any earlier demo data (every demo account
// uses an @gympr.app email) and recreates it.
require('dotenv').config();
const { PrismaClient } = require('@prisma/client');
const bcrypt = require('bcryptjs');

const prisma = new PrismaClient();
const DOMAIN = '@gympr.app';

const EXERCISES = [
  { name: 'Pushups (1 min)', category: 'bodyweight', unit: 'REPS' },
  { name: 'Pushups (2 min)', category: 'bodyweight', unit: 'REPS' },
  { name: 'Pullups', category: 'bodyweight', unit: 'REPS' },
  { name: 'Deadlift', category: 'strength', unit: 'WEIGHT_KG' },
  { name: 'Bench Press', category: 'strength', unit: 'WEIGHT_KG' },
  { name: 'Cindy (20 min AMRAP)', category: 'conditioning', unit: 'REPS' },
];

function daysAgo(n, hour = 18) {
  const d = new Date();
  d.setDate(d.getDate() - n);
  d.setHours(hour, 0, 0, 0);
  return d;
}
const daysFromNow = (n) => new Date(Date.now() + n * 86400000);

async function cleanup() {
  const users = await prisma.user.findMany({ where: { email: { endsWith: DOMAIN } }, select: { id: true } });
  const userIds = users.map((u) => u.id);
  if (!userIds.length) return;
  const gyms = await prisma.gym.findMany({ where: { ownerId: { in: userIds } }, select: { id: true } });
  const gymIds = gyms.map((g) => g.id);
  const either = { OR: [{ memberId: { in: userIds } }, { gymId: { in: gymIds } }] };

  await prisma.prRecord.deleteMany({ where: either });
  await prisma.attendance.deleteMany({ where: either });
  await prisma.booking.deleteMany({ where: either });
  await prisma.paymentEvent.deleteMany({ where: { payment: either } });
  await prisma.payment.deleteMany({ where: either });
  await prisma.joinRequest.deleteMany({ where: either });
  await prisma.membership.deleteMany({ where: either });
  await prisma.membershipPlan.deleteMany({ where: { gymId: { in: gymIds } } });
  await prisma.gym.deleteMany({ where: { id: { in: gymIds } } });
  await prisma.user.deleteMany({ where: { id: { in: userIds } } });
}

async function main() {
  // Exercises (same list as `npm run seed`)
  const ex = {};
  for (const e of EXERCISES) {
    const row = await prisma.exercise.upsert({ where: { name: e.name }, update: {}, create: e });
    ex[e.name] = row;
  }

  await cleanup();

  const hash = {
    demo: await bcrypt.hash('demo1234', 10),
    owner: await bcrypt.hash('owner1234', 10),
  };
  const mkUser = (name, key, role = 'MEMBER', pw = 'demo') =>
    prisma.user.create({ data: { name, email: `${key}${DOMAIN}`, passwordHash: hash[pw], role } });

  const owner1 = await mkUser('Karan Singh', 'owner', 'OWNER', 'owner');
  const owner2 = await mkUser('Maya Rao', 'maya', 'OWNER', 'owner');

  const mkGym = (name, address, lat, lng, avgRating, ownerId) =>
    prisma.gym.create({ data: { name, address, lat, lng, avgRating, ownerId } });
  const iron = await mkGym('Iron District', '12 Rajpur Road, Dehradun', 30.3165, 78.0322, 4.6, owner1.id);
  const north = await mkGym('Northline Barbell', '45 Race Course, Dehradun', 30.33, 78.05, 4.3, owner2.id);
  const zone = await mkGym('FitZone Arena', '8 Ballupur Chowk, Dehradun', 30.3, 78.01, 4.1, owner2.id);

  const mkPlan = (gymId, name, price, durationDays, perks) =>
    prisma.membershipPlan.create({ data: { gymId, name, pricePaise: price * 100, durationDays, perks } });
  const ironMonthly = await mkPlan(iron.id, 'Monthly', 1200, 30, 'Full gym access, lockers');
  await mkPlan(iron.id, 'Quarterly', 3200, 90, 'Save ₹400 over monthly');
  await mkPlan(iron.id, 'Day Pass', 150, 1, 'Single visit');
  const northMonthly = await mkPlan(north.id, 'Monthly', 1500, 30, 'Barbell area, coaching');
  await mkPlan(north.id, 'Annual', 12000, 365, 'Best value');
  const zoneMonthly = await mkPlan(zone.id, 'Monthly', 900, 30, 'Cardio + weights');
  await mkPlan(zone.id, 'Quarterly', 2400, 90, null);

  // Members
  const demo = await mkUser('Ashish (demo)', 'demo');
  const rohan = await mkUser('Rohan M.', 'rohan');
  const priya = await mkUser('Priya S.', 'priya');
  const dev = await mkUser('Dev K.', 'dev');
  const sana = await mkUser('Sana R.', 'sana');
  const arjun = await mkUser('Arjun T.', 'arjun');
  const meera = await mkUser('Meera L.', 'meera');
  const newbie = await mkUser('Neha (new)', 'newbie');

  const mkMembership = (gym, plan, user, endDate) =>
    prisma.membership.create({
      data: {
        gymId: gym.id,
        memberId: user.id,
        planType: plan.name,
        feePaise: plan.pricePaise,
        planId: plan.id,
        startDate: daysAgo(40),
        endDate,
        status: 'active',
      },
    });
  // The demo account's fee is due in 3 days so the "Pay fee" flow is visible.
  await mkMembership(iron, ironMonthly, demo, daysFromNow(3));
  for (const u of [rohan, priya, dev, sana]) await mkMembership(iron, ironMonthly, u, daysFromNow(20));
  for (const u of [arjun, meera]) await mkMembership(north, northMonthly, u, daysFromNow(15));
  await mkMembership(zone, zoneMonthly, meera, daysFromNow(10)).catch(() => {});

  // Waiting for the owner to approve (log in as owner@gympr.app to see it)
  await prisma.joinRequest.create({ data: { gymId: iron.id, memberId: newbie.id, planId: ironMonthly.id } });

  await prisma.payment.create({
    data: {
      gymId: iron.id,
      memberId: demo.id,
      amountPaise: ironMonthly.pricePaise,
      planId: ironMonthly.id,
      method: 'demo',
      status: 'paid',
      transactionId: 'demo-seed',
      createdAt: daysAgo(27),
    },
  });

  // PRs: [member, gym, exercise, [[value, daysAgo], ...]]
  const prs = [
    [demo, iron, 'Pullups', [[22, 12], [25, 4]]],
    [demo, iron, 'Pushups (1 min)', [[38, 20], [44, 9]]],
    [demo, iron, 'Deadlift', [[90, 16], [105, 6]]],
    [demo, iron, 'Bench Press', [[60, 8]]],
    [rohan, iron, 'Pullups', [[30, 18], [32, 5]]],
    [rohan, iron, 'Deadlift', [[160, 7]]],
    [rohan, iron, 'Pushups (1 min)', [[52, 10]]],
    [priya, iron, 'Pullups', [[28, 6]]],
    [priya, iron, 'Deadlift', [[95, 9]]],
    [priya, iron, 'Pushups (1 min)', [[41, 12]]],
    [dev, iron, 'Pullups', [[20, 11]]],
    [dev, iron, 'Deadlift', [[120, 5]]],
    [sana, iron, 'Pullups', [[18, 13]]],
    [sana, iron, 'Bench Press', [[45, 3]]],
    [arjun, north, 'Deadlift', [[185, 4]]],
    [arjun, north, 'Pullups', [[24, 6]]],
    [arjun, north, 'Bench Press', [[110, 5]]],
    [meera, north, 'Pullups', [[19, 8]]],
    [meera, north, 'Pushups (1 min)', [[48, 7]]],
  ];
  for (const [user, gym, exName, entries] of prs) {
    for (const [value, ago] of entries) {
      await prisma.prRecord.create({
        data: {
          memberId: user.id,
          gymId: gym.id,
          exerciseId: ex[exName].id,
          value,
          videoUrl: 'demo://no-video',
          recordedAt: daysAgo(ago),
        },
      });
    }
  }

  // Attendance: the demo member is on a 6-day streak (one short of the 7-day badge)
  const attend = (user, gym, ago) =>
    prisma.attendance.create({ data: { memberId: user.id, gymId: gym.id, scannedAt: daysAgo(ago), localDay: daysAgo(ago).toISOString().slice(0, 10) } });
  for (const ago of [0, 1, 2, 3, 4, 5, 8, 9, 12, 15]) await attend(demo, iron, ago);
  for (const [u, days] of [[rohan, [0, 1, 2, 4, 6]], [priya, [1, 3, 5]], [dev, [0, 2]], [sana, [1]]]) {
    for (const ago of days) await attend(u, iron, ago);
  }
  for (const [u, days] of [[arjun, [0, 1, 3]], [meera, [2, 4]]]) {
    for (const ago of days) await attend(u, north, ago);
  }

  console.log('Demo data ready. Log in with:');
  console.log('  member  demo@gympr.app   / demo1234   (Iron District, fee due in 3 days, 6-day streak)');
  console.log('  owner   owner@gympr.app  / owner1234  (owns Iron District, has a pending join request)');
  console.log('  owner   maya@gympr.app   / owner1234  (owns Northline Barbell + FitZone Arena)');
  console.log('  other   newbie@gympr.app / demo1234   (has a pending request at Iron District)');
}

main()
  .catch((e) => {
    console.error(e);
    process.exit(1);
  })
  .finally(() => prisma.$disconnect());
