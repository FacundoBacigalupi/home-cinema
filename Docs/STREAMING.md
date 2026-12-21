# Streaming

![First play](images/playback.svg)

- HLS is generated on demand, one rendition in `1080p/` with a `master.m3u8` that declares 4 Mbit/s.
- H.264 sources keep their video stream (`-c:v copy`); everything else is re-encoded with `libx264 -preset fast -crf 23`, scaled to at most 1920 wide. Audio is AAC 192k.
- Segment length: `homecinema.streaming.segmentDuration` (4 s).
- Playlists are sent with `no-store`; `.ts` segments are cached for a week.
- Subtitles are converted to WebVTT on first request.
- Stale cache folders for the same media id are deleted before encoding.
