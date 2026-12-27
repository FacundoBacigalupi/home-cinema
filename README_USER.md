# HomeCinema — User Guide

HomeCinema is a personal media server that runs on your home network. It lets you stream your movie and TV collection from any device on your LAN — no internet required for playback.

## Installation

1. **Extract** `HomeCinema-x.x.x.zip` to any folder (e.g. `C:\HomeCinema`).
2. **Add your media** — copy (or move) your video files into the folders inside:
   - `media\movies\` — movies (e.g. `The Matrix (1999).mkv`)
   - `media\series\` — TV shows (e.g. `Breaking Bad\S01E01.mkv`)
3. **Run** `Install.bat` (double-click), once. HomeCinema then starts by itself when you sign in to Windows, and **HomeCinema Admin** appears on the desktop.
   - If Windows asks about the firewall, allow Java, or other devices will not reach it.
   - To run it only once instead, use `HomeCinema.bat`.

Nothing else needs to be installed: the ZIP brings its own Java.

## Adding videos from another computer

On the other computer, open `http://<server address>:8090/admin`, choose **Movie** or **Series** and upload the files. They can be played as soon as the upload ends. Keep the page open meanwhile: an upload that is cut off starts over.

- **Same Wi-Fi:** use the server's address on the network (such as `192.168.1.50`).
- **Another place:** install [Tailscale](https://tailscale.com) on both computers with the same account and use the server's Tailscale address. Nothing has to be done at the server while you upload.

Set the server computer to never sleep while plugged in (Windows Settings → System → Power).

## Accessing from other devices

While HomeCinema is running, open a browser on any phone, tablet, TV, or computer on your Wi-Fi and go to the URL shown in the HomeCinema window — something like `http://192.168.1.50:8090`.

## Android TV app

On the TV, install the **Downloader** app and open `http://<computer address>:8090/tv.apk`. The file is offered only if `data\tv.apk` exists in the HomeCinema folder (see the README to build it).

The first time, type the server address. To change it later, **hold Back** for a second (or press Menu). Addresses that have worked are offered as buttons.

### Updates

When the server has a newer app, the TV shows **Hay una actualización de HomeCinema** after connecting. Choose **Instalar** and confirm on Android's screen; the first time, Android also asks to allow HomeCinema to install apps. To update a server computer, put the new `tv.apk` and `tv.apk.version` in its `data` folder.

### Without a connection to the server

The app looks the same and shows **No connection to the server** below the top bar, if it has connected at least once since the TMDb key was set. You can browse and search the catalog, see where to watch each title and your library, and **Request** titles; requests are sent the next time the app finds the server. Watching your own files, settings and administration come back with the connection, and the sign turns into a **Connect** button.

## Watching away from home (optional)

The TV and the computer only need to be on the same network. To reach the computer from somewhere else, install [Tailscale](https://tailscale.com) on the computer and on the device, with the same account, and use the computer's Tailscale address (it starts with `100.`). In the TV app, type it as the address outside the home; it is used only when the home address does not answer.

Videos start in 480p when opened through a Tailscale address (the quality button changes it). Expect lower quality this way: it depends on the computer's upload speed, and a modest TV may stutter at 1080p or 720p, so try 480p. Do not open port 8090 to the internet: HomeCinema has no passwords.

## Updates

A computer installed with `Install.bat` updates HomeCinema by itself while it is on and nobody is using it. The TV then offers its own update. Nothing has to be done at the server.

## Seeing what was requested

Open `http://<server address>:8090/requests` from any device while the server is on.

To get a notice for each request, go to **Settings → Request notifications → Turn on**, install the **ntfy** app and subscribe to the topic shown there. The title name is sent through [ntfy.sh](https://ntfy.sh), a free external service; anyone who has the topic can read the notices. The TV app sends the notice even while the server is off, if it has connected to the server since the notices were turned on.

## File naming

HomeCinema reads filenames to identify your media:

| Format | Example |
|--------|---------|
| Movie | `The Matrix (1999).mkv` |
| Movie (no year) | `Inception.mp4` |
| Episode | `Breaking Bad S01E01.mkv` |
| Episode (alt) | `Friends 1x01.avi` |

A file that cannot be identified can still be played, from **Library → Unidentified**.

To free space, press **Delete** under a title in **Library** (also from the TV). It removes the video files from the server's disk for good, all episodes in the case of a series. Files added from Downloads keep their original there, so delete that too to get the space back.

Supported containers: `.mkv`, `.mp4`, `.avi`, `.mov`, `.m4v`, `.ts`

Embedded subtitles and audio tracks are detected automatically.

## Watching

- Click any poster to open the title page.
- Press **Play** to start streaming.
- The player automatically **resumes from where you left off** — just press Play again.
- The quality button offers **Auto, 1080p, 720p and 480p**. Pick a lower one if the video stutters on your Wi-Fi.
- The subtitles menu can also **search subtitles online** (needs an OpenSubtitles API key in Settings).

## Profiles

The person icon in the top bar lets each viewer keep their own progress and requests. Profiles have no password.

### Player controls

| Action | Keyboard | On-screen |
|--------|----------|-----------|
| Play / Pause | `Space` | ▶/⏸ button |
| Seek 10 s | `←` / `→` while the controls are hidden, or on the progress bar | Drag progress bar |
| Move between buttons | arrows while the controls are shown | — |
| Fullscreen | `F` | ⛶ button |
| Show the controls | `Enter` (OK), `↑` or `↓` | Move the mouse |
| Back | `Escape` | ← button |

## Where to watch

Every title shows which streaming services offer it in your country (Uruguay unless you change it in Settings), and whether it is on your server. The data comes from JustWatch through TMDb, so it needs the TMDb API key. The link opens TMDb's page with the links to each service.

## Requesting titles

If a movie or show isn't in your library, search for it in the catalog and click **Request**. Requests are listed in the Requests section and in the Admin panel. **Remove** under a poster in Requests takes it off the list.

## Settings

- **Interface language** — switch between English and Español.
- **Servers** — addresses of the HomeCinema servers used from this device. Add one once, then switch with **Use**.
- **TMDb API Key** — enables movie/show artwork and the global catalog. Get a free key at [themoviedb.org/settings/api](https://www.themoviedb.org/settings/api).
- **Online subtitles** — a free API key from [opensubtitles.com](https://www.opensubtitles.com); an account is optional and allows more downloads.
- **Server info** — shows the LAN URL(s) to share with family members.

## Admin panel

Accessible from the nav bar (the arrow icon at the top on a phone). There are no accounts, so anyone on your network can open it, including to add and delete videos.

- **Add movies and series** — upload videos from the device you are using, or take them from the computer's Downloads folder (change it with `importPath`). Taking them from Downloads uses no extra space when both are on the same drive, and leaves the original in place.
- **Files** — every video: play it, **identify** it by hand (search the title; for series, set season and episode) or delete it from the computer.
- **Scan library** — rescans your media folders immediately.
- **Identify files** — matches unidentified files to TMDb metadata (requires TMDb API key).
- **Clear HLS cache** — deletes the converted videos; they are converted again on next play.
- **Jobs** — shows background tasks.
- **Errors** — files that couldn't be processed, with details.

## Stopping the server

Close the `HomeCinema.bat` window (or press `Ctrl+C` in it).

## Troubleshooting

| Problem | Solution |
|---------|----------|
| Browser doesn't open automatically | Go to `http://localhost:8090` manually |
| Files not showing up | Check file naming format; click **Scan Library** in Admin |
| Video won't play | Check Admin → Errors for details |
| "The file looks incomplete or damaged" | The video stops before its end, usually because it was not fully copied or downloaded. Copy it again |
| Video stutters or keeps buffering | Choose 720p or 480p with the quality button |
| "The server is converting other videos" | Wait a moment, or raise `maxTranscodes` in `config\application.yaml` if the computer is fast enough |
| Port already in use | Edit `config\application.yaml` and change `server.port` |

All data (database, HLS cache, poster cache) is stored inside the HomeCinema folder. To uninstall, just delete the folder.
