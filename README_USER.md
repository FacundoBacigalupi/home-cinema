# HomeCinema — User Guide

HomeCinema is a personal media server that runs on your home network. It lets you stream your movie and TV collection from any device on your LAN — no internet required for playback.

## Installation

1. **Extract** `HomeCinema-x.x.x.zip` to any folder (e.g. `C:\HomeCinema`).
2. **Add your media** — copy (or move) your video files into the folders inside:
   - `media\movies\` — movies (e.g. `The Matrix (1999).mkv`)
   - `media\series\` — TV shows (e.g. `Breaking Bad\S01E01.mkv`)
3. **Run** `HomeCinema.bat` (double-click).
   - A browser window opens automatically at `http://localhost:8090`.

## Accessing from other devices

While HomeCinema is running, open a browser on any phone, tablet, TV, or computer on your Wi-Fi and go to the URL shown in the HomeCinema window — something like `http://192.168.1.50:8090`.

## File naming

HomeCinema reads filenames to identify your media:

| Format | Example |
|--------|---------|
| Movie | `The Matrix (1999).mkv` |
| Movie (no year) | `Inception.mp4` |
| Episode | `Breaking Bad S01E01.mkv` |
| Episode (alt) | `Friends 1x01.avi` |

Supported containers: `.mkv`, `.mp4`, `.avi`, `.mov`, `.m4v`, `.ts`

Embedded subtitles and audio tracks are detected automatically.

## Watching

- Click any poster to open the title page.
- Press **Play** to start streaming.
- The player automatically **resumes from where you left off** — just press Play again.

### Player controls

| Action | Keyboard | On-screen |
|--------|----------|-----------|
| Play / Pause | `Space` | ▶/⏸ button |
| Seek forward 10 s | `→` | Drag progress bar |
| Seek back 10 s | `←` | Drag progress bar |
| Volume up/down | `↑` / `↓` | — |
| Fullscreen | `F` | ⛶ button |
| Back | `Escape` | ← button |

## Requesting titles

If a movie or show isn't in your library, search for it in the catalog and click **Request**. Requests are visible to the admin in the Requests section.

## Settings

- **Interface language** — switch between English and Español.
- **TMDb API Key** — enables movie/show artwork and the global catalog. Get a free key at [themoviedb.org/settings/api](https://www.themoviedb.org/settings/api).
- **Server info** — shows the LAN URL(s) to share with family members.

## Admin panel

Accessible from the nav bar (admin account only):

- **Scan library** — rescans your media folders immediately.
- **Identify files** — matches unidentified files to TMDb metadata (requires TMDb API key).
- **Clear HLS cache** — forces all videos to be re-encoded on next play. Use this if a video plays incorrectly or shows a wrong duration.
- **Jobs** — shows background tasks (scans, HLS encoding).
- **Errors** — files that couldn't be processed, with details.
- **Users** — add or remove user accounts.

## Stopping the server

Close the `HomeCinema.bat` window (or press `Ctrl+C` in it).

## Troubleshooting

| Problem | Solution |
|---------|----------|
| Browser doesn't open automatically | Go to `http://localhost:8090` manually |
| Files not showing up | Check file naming format; click **Scan Library** in Admin |
| Video won't play | FFmpeg is bundled — check Admin → Errors for details |
| First play is slow | First play of a file triggers full HLS encoding — wait a few minutes, a spinner is shown |
| Video has wrong duration or cuts short | Click **Clear HLS Cache** in Admin, then play again |
| Port already in use | Edit `config\application.yaml` and change `server.port` |

All data (database, HLS cache, poster cache) is stored inside the HomeCinema folder. To uninstall, just delete the folder.
