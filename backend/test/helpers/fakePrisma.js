// A tiny in-memory stand-in for the Prisma client — just enough of its API for the
// routes in src/routes to run without a database. It exists so the API flow can be
// tested anywhere (CI, a laptop with no Postgres). It is NOT a full Prisma clone.
let counter = 0;
const newId = () => `id${++counter}`;

const RELATIONS = {
  gym: ["gym", "gymId"],
  plan: ["membershipPlan", "planId"],
  member: ["user", "memberId"],
  exercise: ["exercise", "exerciseId"],
};

function matches(row, where = {}) {
  for (const [key, cond] of Object.entries(where)) {
    if (key === "OR") {
      if (!cond.some((c) => matches(row, c))) return false;
    } else if (key === "gymId_memberId") {
      if (row.gymId !== cond.gymId || row.memberId !== cond.memberId)
        return false;
    } else if (cond && typeof cond === "object" && !(cond instanceof Date)) {
      if ("in" in cond && !cond.in.includes(row[key])) return false;
      if ("not" in cond && row[key] === cond.not) return false;
      if ("gt" in cond && !(row[key] > cond.gt)) return false;
      if ("gte" in cond && !(row[key] >= cond.gte)) return false;
      if ("lte" in cond && !(row[key] <= cond.lte)) return false;
      if (
        "contains" in cond &&
        !String(row[key] || "")
          .toLowerCase()
          .includes(cond.contains.toLowerCase())
      )
        return false;
    } else if (row[key] !== cond) {
      return false;
    }
  }
  return true;
}

function createFake() {
  const db = {};
  const defaults = {
    membership: () => ({ status: "active", startDate: new Date() }),
    joinRequest: () => ({
      status: "PENDING",
      createdAt: new Date(),
      decidedAt: null,
      planId: null,
    }),
    attendance: () => ({ scannedAt: new Date() }),
    prRecord: () => ({ recordedAt: new Date() }),
    payment: () => ({
      status: "pending",
      transactionId: null,
      createdAt: new Date(),
    }),
    gym: () => ({ avgRating: 0, createdAt: new Date() }),
    membershipPlan: () => ({ durationDays: 30, perks: null }),
  };

  function withIncludes(row, include) {
    if (!row || !include) return row;
    const out = { ...row };
    for (const rel of Object.keys(include)) {
      if (!include[rel]) continue;
      const spec = RELATIONS[rel];
      if (spec)
        out[rel] =
          (db[spec[0]] || []).find((r) => r.id === row[spec[1]]) || null;
      // reverse relation: a gym's plans
      if (rel === "plans")
        out.plans = (db.membershipPlan || []).filter((p) => p.gymId === row.id);
    }
    return out;
  }

  function table(name) {
    db[name] = db[name] || [];
    const rows = () => db[name];
    return {
      findUnique: async ({ where, include }) =>
        withIncludes(rows().find((r) => matches(r, where)) || null, include),
      findFirst: async ({ where, include } = {}) =>
        withIncludes(rows().find((r) => matches(r, where)) || null, include),
      findMany: async ({ where, include, take } = {}) => {
        let list = rows()
          .filter((r) => matches(r, where))
          .map((r) => withIncludes(r, include));
        if (take) list = list.slice(0, take);
        return list;
      },
      create: async ({ data }) => {
        const row = {
          id: newId(),
          ...(defaults[name] ? defaults[name]() : {}),
          ...data,
        };
        rows().push(row);
        return { ...row };
      },
      update: async ({ where, data }) => {
        const row = rows().find((r) => matches(r, where));
        if (!row) throw new Error(`${name}.update: not found`);
        Object.assign(row, data);
        return { ...row };
      },
      upsert: async ({ where, update, create }) => {
        const row = rows().find((r) => matches(r, where));
        if (row) {
          Object.assign(row, update);
          return { ...row };
        }
        const made = {
          id: newId(),
          ...(defaults[name] ? defaults[name]() : {}),
          ...create,
        };
        rows().push(made);
        return { ...made };
      },
      aggregate: async ({ where, _max }) => {
        const vals = rows()
          .filter((r) => matches(r, where))
          .map((r) => r.value);
        return { _max: { value: vals.length ? Math.max(...vals) : null } };
      },
      groupBy: async ({ by, where, _max, take }) => {
        if (_max) {
          const best = new Map();
          for (const row of rows().filter(x => matches(x, where))) {
            const group = Object.fromEntries(by.map(key => [key, row[key]]));
            const key = JSON.stringify(group);
            const value = Math.max(best.get(key)?._max.value || 0, row.value);
            best.set(key, { ...group, _max: { value } });
          }
          return [...best.values()].sort((a, b) => b._max.value - a._max.value).slice(0, take);
        }
        const groups = new Map();
        for (const r of rows().filter((x) => matches(x, where)))
          groups.set(r[by[0]], (groups.get(r[by[0]]) || 0) + 1);
        return [...groups].map(([k, n]) => ({
          [by[0]]: k,
          _count: { _all: n },
        }));
      },
      deleteMany: async () => ({}),
    };
  }

  const names = [
    "authSession",
    "user",
    "gym",
    "membership",
    "membershipPlan",
    "joinRequest",
    "attendance",
    "prRecord",
    "payment",
    "paymentEvent",
    "exercise",
    "booking",
  ];
  const client = {
    $transaction: async (ops) => typeof ops === "function" ? ops(client) : Promise.all(ops),
    $queryRaw: async () => [], // Row locks are exercised only in the PostgreSQL suite.
  };
  for (const n of names) client[n] = table(n);
  return { client, db };
}

module.exports = { createFake };
