// Run explicitly with a freshly provisioned, local, disposable database.
const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID, randomBytes } = require('node:crypto');

test('HTTP access boundaries with PostgreSQL', async t => {
  const url = new URL(process.env.DATABASE_URL);
  assert.ok(['localhost', '127.0.0.1'].includes(url.hostname) && (url.pathname.endsWith('_test') || (url.pathname === '/gympr_ci' && process.env.NODE_ENV === 'test')));
  process.env.JWT_SECRET = randomBytes(32).toString('hex');
  process.env.AUTH_ATTEMPTS = '16';
  const db = require('../src/lib/prisma');
  const server = require('../src/app').listen(0, '127.0.0.1');
  const users = [], gyms = [];
  let exercise;
  t.after(async () => {
    await new Promise(resolve => server.close(resolve));
    const where = { gymId: { in: gyms } };
    for (const table of ['booking', 'prRecord', 'membership', 'joinRequest']) {
      await db[table].deleteMany({ where });
    }
    if (exercise) await db.exercise.delete({ where: { id: exercise.id } });
    await db.gym.deleteMany({ where: { id: { in: gyms } } });
    await db.user.deleteMany({ where: { id: { in: users } } });
    await db.$disconnect();
  });
  await new Promise(resolve => server.once('listening', resolve));
  async function call(path, account, expected, method = 'GET', body) {
    const response = await fetch('http://127.0.0.1:' + server.address().port + path, {
      method, headers: { 'Content-Type': 'application/json',
        ...(account ? { Authorization: 'Bearer ' + account.token } : {}) },
      body: JSON.stringify(body),
    });
    assert.ok([expected].flat().includes(response.status), method + ' ' + path + ' returned ' + response.status);
    return response.status === 204 ? null : response.json();
  }
  async function register(role) {
    const password = randomUUID();
    const result = await call('/auth/register', null, 201, 'POST', {
      name: randomUUID(), email: randomUUID() + '@example.test', role,
      password, ...(role === 'OWNER' ? { gymName: randomUUID() } : {}),
    });
    users.push(result.user.id);
    if (result.gym) gyms.push(result.gym.id);
    return { ...result, password };
  }
  const owner = await register('OWNER'), other = await register('OWNER');
  const member = await register('MEMBER'), stranger = await register('MEMBER');
  await call('/auth/register', null, 400, 'POST', { name: 'Short', email: 'name@example.test', password: 'short', role: 'MEMBER' });
  const login = { email: member.user.email.toUpperCase(), password: member.password };
  await call('/auth/login', null, 401, 'POST', { ...login, password: 'wrong' });
  const session = await call('/auth/login', null, 200, 'POST', login);
  const rotate = refreshToken => call('/auth/refresh', null, [200, 401], 'POST', { refreshToken });
  const pair = await Promise.all([rotate(session.refreshToken), rotate(session.refreshToken)]);
  assert.equal(pair.filter(r => r.token).length, 1);
  const fresh = pair.find(r => r.token);
  await call('/auth/me', fresh, 200);
  await call('/auth/logout', fresh, 204, 'POST');
  await call('/auth/me', session, 401);
  await call('/auth/refresh', null, 401, 'POST', { refreshToken: fresh.refreshToken });
  const expired = await call('/auth/login', null, 200, 'POST', login);
  const sid = require('jsonwebtoken').decode(expired.token).sid;
  await db.authSession.update({ where: { id: sid }, data: { expiresAt: new Date(0) } });
  await call('/auth/me', expired, 401);
  await call('/auth/refresh', null, 401, 'POST', { refreshToken: expired.refreshToken });
  await call('/auth/logout-all', other, 204, 'POST');
  await call('/auth/me', other, 401);
  other.token = (await call('/auth/login', null, 200, 'POST', { email: other.user.email, password: other.password })).token;
  for (let i = 0; i < 3; i++) await call('/auth/login', null, 400, 'POST', {});
  await call('/auth/login', null, 429, 'POST', {});
  const gymId = owner.gym.id, memberId = member.user.id;
  const join = await call('/join-requests', member, 201, 'POST', { gymId });
  await call('/join-requests/' + join.id + '/approve', other, 403, 'PATCH');
  const pending = await call('/join-requests/gym/' + gymId, owner, 200);
  assert.deepEqual(Object.keys(pending[0].member).sort(), ['id', 'name']);
  await call('/join-requests/' + join.id + '/approve', owner, 200, 'PATCH');
  await call('/members/gym/' + gymId, other, 403);
  const roster = await call('/members/gym/' + gymId, owner, 200);
  assert.deepEqual(Object.keys(roster[0].member).sort(), ['id', 'name']);

  exercise = await db.exercise.create({ data: { name: randomUUID(), unit: 'REPS' } });
  const videoUrl = randomUUID();
  await db.prRecord.createMany({ data: [10, 20].map(value =>
    ({ memberId, gymId, exerciseId: exercise.id, value, videoUrl })) });
  assert.equal((await call('/gyms/' + gymId, null, 200)).topPr, null);
  const history = '/pr-records/member/' + memberId;
  for (const account of [owner, other, stranger]) await call(history, account, 403);
  const records = await call(history, member, 200);
  assert.equal(records.length, 2);
  assert.ok(!JSON.stringify(records).includes(videoUrl));
  const global = '/pr-records/leaderboard?exerciseId=' + exercise.id;
  const scoped = global + '&gymId=' + gymId;
  await call(global, null, 401);
  await call(global + '&limit=51', member, 400);
  await call(global + '&gymId[]=bad', member, 400);
  for (const account of [other, stranger]) await call(scoped, account, 403);
  for (const board of [await call(global, stranger, 200), await call(scoped, owner, 200)]) {
    assert.equal(board.length, 1);
    assert.equal(board[0].value, 20);
    for (const field of [videoUrl, memberId, member.user.name, gymId]) {
      assert.ok(!JSON.stringify(board).includes(field));
    }
  }
  assert.equal((await call(scoped, member, 200))[0].memberId, memberId);
  await call('/progress/me', member, 200);
  await db.membership.update({ where: { id: roster[0].id }, data: { status: 'inactive' } });
  await call(scoped, member, 403);
  const time = Math.ceil(Date.now() / 3600000) * 3600000 + 86400000;
  const slot = { gymId, sessionType: 'Training', dateTime: new Date(time).toISOString() };
  const capacity = '/bookings/capacity/' + gymId;
  await call('/bookings', member, 503, 'POST', slot);
  await call(capacity, other, 404, 'PUT', { capacity: 1 });
  await call(capacity, member, 403, 'PUT', { capacity: 1 });
  await call(capacity, owner, 200, 'PUT', { capacity: 1 });
  await call('/bookings', member, 403, 'POST', slot);
  await call('/bookings', stranger, 403, 'POST', slot);
  const where = { id: roster[0].id };
  await db.membership.update({ where, data: { status: 'active', endDate: new Date(time + 60000) } });
  await call('/bookings', member, 403, 'POST', slot);
  await db.membership.update({ where, data: { endDate: new Date(time + 3600000) } });
  await db.membership.create({ data: { gymId, memberId: stranger.user.id, planType: 'Training', feePaise: 0 } });
  const contenders = [member, stranger];
  const results = await Promise.all(contenders.map(account => call('/bookings', account, [201, 409], 'POST', slot)));
  const index = results.findIndex(result => result.id);
  assert.ok(index >= 0);
  const winner = contenders[index], loser = contenders[1 - index];
  assert.ok(results[1 - index].error);
  const booking = results[index];
  const duplicate = await call('/bookings', winner, 200, 'POST', { ...slot, sessionType: 'Other' });
  assert.equal(duplicate.id, booking.id);
  assert.equal(await db.booking.count({ where: { gymId } }), 1);
  const cancel = '/bookings/' + booking.id + '/cancel';
  for (const account of [owner, loser]) await call(cancel, account, 404, 'PATCH');
  assert.equal((await call('/bookings/me', winner, 200))[0].status, 'confirmed');
  for (let i = 0; i < 2; i++) assert.equal((await call(cancel, winner, 200, 'PATCH')).status, 'cancelled');
  await call('/bookings', loser, 201, 'POST', slot);
  await call(capacity, owner, 200, 'PUT', { capacity: 0 });
  await call('/bookings', winner, 503, 'POST', slot);
  assert.equal(await db.booking.count({ where: { gymId, status: 'confirmed' } }), 1);
});
