# Architecture

![Architecture](images/architecture.svg)

## Backend (`server/src/main/java/com/homecinema`)

| Package | Role |
|---|---|
| `library/scanner` | `MediaScanner` (folder watcher and scheduled scan), `FilenameParser` |
| `library/matcher` | `FileMatcherService`: match files to TMDb every 2 minutes |
| `media/ffmpeg`, `media/tracks` | Probe files, detect audio and subtitle tracks, build HLS |
| `catalog` | Titles, seasons, episodes, `TmdbMetadataProvider` |
| `playback` | HLS preparation, subtitles, watch progress |
| `requests`, `admin`, `settings`, `devices`, `bootstrap`, `jobs`, `users` | Supporting features |
| `config` | Properties, CORS/security, static resources, segment caching |

SQLite with a single pooled connection and WAL; Flyway migrations.

## Frontend (`web/src`)
`features/` holds one folder per screen, `api/` the Axios clients, `tv/` D-pad focus navigation, `i18n/` English and Spanish.

## Packaging
Maven builds the frontend into the JAR. `scripts/build-portable.ps1` produces the Windows ZIP with FFmpeg.

## Users
Migration `V2__remove_auth` leaves a single `system` user that owns progress and requests.
