# Streaming

![First play](images/playback.svg)

Video is converted to HLS while it is being watched; nothing has to finish converting before playback starts.

## Modes

`POST /api/v1/playback/media/{id}/stream?quality=auto|1080p|720p|480p` opens a stream and returns its address.

| Mode | When | How |
|---|---|---|
| `copy` | Quality `auto` and the video is 8-bit H.264 | FFmpeg repackages the video once, from the start. The playlist grows as it goes. |
| `transcode` | Any other codec or pixel format, or a chosen quality | The playlist lists every segment up front. FFmpeg starts at whatever segment the player asks for, so seeking and resuming do not wait for what comes before. |

Transcodes use `libx264 -preset veryfast -crf 23`, `yuv420p`, capped at 8, 6, 3 or 1.5 Mbit/s for `auto`, `1080p`, `720p` and `480p`. Every audio track becomes its own AAC rendition, so the player can switch between them.

## Cache

- Folders are named `{mediaFileId}-{size}x{modified}-{quality}`. A file that changed gets a new folder and the old one is deleted, so a half-copied file never leaves a permanently short video behind.
- `streaming.maxCacheGb` (20) limits the size; the least recently watched videos go first.
- `streaming.maxTranscodes` (2) limits simultaneous re-encodes. Copies are not counted.
- A conversion nobody has asked for in two minutes is stopped.

## Damaged files

When FFmpeg fails, or its output is clearly shorter than the video's declared duration, the player shows where it stops and the FFmpeg output is saved under Admin → Errors.

## Other details

- Segment length: `homecinema.streaming.segmentDuration` (4 s).
- Playlists are sent with `no-store`.
- Subtitles are converted to WebVTT on first request.
