# Architecture

![Architecture](images/architecture.svg)

## Backend (`server/src/main/java/com/homecinema`)

| Package | Role |
|---|---|
| `library/scanner` | `MediaScanner` (folder watcher and scheduled scan), `FilenameParser` |
| `library/matcher` | `FileMatcherService`: match files to TMDb every 2 minutes |
| `media/ffmpeg`, `media/tracks` | Probe files, detect audio and subtitle tracks |
| `media/stream` | On-demand HLS and its cache ([Streaming](STREAMING.md)) |
| `subtitles` | OpenSubtitles search and download |
| `catalog` | Titles, seasons, episodes, `TmdbMetadataProvider` |
| `playback` | Stream endpoints, subtitles, watch progress |
| `users` | Profiles |
| `requests`, `admin`, `settings`, `devices`, `bootstrap`, `jobs` | Supporting features |
| `config` | Properties, CORS, static resources |

SQLite with a single pooled connection and WAL; Flyway migrations.

## Frontend (`web/src`)
`features/` holds one folder per screen, `api/` the Axios clients, `tv/` D-pad focus navigation, `i18n/` English and Spanish.

## Switching servers
`api/servers.ts` keeps the server list in the browser. Storage is private to each address, so the list is passed in the URL fragment when switching.

## TV app (`tv-app/`)
A single activity with a WebView. It stores the home address, an optional outside one (used when the home one does not answer `/api/v1/health`) and the last five that worked. A page loaded from another address becomes the new home address.

## Packaging
Maven builds the frontend into the JAR. `scripts/build-portable.ps1` produces the Windows ZIP with FFmpeg.

## Users
Migration `V2__remove_auth` leaves a `system` user, the main profile. More profiles can be added; each keeps its own progress and requests.
