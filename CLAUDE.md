# CLAUDE.md

LAN media server: Spring Boot 3.3 (`server/`, port 8090) + React 18 + Vite (`web/`).

## Commands
- `cd server && mvn spring-boot:run`
- `cd web && npm run dev` (proxies to 8090)
- `cd server && mvn package -DskipTests` (single JAR); `scripts\build-portable.ps1`

## Rules
- Schema changes are new Flyway migrations.
- UI strings go in both `web/src/i18n/locales/en.json` and `es.json`.
- New SPA routes must also be forwarded in `WebConfig.addViewControllers`.
- Everything must work with a remote control (D-pad) too.
- There is no authentication; do not write code or docs that assume a logged-in user.

## Docs
`Docs/ARCHITECTURE.md`, `Docs/STREAMING.md`, `Docs/API.md`, `TODO.md`. No tests.
