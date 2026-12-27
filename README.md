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
| Java JDK | 21+ |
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
java -jar target/homecinema-server-1.0.0.jar
```

Open `http://localhost:8090` in any browser. No Node.js or npm required at runtime.

### Portable Windows ZIP

```powershell
# FFmpeg binaries must be at server\tools\ffmpeg\bin\ffmpeg.exe and ffprobe.exe
.\scripts\build-portable.ps1
```

Output: `dist/HomeCinema-1.0.0.zip` — extract anywhere and run `HomeCinema.bat`. Contains the JAR, FFmpeg binaries, default config, and empty media/data/cache folders.

### Docker

```bash
docker compose up -d --build
```

Put your videos in `./media/movies` and `./media/series`, or change the volume in `docker-compose.yml`. The image has not been built or tested yet.

## Android TV app

`tv-app/` is a small native app that shows HomeCinema full screen. Build it with the Android SDK (platform and build tools) and a JDK; no Gradle needed:

```powershell
.\tv-app\build.ps1 -Sdk <android-sdk> -Jdk <jdk> -Out server\data\tv.apk
```

The app asks for the server address at home and, optionally, a second one for outside (for example a [Tailscale](https://tailscale.com) address), and uses the second only when the first does not answer. Hold Back (or press Menu) to change them; addresses that have worked are offered as buttons.

With the computer off, the app shows its own catalog from TMDb (where to watch included) and keeps the requests made there; they are sent the next time the app reaches the server. It uses the TMDb key copied from the server while it was on.

On any device, **Settings → Servers** keeps a list of server addresses and switches between them. The second address and Tailscale are optional: at home the local address is enough.

The server offers `data/tv.apk` at `http://<computer>:8090/tv.apk`, so the TV can install it over Wi-Fi (for example with the Downloader app). Keep the signing key (`homecinema-tv.keystore` in your home folder) to be able to update the app.
### Start with Windows

```powershell
.\scripts\autostart.ps1 -Start          # add -Java <javaw.exe> if Java is not on the PATH
.\scripts\autostart.ps1 -Remove
```

It starts the server from `server/target` when you sign in. The first time, allow Java in the Windows firewall prompt, or other devices will not reach it. Stop the server before rebuilding.

## Tests

```bash
cd server
mvn test
```

## Configuration

The server reads config from (in order of precedence):

1. `config/application.yaml` next to the JAR (portable mode)
2. `server/src/main/resources/application.yaml` (dev default)
3. Environment variables: `HOMECINEMA_MOVIES_PATH`, `HOMECINEMA_SERIES_PATH`, `HOMECINEMA_FFMPEG`, etc. (see `application.yaml`)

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
    apiKey: ""                                 # or set it from the Settings page
  streaming:
    cachePath: ./cache/hls
    maxTranscodes: 2                           # videos re-encoded at the same time
    maxCacheGb: 20
```

## Database

SQLite file at `data/homecinema.db` (created on first run). Flyway migrations run automatically from `server/src/main/resources/db/migration/`.

## API

See [Docs/API.md](Docs/API.md).

## Tech stack

- **Backend**: Spring Boot 3.3, Spring Data JPA, Hibernate 6, Flyway, SQLite
- **Frontend**: React 18, TypeScript, Vite 5, Tailwind CSS 3, hls.js, react-i18next, Axios
- **Media**: FFmpeg (HLS transcoding), ffprobe (stream analysis)
- **Metadata**: TMDb API v3 via WebClient

## Tested on

- PC (Windows 11) — Chrome, Edge
- Android TV — the `tv-app` APK, at home and through Tailscale

## Potential improvements

Tracked in [TODO.md](TODO.md).

## License

[MIT](LICENSE) © 2026 Facundo Bacigalupi. Third-party assets, models and libraries keep their own licenses.
