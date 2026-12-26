package com.homecinema.media.stream;

import java.util.List;

/** What the stream builder needs to know about a video file, read when the stream is opened. */
public record SourceFile(String path, long size, long modified, double durationSec,
                         String videoCodec, String pixelFormat, List<Audio> audio) {

    public record Audio(String language, String title) {}

    /** Changes when the file changes, so a cache made from an older or half copied file is not reused. */
    public String fingerprint() {
        return Long.toHexString(size) + "x" + Long.toHexString(modified / 1000);
    }

    public boolean browserCanPlayVideo() {
        return "h264".equalsIgnoreCase(videoCodec)
                && (pixelFormat == null || pixelFormat.equals("yuv420p") || pixelFormat.equals("yuvj420p"));
    }
}
