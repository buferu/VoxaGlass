CREATE TABLE folders (
    id TEXT PRIMARY KEY NOT NULL,
    parent_id TEXT REFERENCES folders(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    color_hex TEXT,
    icon_key TEXT,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL
);

CREATE TABLE notebooks (
    id TEXT PRIMARY KEY NOT NULL,
    folder_id TEXT REFERENCES folders(id) ON DELETE SET NULL,
    title TEXT NOT NULL,
    cover_uri TEXT,
    color_hex TEXT,
    tags_json TEXT NOT NULL DEFAULT '[]',
    default_voice_id TEXT NOT NULL,
    default_speed REAL NOT NULL DEFAULT 1.0,
    default_pitch REAL NOT NULL DEFAULT 0.0,
    language_code TEXT NOT NULL DEFAULT 'ru',
    view_mode TEXT NOT NULL DEFAULT 'CELLS', -- 'CONTINUOUS' | 'CELLS'
    last_played_cell_id TEXT,
    last_played_word_index INTEGER NOT NULL DEFAULT 0,
    is_pinned INTEGER NOT NULL DEFAULT 0,
    is_favorite INTEGER NOT NULL DEFAULT 0,
    is_archived INTEGER NOT NULL DEFAULT 0,
    deleted_at INTEGER, -- Non-null = in Trash (30-day retention)
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);

CREATE TABLE cells (
    id TEXT PRIMARY KEY NOT NULL,
    notebook_id TEXT NOT NULL REFERENCES notebooks(id) ON DELETE CASCADE,
    section_title TEXT,
    sort_order INTEGER NOT NULL,
    raw_text TEXT NOT NULL,
    director_note TEXT, -- Visual cue only, never spoken
    voice_id_override TEXT,
    speed_override REAL,
    pitch_override REAL,
    volume_gain_db REAL NOT NULL DEFAULT 0.0,
    pause_before_ms INTEGER NOT NULL DEFAULT 0,
    pause_after_ms INTEGER NOT NULL DEFAULT 350,
    color_tag TEXT,
    is_muted INTEGER NOT NULL DEFAULT 0,
    is_collapsed INTEGER NOT NULL DEFAULT 0,
    cached_duration_ms INTEGER NOT NULL DEFAULT 0,
    word_timings_blob BLOB, -- Compact CBOR array of (charStart, charEnd, startMs, endMs)
    updated_at INTEGER NOT NULL
);

CREATE VIRTUAL TABLE cells_fts USING fts5(
    cell_id UNINDEXED,
    notebook_id UNINDEXED,
    raw_text,
    director_note,
    tokenize = 'unicode61 remove_diacritics 0'
);

CREATE TABLE notebook_revisions (
    id TEXT PRIMARY KEY NOT NULL,
    notebook_id TEXT NOT NULL REFERENCES notebooks(id) ON DELETE CASCADE,
    snapshot_json TEXT NOT NULL,
    label TEXT,
    created_at INTEGER NOT NULL
);

CREATE TABLE pronunciation_rules (
    id TEXT PRIMARY KEY NOT NULL,
    notebook_id TEXT REFERENCES notebooks(id) ON DELETE CASCADE, -- NULL = global rule
    language_code TEXT NOT NULL,
    source_pattern TEXT NOT NULL,
    replacement_text TEXT NOT NULL,
    is_regex INTEGER NOT NULL DEFAULT 0,
    is_case_sensitive INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE installed_voices (
    id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL,
    language_code TEXT NOT NULL,
    engine_type TEXT NOT NULL, -- 'sherpa_vits' | 'kokoro' | 'rvc_timbre' | 'zero_shot'
    category TEXT NOT NULL,
    storage_uri TEXT NOT NULL, -- Internal path or SAF DocumentFile URI
    size_bytes INTEGER NOT NULL,
    sha256 TEXT NOT NULL,
    version TEXT NOT NULL,
    is_bundled INTEGER NOT NULL DEFAULT 0,
    is_favorite INTEGER NOT NULL DEFAULT 0,
    default_speed REAL NOT NULL DEFAULT 1.0,
    default_pitch REAL NOT NULL DEFAULT 0.0,
    installed_at INTEGER NOT NULL
);
ALTER TABLE notebooks ADD COLUMN payload TEXT NOT NULL DEFAULT '';
CREATE INDEX cells_by_book ON cells(notebook_id, sort_order);
CREATE INDEX versions_by_book ON notebook_revisions(notebook_id, created_at);
