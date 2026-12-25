-- Nullable observability metadata; event payload/schemaVersion and business semantics are unchanged.
ALTER TABLE outbox_event ADD COLUMN trace_id CHAR(32) CHARACTER SET ascii COLLATE ascii_bin NULL;
