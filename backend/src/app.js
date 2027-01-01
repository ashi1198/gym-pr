// Express 4 doesn't catch errors thrown inside async handlers on its own —
// without this, a single failed database call would crash the whole server.
require('express-async-errors');
const express = require('express');
const cors = require('cors');
const morgan = require('morgan');

const authRoutes = require('./routes/auth');
const gymRoutes = require('./routes/gyms');
const memberRoutes = require('./routes/members');
const exerciseRoutes = require('./routes/exercises');
const prRecordRoutes = require('./routes/prRecords');
const attendanceRoutes = require('./routes/attendance');
const bookingRoutes = require('./routes/bookings');
const paymentRoutes = require('./routes/payments');
const planRoutes = require('./routes/plans');
const joinRequestRoutes = require('./routes/joinRequests');
const progressRoutes = require('./routes/progress');

const app = express();

const { rateLimit } = require('express-rate-limit');
const { randomUUID } = require('node:crypto');
app.disable('x-powered-by');
// Existing clients display rupees. Persistence and entitlement math use integer paise.
app.set('json replacer', (key, value) => {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return value;
  if ('feePaise' in value) return { ...value, feeAmount: value.feePaise / 100 };
  if ('pricePaise' in value) return { ...value, price: value.pricePaise / 100 };
  if ('amountPaise' in value) return { ...value, amount: value.amountPaise / 100 };
  return value;
});
app.use((req, res, next) => {
  req.requestId = randomUUID();
  res.set('X-Request-Id', req.requestId).set('Cache-Control', 'no-store');
  next();
});
const origins = (process.env.CORS_ORIGINS || '').split(',').map(s => s.trim()).filter(Boolean);
app.use(cors({ origin: origins, exposedHeaders: ['X-Next-Cursor'] }));
app.use(morgan(':method :status :response-time ms'));
const attempts = Number(process.env.AUTH_ATTEMPTS || 20);
if (!Number.isSafeInteger(attempts) || attempts < 1 || attempts > 1000) throw new Error('Invalid AUTH_ATTEMPTS');
app.use(['/auth/login', '/auth/register', '/auth/refresh'], rateLimit({
  windowMs: 15 * 60000, limit: attempts, standardHeaders: true, legacyHeaders: false,
  message: { error: 'Too many attempts. Try again later.' },
}));
app.use(express.json({ limit: '32kb' }));

app.get('/health', (req, res) => res.json({ status: 'ok' }));
app.get('/ready', async (req, res) => {
  try {
    await require('./lib/prisma').$queryRaw`SELECT 1 FROM "Attendance" WHERE "localDay" IS NOT NULL LIMIT 1`;
    res.json({ status: 'ready' });
  } catch {
    res.status(503).json({ status: 'unavailable' });
  }
});

app.use('/uploads', require('./routes/proof'));
app.use('/auth', authRoutes);
app.use('/gyms', gymRoutes);
app.use('/members', memberRoutes);
app.use('/exercises', exerciseRoutes);
app.use('/pr-records', prRecordRoutes);
app.use('/attendance', attendanceRoutes);
app.use('/bookings', bookingRoutes);
app.use('/payments', paymentRoutes);
app.use('/plans', planRoutes);
app.use('/join-requests', joinRequestRoutes);
app.use('/progress', progressRoutes);

// Basic error handler — logs and returns a generic 500 so failures don't
// leak stack traces to the client.
app.use((err, req, res, next) => {
  if (err.code === 'P2025') return res.status(409).json({ error: 'Record changed. Refresh and try again.' });
  if (err.code === 'P2002') return res.status(409).json({ error: 'Record already exists' });
  if (err.status === 413) return res.status(413).json({ error: 'Upload too large. Maximum video size is 16 MB.' });
  if (err.status === 400) return res.status(err.status).json({ error: 'Invalid or oversized body' });
  console.error({ requestId: req.requestId, code: err.code || 'INTERNAL' });
  res.status(500).json({ error: 'Internal server error' });
});

module.exports = app;
