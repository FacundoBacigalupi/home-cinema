# API

Base server: `http://<host>:8090`. No authentication.

| Method | Path |
|---|---|
| POST | `/api/v1/admin/scan` |
| GET | `/api/v1/admin/scan/status` |
| POST | `/api/v1/admin/match` |
| POST | `/api/v1/admin/cache/hls/clear` |
| GET | `/api/v1/admin/jobs` |
| GET | `/api/v1/admin/errors` |
| POST | `/api/v1/admin/errors/{id}/resolve` |
| GET | `/api/v1/admin/stats` |
| GET | `/api/v1/health` |
| GET | `/api/v1/bootstrap/status` |
| POST | `/api/v1/bootstrap/initialize` |
| GET | `/api/v1/server/info` |
| GET | `/api/v1/catalog/home` |
| GET | `/api/v1/catalog/search` |
| GET | `/api/v1/catalog/titles/{id}` |
| GET | `/api/v1/catalog/genres` |
| GET | `/api/v1/catalog/discover` |
| GET | `/api/v1/catalog/requested` |
| GET | `/api/v1/catalog/new/movies` |
| GET | `/api/v1/catalog/new/series` |
| POST | `/api/v1/devices/pairing/start` |
| POST | `/api/v1/devices/pairing/confirm` |
| GET | `/api/v1/library/titles` |
| GET | `/api/v1/library/recently-added` |
| GET | `/api/v1/library/unmatched` |
| GET | `/api/v1/playback/media/{mediaFileId}/status` |
| GET | `/api/v1/playback/media/{mediaFileId}/manifest.m3u8` |
| POST | `/api/v1/playback/media/{mediaFileId}/prepare` |
| GET | `/api/v1/playback/media/{mediaFileId}/tracks` |
| POST | `/api/v1/playback/progress` |
| GET | `/api/v1/playback/continue-watching` |
| GET | `/api/v1/playback/media/{mediaFileId}/progress` |
| GET | `/api/v1/playback/media/{mediaFileId}/adjacent` |
| GET | `/api/v1/playback/media/{mediaFileId}/subtitles/{trackId}.vtt` |
| POST | `/api/v1/requests` |
| GET | `/api/v1/requests` |
| GET | `/api/v1/requests/mine` |
| GET | `/api/v1/admin/requests` |
| PATCH | `/api/v1/admin/requests/{id}` |
| GET | `/api/v1/settings` |
| PATCH | `/api/v1/settings` |
| GET | `/api/v1/settings/languages` |
| GET | `/api/v1/settings/media-paths` |
| PATCH | `/api/v1/settings/user-preferences` |

Static: `/hls/**` (segments), `/posters/**` (cached artwork).
