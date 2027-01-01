// End-to-end API flow against an in-memory fake database (see helpers/fakePrisma.js).
// Run with: npm test
const test = require('node:test');
const assert = require('node:assert');
const path = require('path');
const http = require('http');
const jwt = require('jsonwebtoken');
const { createFake } = require('./helpers/fakePrisma');

process.env.NODE_ENV = 'test';
process.env.JWT_SECRET = 'test-secret';
const { client, db } = createFake();
const prismaPath = require.resolve(path.join(__dirname, '../src/lib/prisma.js'));
require.cache[prismaPath] = { id: prismaPath, filename: prismaPath, loaded: true, exports: client };
const app = require('../src/app');

let server;
let port;
test.before(async () => {
  await new Promise((resolve) => { server = http.createServer(app).listen(0, resolve); });
  port = server.address().port;
});
test.after(() => server.close());

const tokenFor = (id, role) => {
  db.authSession.push({ id, userId: id, user: { id, role }, expiresAt: new Date(Date.now() + 60000) });
  return jwt.sign({ sid: id, sub: id }, process.env.JWT_SECRET, { issuer: 'gympr', audience: 'gympr-app', expiresIn: '1m' });
};
const call = (method, p, token, body) => new Promise((resolve, reject) => {
  const req = http.request({ port, path: p, method, headers: { 'content-type': 'application/json', ...(token ? { authorization: `Bearer ${token}` } : {}) } }, (res) => {
    let d = ''; res.on('data', (c) => (d += c));
    res.on('end', () => resolve({ status: res.statusCode, json: d ? JSON.parse(d) : null }));
  });
  req.on('error', reject);
  if (body) req.write(JSON.stringify(body));
  req.end();
});

test('join request -> approval -> check-in -> PR -> fee payment -> progress', async () => {
  // seed
  await client.user.create({ data: { id: 'owner1', name: 'Karan', email: 'o@x', role: 'OWNER' } });
  await client.user.create({ data: { id: 'm1', name: 'Ashish', email: 'm@x', role: 'MEMBER' } });
  await client.user.create({ data: { id: 'm2', name: 'Stranger', email: 's@x', role: 'MEMBER' } });
  await client.gym.create({ data: { id: 'g1', name: 'Iron District', address: '12 Rajpur Road', ownerId: 'owner1' } });
  await client.membershipPlan.create({ data: { id: 'p1', gymId: 'g1', name: 'Monthly', pricePaise: 120000, durationDays: 30 } });
  await client.exercise.create({ data: { id: 'e1', name: 'Pullups', unit: 'REPS' } });

  const owner = tokenFor('owner1', 'OWNER');
  const m1 = tokenFor('m1', 'MEMBER');
  const m2 = tokenFor('m2', 'MEMBER');

  // 1. Not a member yet: can't check in or record a PR
  assert.strictEqual((await call('POST', '/attendance/check-in', m1, { gymId: 'g1' })).status, 403);
  assert.strictEqual((await call('POST', '/pr-records', m1, { exerciseId: 'e1', gymId: 'g1', value: 20, videoUrl: 'none' })).status, 403);

  // 2. Request to join (and a duplicate is refused)
  const req = await call('POST', '/join-requests', m1, { gymId: 'g1', planId: 'p1' });
  assert.strictEqual(req.status, 201);
  assert.strictEqual((await call('POST', '/join-requests', m1, { gymId: 'g1', planId: 'p1' })).status, 409);

  // 3. Only the gym's owner sees and decides it
  const pending = await call('GET', '/join-requests/gym/g1', owner);
  assert.strictEqual(pending.status, 200);
  assert.strictEqual(pending.json.length, 1);
  assert.strictEqual(pending.json[0].member.name, 'Ashish');
  assert.strictEqual((await call('PATCH', `/join-requests/${req.json.id}/approve`, m2)).status, 403);
  assert.strictEqual((await call('PATCH', `/join-requests/${req.json.id}/approve`, owner)).status, 200);
  assert.strictEqual((await call('PATCH', `/join-requests/${req.json.id}/approve`, owner)).status, 409); // already decided

  const memberships = await call('GET', '/members/gym/g1', owner);
  assert.strictEqual(memberships.json.length, 1);
  assert.strictEqual(memberships.json[0].planType, 'Monthly');
  assert.strictEqual(memberships.json[0].feeAmount, 1200);
  assert.strictEqual((await call('GET', '/members/gym/g1', m1)).status, 403); // members can't list members

  // 4. Check in: once per day
  const first = await call('POST', '/attendance/check-in', m1, { gymId: 'g1' });
  assert.strictEqual(first.status, 201);
  assert.strictEqual(first.json.alreadyCheckedIn, false);
  const second = await call('POST', '/attendance/check-in', m1, { gymId: 'g1' });
  assert.strictEqual(second.status, 200);
  assert.strictEqual(second.json.alreadyCheckedIn, true);
  assert.strictEqual((await call('GET', '/attendance/gym/g1', owner)).json.length, 1);
  assert.strictEqual((await call('GET', '/attendance/gym/g1', m1)).status, 403);

  // 5. PRs must beat your best
  const pr1 = await call('POST', '/pr-records', m1, { exerciseId: 'e1', gymId: 'g1', value: 20, videoUrl: 'none' });
  assert.strictEqual(pr1.status, 201);
  assert.strictEqual(pr1.json.previousBest, null);
  const same = await call('POST', '/pr-records', m1, { exerciseId: 'e1', gymId: 'g1', value: 20, videoUrl: 'none' });
  assert.strictEqual(same.status, 400);
  assert.match(same.json.error, /current best of 20/);
  const pr2 = await call('POST', '/pr-records', m1, { exerciseId: 'e1', gymId: 'g1', value: 25, videoUrl: 'none' });
  assert.strictEqual(pr2.status, 201);
  assert.strictEqual(pr2.json.previousBest, 20);

  // leaderboard shows the best only
  const board = await call('GET', '/pr-records/leaderboard?exerciseId=e1&gymId=g1', m1);
  assert.strictEqual(board.json.length, 1);
  assert.strictEqual(board.json[0].value, 25);

  // 6. Fees: amount comes from the membership, not the request; paying extends it
  const membership = db.membership[0];
  membership.endDate = new Date(Date.now() + 2 * 86400000);
  const before = membership.endDate.getTime();

  delete process.env.DEMO_PAYMENTS;
  const pending1 = await call('POST', '/payments/initiate', m1, { gymId: 'g1', amount: 1 });
  assert.strictEqual(pending1.status, 201);
  assert.strictEqual(pending1.json.amount, 1200);
  assert.strictEqual(pending1.json.status, 'pending');
  assert.strictEqual(db.membership[0].endDate.getTime(), before); // not extended until confirmed
  for (const actor of [m1, owner]) {
    assert.strictEqual((await call('POST', '/payments/' + pending1.json.id + '/confirm', actor)).status, 403);
  }
  const { reconcile } = require('../src/lib/settlement');
  const event = { id: 'sandbox', paymentId: pending1.json.id, kind: 'paid', currency: 'INR', amountPaise: 120000 };
  await reconcile(client, event);
  await reconcile(client, event);
  assert.strictEqual(+membership.endDate, before + 30 * 86400000);
  await reconcile(client, { ...event, id: 'refund', kind: 'refunded' });
  assert.strictEqual(+membership.endDate, before);

  // 7. Progress: 2 PRs, 1 gym day; unlocks First PR, Beat Yourself, and Pullup Pro (25 pullups >= 15)
  const progress = await call('GET', '/progress/me', m1);
  assert.strictEqual(progress.status, 200);
  assert.strictEqual(progress.json.stats.prCount, 2);
  assert.strictEqual(progress.json.stats.gymDays, 1);
  assert.strictEqual(progress.json.unlockedCount, 3);
  assert.strictEqual(progress.json.points, 2 * 50 + 1 * 10 + 3 * 100);
  assert.strictEqual(progress.json.league.name, 'Silver');
  const unlocked = progress.json.achievements.filter((a) => a.unlocked).map((a) => a.id).sort();
  assert.deepStrictEqual(unlocked, ['beat_yourself', 'first_pr', 'pullups_15']);

  // 8. Gym search shows member count without individual PRs
  const search = await call('GET', '/gyms?search=iron');
  assert.strictEqual(search.json.length, 1);
  assert.strictEqual(search.json[0].memberCount, 1);
  assert.strictEqual(search.json[0].topPr, null);
  assert.strictEqual((await call('GET', '/gyms?search=nothing-here')).json.length, 0);

  // 8b. Anyone can record a PR on their own (no gym); it only counts on the all-gyms board
  const solo = await call('POST', '/pr-records', m2, { exerciseId: 'e1', value: 5, videoUrl: 'none' });
  assert.strictEqual(solo.status, 201);
  assert.strictEqual(solo.json.gymId, null);
  assert.strictEqual((await call('POST', '/pr-records', m2, { exerciseId: 'e1', gymId: 'g1', value: 6, videoUrl: 'none' })).status, 403); // can't claim a gym you're not in
  assert.strictEqual((await call('GET', '/pr-records/leaderboard?exerciseId=e1&gymId=g1', m1)).json.length, 1);
  const everyone = await call('GET', '/pr-records/leaderboard?exerciseId=e1', m1);
  assert.strictEqual(everyone.json.length, 2);
  assert.strictEqual(everyone.json[1].gym, null);

  // 9. Plans: only the owner of the gym can add one
  assert.strictEqual((await call('POST', '/plans', owner, { gymId: 'g1', name: 'Quarterly', price: 3200, durationDays: 90 })).status, 201);
  const other = tokenFor('owner2', 'OWNER');
  assert.strictEqual((await call('POST', '/plans', other, { gymId: 'g1', name: 'Hack', price: 1 })).status, 403);
  assert.strictEqual((await call('GET', '/gyms/g1')).json.plans.length, 2);

  // 10. The owner can record a PR for their own gym
  const ownerPr = await call('POST', '/pr-records', owner, { exerciseId: 'e1', gymId: 'g1', value: 30, videoUrl: 'none' });
  assert.strictEqual(ownerPr.status, 201);
  assert.strictEqual((await call('GET', '/pr-records/leaderboard?exerciseId=e1&gymId=g1', m1)).json[0].member.name, 'Athlete 1');
});
