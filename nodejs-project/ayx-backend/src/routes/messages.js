// Private user messaging.
// PRIVACY (non-negotiable): every read is scoped with
// `WHERE installation_id = <caller>`. There is no endpoint, parameter, or
// search that can return another installation's messages.

import { Router } from 'express';
import { promises as fs } from 'node:fs';
import { z } from 'zod';
import { get, all, insertRow, newId, nowIso } from '../db.js';
import { config } from '../config.js';
import { installationAuth } from '../auth-installation.js';
import { validate, paginationSchema, paginated } from '../middleware/validate.js';
import { messageLimiter } from './installations.js';
import { emitEvent, serializeMessage } from '../services/sync.js';
import { createMediaUpload, ensureUploadDir, ingestUpload } from '../services/media.js';

const router = Router();
const upload = createMediaUpload();

const messageSchema = z.object({
  body: z.string().max(2000).optional().default(''),
  kind: z.enum(['feedback', 'bug', 'other']).optional().default('feedback'),
  status_id: z.string().max(120).optional(),
  status_text: z.string().max(500).optional(),
});

// Accepts either application/json or multipart/form-data (for image/video attachments).
async function parseMessageUpload(req, res, next) {
  const ct = String(req.headers['content-type'] || '').toLowerCase();
  if (!ct.startsWith('multipart/form-data')) return next();
  try {
    await ensureUploadDir();
    upload.single('file')(req, res, (err) => {
      if (err) return next(err);
      next();
    });
  } catch (err) {
    next(err);
  }
}

// POST /v1/messages — send a private message (optionally with image/video) to the admin.
router.post(
  '/',
  installationAuth,
  messageLimiter,
  parseMessageUpload,
  async (req, res, next) => {
    const cleanupTmp = () =>
      req.file ? fs.unlink(req.file.path).catch(() => {}) : Promise.resolve();
    try {
      const rawBody = { ...(req.body ?? {}) };
      if (rawBody.status_id === '') delete rawBody.status_id;
      if (rawBody.status_text === '') delete rawBody.status_text;
      const parsed = messageSchema.safeParse(rawBody);
      if (!parsed.success) {
        await cleanupTmp();
        return res.status(422).json({
          error: { code: 'validation_error', message: 'Invalid request data.', details: parsed.error.flatten() },
        });
      }
      const bodyText = String(parsed.data.body || '').trim();
      if (!bodyText && !req.file) {
        return res.status(422).json({
          error: { code: 'validation_error', message: 'Message body or media file is required.' },
        });
      }

      let mediaId = null;
      if (req.file) {
        const asset = await ingestUpload({
          tmpPath: req.file.path,
          originalName: req.file.originalname,
          declaredMime: req.file.mimetype,
          sizeBytes: req.file.size,
          createdBy: `install:${req.installation.id}`,
        });
        mediaId = asset.id;
      }

      const msgId = newId();
      const now = nowIso();
      insertRow('user_messages', {
        id: msgId,
        installation_id: req.installation.id,
        body: bodyText,
        kind: parsed.data.kind,
        status: 'pending',
        media_id: mediaId,
        status_id: parsed.data.status_id ? String(parsed.data.status_id).slice(0, 120) : null,
        status_text: parsed.data.status_text ? String(parsed.data.status_text).slice(0, 500) : null,
        created_at: now,
        updated_at: now,
      });
      // Private sync event scoped to this installation only.
      await emitEvent({
        kind: 'message.upsert',
        entity: 'message',
        entityId: msgId,
        installationId: req.installation.id,
      });
      res.status(201).json({
        message_id: msgId,
        status: 'pending',
        media_id: mediaId,
        media_url: mediaId ? `${config.apiPublicBase}/v1/media/${mediaId}` : null,
      });
    } catch (err) {
      await cleanupTmp();
      next(err);
    }
  }
);

// GET /v1/messages/mine — ONLY the caller's own messages, with admin replies.
router.get('/mine', installationAuth, validate(paginationSchema, 'query'), async (req, res, next) => {
  try {
    const { page, per_page } = req.query;
    const where = 'm.installation_id = ?';
    const params = [req.installation.id];
    const total = get(null, `SELECT COUNT(*) AS c FROM user_messages m WHERE ${where}`, params).c;
    const rows = all(
      'user_messages',
      `SELECT m.*, ma.mime AS media_mime
         FROM user_messages m
         LEFT JOIN media_assets ma ON ma.id = m.media_id
        WHERE ${where}
        ORDER BY m.created_at DESC
        LIMIT ? OFFSET ?`,
      [...params, per_page, (page - 1) * per_page]
    );
    // Attach replies per message (N+1 is fine at this scale; privacy-scoped).
    const data = rows.map((m) => {
      const replies = all(
        'admin_replies',
        'SELECT * FROM admin_replies WHERE message_id = ? ORDER BY created_at ASC',
        [m.id]
      );
      return { ...serializeMessage({ ...m, replies }) };
    });
    res.json(paginated(data, total, page, per_page));
  } catch (err) {
    next(err);
  }
});

export default router;
