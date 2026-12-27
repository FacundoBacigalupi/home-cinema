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
| GET | `/api/v1/server/info` |
| GET | `/api/v1/catalog/home` |
| GET | `/api/v1/catalog/search` |
| GET | `/api/v1/catalog/titles/{id}` |
| GET | `/api/v1/catalog/genres` |
| GET | `/api/v1/catalog/providers?type=&externalId=` |
| GET | `/api/v1/catalog/discover` |
| GET | `/api/v1/catalog/requested` |
| GET | `/api/v1/catalog/new/movies` |
| GET | `/api/v1/catalog/new/series` |
| POST | `/api/v1/devices/pairing/start` |
| POST | `/api/v1/devices/pairing/confirm` |
| GET | `/api/v1/library/titles` |
| GET | `/api/v1/library/recently-added` |
| GET | `/api/v1/library/unmatched` |
| GET | `/api/v1/playback/media/{mediaFileId}/tracks` |
| POST | `/api/v1/playback/media/{mediaFileId}/stream?quality=` |
| GET | `/api/v1/playback/streams/{key}` |
| GET | `/api/v1/playback/media/{mediaFileId}/subtitles/search?languages=es,en` |
| POST | `/api/v1/playback/media/{mediaFileId}/subtitles/download` |
| GET | `/api/v1/profiles` |
| POST | `/api/v1/profiles` |
| DELETE | `/api/v1/profiles/{id}` |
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

## Profiles

Progress and requests belong to the profile named by the `X-Profile-Id` header; without it, to the main profile. Profiles have no password.

## Settings

`PATCH /api/v1/settings` accepts `metadata.tmdbApiKey`, `metadata.region`, `ui.defaultLanguage`, `subtitles.opensubtitlesApiKey`, `subtitles.opensubtitlesUsername` and `subtitles.opensubtitlesPassword`. The password is never returned.

## Video

`GET /hls/{key}/master.m3u8`, `/hls/{key}/{v|a0|…}/index.m3u8` and `/hls/{key}/{v|a0|…}/seg_{index}.ts`. See [Streaming](STREAMING.md).

Managing files (used by the admin screen; errors are `400 {"code": …}`):

| Endpoint | Does |
|---|---|
| `GET /api/v1/admin/files` | Every video file |
| `DELETE /api/v1/admin/files/{id}` | Delete from disk and library |
| `DELETE /api/v1/admin/titles/{id}` | Delete every video of a title (all episodes of a series) |
| `POST /api/v1/admin/files/{id}/identify` | `{externalId, type, season, episode}` |
| `POST /api/v1/admin/upload?kind=movie\|series&show=&name=` | Body is the file (`application/octet-stream`) |
| `GET`, `POST /api/v1/admin/import` | List the import folder; add `{paths, kind, show}` |

`DELETE /api/v1/requests/title/{titleId}` removes the requests for a title.

`/posters/**` serves cached artwork. `GET /tv.apk` downloads the TV app from `data/tv.apk`, if present. Cross-origin requests are accepted only from this computer and private network addresses.
