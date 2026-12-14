ALTER TABLE post_reports ADD COLUMN comment_id UUID REFERENCES comments (id) ON DELETE CASCADE;

ALTER TABLE post_reports DROP CONSTRAINT post_reports_post_id_reporter_id_key;

CREATE UNIQUE INDEX uq_post_reports_post_reporter ON post_reports (post_id, reporter_id) WHERE comment_id IS NULL;

CREATE UNIQUE INDEX uq_post_reports_comment_reporter ON post_reports (comment_id, reporter_id)
    WHERE comment_id IS NOT NULL;
