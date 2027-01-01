const express = require('express');
const { createFile } = require('mp4box');
const { rateLimit } = require('express-rate-limit');
const prisma = require('../lib/prisma');
const { requireAuth, requireRole } = require('../middleware/auth');

const router = express.Router();
const maxAge = 24 * 3600_000;

function validVideo(bytes) {
  if (!Buffer.isBuffer(bytes) || bytes.toString('ascii', 4, 8) !== 'ftyp' || !bytes.includes('mdat')) return false;
  let valid = false;
  try {
    const file = createFile();
    file.onError = () => { throw new Error('Invalid media'); };
    file.onReady = info => {
      const [track] = info.videoTracks;
      valid = info.videoTracks.length === 1 && !info.isFragmented && track.nb_samples > 0 &&
        track.duration > 0 && track.duration / track.timescale <= 60 &&
        /^(avc1|hvc1|hev1|mp4v)\./.test(track.codec) &&
        track.video.width > 0 && track.video.height > 0 && track.video.width * track.video.height <= 4096 * 2160;
    };
    const input = bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.length);
    input.fileStart = 0;
    file.appendBuffer(input);
    file.flush();
    return valid;
  } catch { return false; }
}

// The bearer authorizes the upload before any media is buffered. No public file URLs.
router.post('/pr-video', requireAuth, rateLimit({ windowMs: 60000, limit: 6 }),
  express.raw({ type: 'video/mp4', limit: '16mb', inflate: false }), async (req, res) => {
    if (!validVideo(req.body)) return res.status(400).json({ error: 'Use a valid MP4 video up to 60 seconds and 16 MB' });
    await prisma.proof.deleteMany({ where: { record: null, createdAt: { lt: new Date(Date.now() - maxAge) } } });
    const proof = await prisma.proof.create({
      data: { authorId: req.user.id, bytes: req.body }, select: { id: true, status: true },
    });
    res.status(201).json(proof);
  });

router.get('/gym/:gymId', requireAuth, requireRole('OWNER'), async (req, res) => {
  const rows = await prisma.prRecord.findMany({
    where: { gymId: req.params.gymId, gym: { ownerId: req.user.id }, proof: { status: 'PENDING' },
      memberId: { not: req.user.id } },
    select: { id: true, value: true, exercise: { select: { name: true } } },
    orderBy: [{ recordedAt: 'asc' }, { id: 'asc' }], take: 25,
  });
  res.json(rows.map(r => ({ id: r.id, exercise: r.exercise.name, value: r.value })));
});

router.get('/record/:id', requireAuth, async (req, res) => {
  const proof = await prisma.proof.findFirst({
    where: { record: { id: req.params.id, OR: [{ memberId: req.user.id }, { gym: { ownerId: req.user.id } }] } },
    select: { bytes: true },
  });
  if (!proof) return res.sendStatus(404);
  res.set('X-Content-Type-Options', 'nosniff').type('video/mp4').send(Buffer.from(proof.bytes));
});

router.patch('/record/:id', requireAuth, requireRole('OWNER'), async (req, res) => {
  const status = req.body?.status;
  if (!['APPROVED', 'REJECTED'].includes(status)) return res.status(400).json({ error: 'Invalid decision' });
  const result = await prisma.proof.updateMany({
    where: { status: 'PENDING', authorId: { not: req.user.id },
      record: { id: req.params.id, gym: { ownerId: req.user.id } } },
    data: { status, reviewedAt: new Date() },
  });
  if (!result.count) return res.sendStatus(404);
  res.json({ status });
});

module.exports = router;
