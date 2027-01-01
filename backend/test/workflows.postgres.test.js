const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { readFileSync } = require('node:fs');
const { reconcile } = require('../src/lib/settlement');

test('member workflows on disposable PostgreSQL', async t => {
  const url = new URL(process.env.DATABASE_URL);
  assert.equal(process.env.NODE_ENV, 'test');
  assert.equal(url.pathname, '/gympr_ci');
  assert.ok(['localhost', '127.0.0.1'].includes(url.hostname));
  const db = require('../src/lib/prisma');
  const server = require('../src/app').listen(0, '127.0.0.1');
  await require('node:events').once(server, 'listening');
  const users = [], ids = [], prefix = randomUUID();
  const exerciseId = randomUUID();
  t.after(async () => {
    server.close();
    const where = { gymId: { in: ids } };
    await db.paymentEvent.deleteMany({ where: { payment: where } });
    for (const table of ['payment', 'membership', 'attendance', 'membershipPlan']) await db[table].deleteMany({ where });
    await db.prRecord.deleteMany({ where: { exerciseId } });
    await db.exercise.deleteMany({ where: { id: exerciseId } });
    await db.gym.deleteMany({ where: { ownerId: { in: users } } });
    await db.user.deleteMany({ where: { id: { in: users } } });
    await db.$disconnect();
  });

  async function call(path, actor, status, body, method = body ? 'POST' : 'GET') {
    const video = Buffer.isBuffer(body);
    const res = await fetch('http://127.0.0.1:' + server.address().port + path, {
      method, body: video ? body : JSON.stringify(body), headers: {
        'Content-Type': video ? 'video/mp4' : 'application/json',
        ...(actor && { Authorization: 'Bearer ' + actor.token }),
      },
    });
    assert.ok([status].flat().includes(res.status), method + ' ' + path + ' returned ' + res.status);
    const type = res.headers.get('content-type');
    const data = type?.includes('json') ? await res.json() : Buffer.from(await res.arrayBuffer());
    return { data, status: res.status, cursor: res.headers.get('x-next-cursor') };
  }
  async function register(role) {
    const { data } = await call('/auth/register', null, 201, {
      name: role, role, email: randomUUID() + '@example.test', password: randomUUID(),
    });
    users.push(data.user.id);
    return data;
  }
  const owner = await register('OWNER'), member = await register('MEMBER'), other = await register('OWNER');
  const { data: gym } = await call('/gyms', owner, 201, { name: prefix, timeZone: 'Pacific/Kiritimati' });
  const gymId = gym.id, memberId = member.user.id;
  ids.push(gymId);
  const { data: plan } = await call('/plans', owner, 201, { name: 'Monthly', gymId, price: 51.25 });
  await call('/plans', owner, 400, { name: 'Bad', gymId, price: 51.255 });
  const start = new Date(Date.now() - 60000);
  const end = new Date(Date.now() + 86400000);
  const m = await db.membership.create({ data: {
    gymId, memberId, startDate: start, endDate: end, planId: plan.id, planType: plan.name, feePaise: 5125,
  } });
  await db.exercise.create({ data: { id: exerciseId, name: prefix, unit: 'REPS' } });
  await call('/ready', null, 200);

  await t.test('local day and eligibility are atomic on concurrent check-in', async () => {
    const scan = () => call('/attendance/check-in', member, [200, 201], { gymId });
    const visits = await Promise.all([scan(), scan(), scan()]);
    assert.deepEqual(visits.map(x => x.status).sort(), [200, 200, 201]);
    assert.equal(new Set(visits.map(x => x.data.id)).size, 1);
    const { scannedAt, localDay } = visits[0].data;
    assert.equal((await call('/attendance/gym/' + gymId + '?today=true', owner, 200)).data.length, 1);
    assert.equal((await call('/progress/me', member, 200)).data.streak.current, 1);
    assert.equal(localDay, new Intl.DateTimeFormat('sv-SE', { timeZone: gym.timeZone }).format(new Date(scannedAt)));
    await db.membership.update({ where: { id: m.id }, data: { startDate: end } });
    await call('/attendance/check-in', member, 403, { gymId });
    await db.membership.update({ where: { id: m.id }, data: { startDate: start } });
  });

  await t.test('best-only writes, real MP4 ownership, review and read boundaries', async () => {
    const video = readFileSync(__dirname + '/fixtures/proof.mp4');
    await call('/uploads/pr-video', null, 401, video);
    await call('/uploads/pr-video', member, 400, Buffer.from('bad data'));
    const { data: proof } = await call('/uploads/pr-video', member, 201, video);
    const body = { exerciseId, value: 11, proofId: proof.id };
    await call('/pr-records', other, 400, body);
    const submit = () => call('/pr-records', member, [400, 201], { ...body, gymId });
    const results = await Promise.all([submit(), submit()]);
    assert.deepEqual(results.map(r => r.status).sort(), [201, 400]);
    const record = results.find(r => r.status === 201).data;
    assert.equal(record.evidenceStatus, 'PENDING');
    const path = '/uploads/record/' + record.id;
    await call(path, other, 404);
    assert.deepEqual((await call(path, owner, 200)).data, video);
    assert.equal((await call('/uploads/gym/' + gymId, owner, 200)).data.length, 1);
    await call(path, member, 403, { status: 'APPROVED' }, 'PATCH');
    await call(path, other, 404, { status: 'APPROVED' }, 'PATCH');
    await call(path, owner, 200, { status: 'APPROVED' }, 'PATCH');
    await call(path, owner, 404, { status: 'REJECTED' }, 'PATCH');
    const history = (await call('/pr-records/member/' + memberId, member, 200)).data;
    assert.equal(history[0].evidenceStatus, 'APPROVED');
    assert.ok(!JSON.stringify(history).includes(proof.id));
    await call('/pr-records', member, 400, { ...body, value: 12 });
    const solo = await call('/pr-records', member, 201, { exerciseId, value: 12 });
    assert.equal(solo.data.gymId, null);
  });

  await t.test('sandbox reconciliation rejects mismatches, replays safely and reverses one extension', async () => {
    const order = () => call('/payments/initiate', member, [200, 201], { gymId, amount: 1 });
    const [a, b] = await Promise.all([order(), order()]);
    assert.equal(a.data.id, b.data.id);
    assert.equal(a.data.amountPaise, 5125);
    await call('/payments/' + a.data.id + '/confirm', owner, 403, {});
    const event = { id: randomUUID(), paymentId: a.data.id, amountPaise: 5125, kind: 'paid', currency: 'INR' };
    await assert.rejects(reconcile(db, { ...event, amountPaise: 1 }));
    await Promise.all([reconcile(db, event), reconcile(db, event)]);
    const expires = async () => +(await db.membership.findUnique({ where: { id: m.id } })).endDate;
    assert.equal(await expires(), +end + 30 * 86400000);
    const refund = { ...event, id: randomUUID(), kind: 'refunded' };
    await reconcile(db, refund);
    await reconcile(db, refund);
    assert.equal(await expires(), +end);
    await assert.rejects(reconcile(db, { ...event, id: randomUUID() }));
    assert.equal(await expires(), +end);
  });

  await t.test('nearby and text search on 1,200 tied names, nearest beyond the original cap', async () => {
    const fixtures = Array.from({ length: 1200 }, (_, i) => ({
      name: prefix + ' test', ownerId: owner.user.id, lat: 0, lng: (1200 - i) / 1000,
    }));
    await db.gym.createMany({ data: fixtures });
    const query = '/gyms?search=' + prefix + '&limit=10';
    const nearby = query + '&lat=0&lng=0&radiusKm=5';
    const first = await call(nearby, null, 200);
    assert.equal(first.data.length, 10);
    assert.ok(!('ownerId' in first.data[0]));
    assert.equal(first.data[0].lng, 0.001);
    const second = await call(nearby + '&after=' + first.cursor, null, 200);
    assert.equal(second.data[0].lng, 0.011);
    assert.ok(second.data.every(r => r.distanceKm <= 5));
    const page = await call(query, null, 200);
    const next = await call(query + '&after=' + page.cursor, null, 200);
    assert.equal(new Set([...page.data, ...next.data].map(r => r.id)).size, 20);
    await call(query + '&lat=0', null, 400);
    await call('/gyms?limit=101', null, 400);
    await Promise.all(Array.from({ length: 12 }, () => call(nearby, null, 200)));
  });
});
