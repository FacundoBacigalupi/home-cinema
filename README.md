# HomeCinema

> 📚 Educational project, built with the help of AI.

Personal LAN media server with a Netflix-style UI. Streams your local video library over HTTP using HLS, with TMDb metadata integration for browsing and requesting titles.

![Home screen](Docs/images/home.png)

*Screenshot taken with invented sample titles and no artwork.*

![Architecture](Docs/images/architecture.svg)

**Documentation:** [User guide](README_USER.md) · [Architecture](Docs/ARCHITECTURE.md) · [Streaming](Docs/STREAMING.md) · [API](Docs/API.md) · [TODO](TODO.md)

> **No authentication.** Anyone on the network can use every endpoint, including the admin ones. Run it only on a network you trust and never expose the port to the internet.

## Prerequisites

| Tool | Version |
|------|---------|
| Java JDK | 25+ |
| Maven | 3.9+ |
| Node.js | 20+ (managed automatically by frontend-maven-plugin) |
| FFmpeg | 6.x — binaries expected at `server/tools/ffmpeg/bin/` (no system install needed) |

## Quick start (dev)

```bash
# 1. Start the backend
cd server
mvn spring-boot:run

# 2. In a separate terminal, start the frontend dev server
cd web
npm install
npm run dev
```

The Vite dev server at `http://localhost:5173` proxies `/api`, `/hls`, and `/posters` to the backend at `http://localhost:8090`.

The TMDb API key is set from the Settings page or the configuration file.

## Running as end user (no dev tools needed)

Build a single portable JAR that includes the React frontend:

```bash
cd server
mvn package -DskipTests
java -jar target/home-cinema-1.0.0.jar
```

Open `http://localhost:8090` in any browser. No Node.js or npm required at runtime.

### Portable Windows ZIP

```powershell
# FFmpeg binaries must be at server\tools\ffmpeg\bin\ffmpeg.exe and ffprobe.exe
.\scripts\build-portable.ps1
```

Output: `dist/HomeCinema-1.0.0.zip` — extract anywhere and run `HomeCinema.bat`. Contains the JAR, FFmpeg binaries, default config, and empty media/data/cache folders.

## Configuration

The server reads config from (in order of precedence):

1. `config/application.yaml` next to the JAR (portable mode)
2. `server/src/main/resources/application.yaml` (dev default)
3. Environment variables: `HOMECINEMA_MEDIA_MOVIESPATH`, etc.

Key settings:

```yaml
homecinema:
  media:
    moviesPath: ./media/movies
    seriesPath: ./media/series
  ffmpeg:
    ffmpegPath:  ./tools/ffmpeg/bin/ffmpeg    # bundled — no system install needed
    ffprobePath: ./tools/ffmpeg/bin/ffprobe
  metadata:
    tmdbApiKey: ""                             # set via Settings page or here
  streaming:
    hlsCachePath: ./cache/hls
```

## Database

SQLite file at `data/homecinema.db` (created on first run). Flyway migrations run automatically from `server/src/main/resources/db/migration/`.

## API

See [Docs/API.md](Docs/API.md).

## Tech stack

- **Backend**: Spring Boot 3.3, Spring Data JPA, Hibernate 6, Flyway, SQLite, jjwt 0.12
- **Frontend**: React 18, TypeScript, Vite 5, Tailwind CSS 3, hls.js, react-i18next, Axios
- **Media**: FFmpeg (HLS transcoding), ffprobe (stream analysis)
- **Metadata**: TMDb API v3 via WebClient

## Tested on

- PC (Windows 11) — Chrome, Edge
- Android TV — browser-based, D-pad navigation supported

## Potential improvements

Tracked in [TODO.md](TODO.md).

## License

[MIT](LICENSE) © 2026 Facundo Bacigalupi. Third-party assets, models and libraries keep their own licenses.
