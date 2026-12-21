# TODO

## Bugs
- [ ] The periodic scan runs about every 16.7 h, not every 60 min: `fixedDelayString` appends `000000` to the minutes. Use `fixedDelayString` with an ISO duration or `timeUnit = TimeUnit.MINUTES`.
- [ ] `POST /devices/pairing/confirm` and `PATCH /settings/user-preferences` look up the logged-in username, which never exists since auth was removed, so they fail.

## Security
- [ ] Decide on auth: restore it (at least for admin and settings) or delete the leftover `requireLogin`, `jwtSecret`, `lanOnly` settings, which nothing enforces.
- [ ] Tighten CORS: `http://172.*` also matches public addresses.
- [ ] `PATCH /settings` accepts any key; validate it.

## Medium
- [ ] Update `README_USER.md`: it still describes accounts and user management.
- [ ] Tests, starting with `FilenameParser` and `PlaybackService`.
- [ ] Progressive playback while FFmpeg is still encoding.
- [ ] Keep FFmpeg's error output for the Errors screen (it is discarded).
- [ ] Limit concurrent transcodes and cap the cache size.

## Ideas
- [ ] Quality profiles (720p / 1080p / original).
- [ ] External subtitle search.
- [ ] Docker image.
- [ ] Per-profile progress.
