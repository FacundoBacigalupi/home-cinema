package com.homecinema.subtitles;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;

/**
 * The OpenSubtitles file hash: the file size plus the sum of the first and last 64 KB read as
 * little-endian 64-bit numbers. It finds subtitles timed for exactly this release.
 */
final class MovieHash {

    private static final int CHUNK = 64 * 1024;

    private MovieHash() {}

    /** Returns null for files too small to have a hash. */
    static String of(Path file) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            long size = raf.length();
            if (size < CHUNK) return null;
            long hash = size + sum(raf, 0) + sum(raf, size - CHUNK);
            return String.format("%016x", hash);
        }
    }

    private static long sum(RandomAccessFile raf, long offset) throws IOException {
        byte[] bytes = new byte[CHUNK];
        raf.seek(offset);
        raf.readFully(bytes);
        ByteBuffer buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        long sum = 0;
        while (buffer.hasRemaining()) sum += buffer.getLong();
        return sum;
    }
}
