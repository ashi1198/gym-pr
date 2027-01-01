const test = require('node:test');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const { readFileSync } = require('node:fs');
const { Client } = require('pg');

test('previous schema upgrades atomically and preserves legacy fees and visit dates', async t => {
  const url = new URL(process.env.DATABASE_URL);
  assert.equal(process.env.NODE_ENV, 'test');
  assert.equal(url.pathname, '/gympr_ci');
  assert.ok(['127.0.0.1', 'localhost'].includes(url.hostname));
  const client = new Client({ connectionString: url.href });
  await client.connect();
  const schema = 'upgrade_' + randomUUID().replaceAll('-', '');
  const sql = name => readFileSync(__dirname + '/../prisma/migrations/' + name + '/migration.sql', 'utf8');
  t.after(async () => {
    try {
      await client.query('ROLLBACK');
      await client.query('DROP SCHEMA IF EXISTS ' + schema + ' CASCADE');
    } finally { await client.end(); }
  });
  await client.query('CREATE SCHEMA ' + schema);
  await client.query('SET search_path TO ' + schema);
  await client.query(sql('20261230000000_initial_schema'));
  await client.query(sql('20261230010000_booking_sessions'));
  await client.query(`
    INSERT INTO "User" (id,name,email,"passwordHash",role) VALUES ('a','Test','a@example.test','fixture','OWNER');
    INSERT INTO "Gym" (id,name,"ownerId") VALUES ('g','Test','a');
    INSERT INTO "MembershipPlan" (id,"gymId",name,price) VALUES ('p','g','Monthly',10.75);
    INSERT INTO "Membership" (id,"gymId","memberId","planType","feeAmount") VALUES ('m','g','a','Monthly',10.755);
    INSERT INTO "Attendance" (id,"gymId","memberId","scannedAt") VALUES ('v','g','a','2026-12-30 23:59:00');
  `);
  const upgrade = sql('20270101000000_member_workflows');
  await assert.rejects(client.query(upgrade), { code: '23514' });
  await client.query('ROLLBACK');
  assert.equal((await client.query('SELECT "feeAmount" FROM "Membership"')).rows[0].feeAmount, 10.755);
  await client.query('UPDATE "Membership" SET "feeAmount"=10.75');
  await client.query(upgrade);
  assert.deepEqual((await client.query('SELECT "planId", "feePaise" FROM "Membership"')).rows,
    [{ planId: 'p', feePaise: 1075 }]);
  assert.equal((await client.query('SELECT "localDay" FROM "Attendance"')).rows[0].localDay, '2026-12-30');
});
