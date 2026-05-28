-- HomeCinema initial schema

CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    role TEXT NOT NULL DEFAULT 'USER',
    preferred_ui_language TEXT NOT NULL DEFAULT 'en',
    preferred_content_language TEXT DEFAULT NULL,
    created_at TEXT NOT NULL DEFAULT (datetime('now'))
);

CREATE TABLE IF NOT EXISTS devices (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER REFERENCES users(id),
    name TEXT NOT NULL,
    type TEXT NOT NULL DEFAULT 'WEB',
    pairing_code TEXT,
    trusted INTEGER NOT NULL DEFAULT 0,
    last_seen_at TEXT
);

CREATE TABLE IF NOT EXISTS settings (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    key TEXT NOT NULL,
    value TEXT,
    scope TEXT NOT NULL DEFAULT 'global'
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_settings_key_scope ON settings(key, scope);

CREATE TABLE IF NOT EXISTS genres (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    provider_id TEXT,
    provider TEXT NOT NULL DEFAULT 'tmdb',
    name_key TEXT NOT NULL,
    media_type TEXT NOT NULL DEFAULT 'ALL'
);

CREATE TABLE IF NOT EXISTS titles (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    provider TEXT NOT NULL DEFAULT 'tmdb',
    external_id TEXT NOT NULL,
    type TEXT NOT NULL,
    title TEXT NOT NULL,
    original_title TEXT,
    overview TEXT,
    release_date TEXT,
    poster_path TEXT,
    backdrop_path TEXT,
    original_language TEXT,
    vote_average REAL DEFAULT 0,
    vote_count INTEGER DEFAULT 0,
    popularity REAL DEFAULT 0,
    status TEXT NOT NULL DEFAULT 'NOT_AVAILABLE',
    metadata_language TEXT,
    fetched_at TEXT,
    created_at TEXT NOT NULL DEFAULT (datetime('now')),
    updated_at TEXT NOT NULL DEFAULT (datetime('now'))
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_titles_provider_external ON titles(provider, external_id);
CREATE INDEX IF NOT EXISTS idx_titles_status ON titles(status);
CREATE INDEX IF NOT EXISTS idx_titles_type ON titles(type);

CREATE TABLE IF NOT EXISTS title_genres (
    title_id INTEGER NOT NULL REFERENCES titles(id),
    genre_id INTEGER NOT NULL REFERENCES genres(id),
    PRIMARY KEY (title_id, genre_id)
);

CREATE TABLE IF NOT EXISTS seasons (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title_id INTEGER NOT NULL REFERENCES titles(id),
    season_number INTEGER NOT NULL,
    name TEXT,
    overview TEXT,
    poster_path TEXT,
    air_date TEXT,
    episode_count INTEGER DEFAULT 0,
    UNIQUE(title_id, season_number)
);

CREATE TABLE IF NOT EXISTS episodes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title_id INTEGER NOT NULL REFERENCES titles(id),
    season_id INTEGER REFERENCES seasons(id),
    episode_number INTEGER NOT NULL,
    season_number INTEGER NOT NULL,
    episode_title TEXT,
    overview TEXT,
    air_date TEXT,
    still_path TEXT,
    vote_average REAL DEFAULT 0,
    runtime INTEGER DEFAULT 0,
    UNIQUE(title_id, season_number, episode_number)
);

CREATE TABLE IF NOT EXISTS media_files (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title_id INTEGER REFERENCES titles(id),
    episode_id INTEGER REFERENCES episodes(id),
    path TEXT NOT NULL UNIQUE,
    file_size INTEGER,
    checksum TEXT,
    container TEXT,
    duration_sec INTEGER DEFAULT 0,
    width INTEGER DEFAULT 0,
    height INTEGER DEFAULT 0,
    video_codec TEXT,
    audio_summary TEXT,
    status TEXT NOT NULL DEFAULT 'PROCESSING',
    hls_ready INTEGER NOT NULL DEFAULT 0,
    added_at TEXT NOT NULL DEFAULT (datetime('now')),
    updated_at TEXT NOT NULL DEFAULT (datetime('now'))
);
CREATE INDEX IF NOT EXISTS idx_media_files_status ON media_files(status);
CREATE INDEX IF NOT EXISTS idx_media_files_title ON media_files(title_id);

CREATE TABLE IF NOT EXISTS media_tracks (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    media_file_id INTEGER NOT NULL REFERENCES media_files(id),
    stream_index INTEGER NOT NULL,
    type TEXT NOT NULL,
    source TEXT NOT NULL DEFAULT 'EMBEDDED',
    codec TEXT,
    language_code TEXT,
    display_name TEXT,
    is_default INTEGER NOT NULL DEFAULT 0,
    is_forced INTEGER NOT NULL DEFAULT 0,
    is_commentary INTEGER NOT NULL DEFAULT 0,
    channels TEXT,
    bitrate INTEGER,
    external_path TEXT
);
CREATE INDEX IF NOT EXISTS idx_media_tracks_file ON media_tracks(media_file_id);

CREATE TABLE IF NOT EXISTS watch_progress (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL REFERENCES users(id),
    media_file_id INTEGER NOT NULL REFERENCES media_files(id),
    position_sec INTEGER NOT NULL DEFAULT 0,
    duration_sec INTEGER NOT NULL DEFAULT 0,
    completed INTEGER NOT NULL DEFAULT 0,
    updated_at TEXT NOT NULL DEFAULT (datetime('now')),
    UNIQUE(user_id, media_file_id)
);

CREATE TABLE IF NOT EXISTS requests (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL REFERENCES users(id),
    title_id INTEGER NOT NULL REFERENCES titles(id),
    status TEXT NOT NULL DEFAULT 'PENDING',
    note TEXT,
    created_at TEXT NOT NULL DEFAULT (datetime('now')),
    fulfilled_at TEXT,
    UNIQUE(user_id, title_id)
);

CREATE TABLE IF NOT EXISTS jobs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    type TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING',
    progress INTEGER DEFAULT 0,
    target_id TEXT,
    target_type TEXT,
    message TEXT,
    error TEXT,
    created_at TEXT NOT NULL DEFAULT (datetime('now')),
    updated_at TEXT NOT NULL DEFAULT (datetime('now'))
);
CREATE INDEX IF NOT EXISTS idx_jobs_status ON jobs(status);

CREATE TABLE IF NOT EXISTS scan_errors (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    path TEXT NOT NULL,
    error_code TEXT,
    message TEXT,
    resolved INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL DEFAULT (datetime('now'))
);
