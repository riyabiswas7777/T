-- Migration 004: optional media attachment and replied-status context on user_messages
ALTER TABLE user_messages ADD COLUMN media_id TEXT NULL REFERENCES media_assets(id) ON DELETE SET NULL ON UPDATE CASCADE;
ALTER TABLE user_messages ADD COLUMN status_id TEXT NULL;
ALTER TABLE user_messages ADD COLUMN status_text TEXT NULL;
CREATE INDEX user_messages_media_id_idx ON user_messages(media_id);
