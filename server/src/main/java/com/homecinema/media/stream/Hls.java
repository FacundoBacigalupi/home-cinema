package com.homecinema.media.stream;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds FFmpeg commands and playlists. No state and no I/O, so it can be tested on its own. */
final class Hls {

    private Hls() {}

    static int segmentCount(double durationSec, int segmentSec) {
        return Math.max(1, (int) Math.ceil((durationSec - 0.2) / segmentSec));
    }

    static List<String> renditions(SourceFile source) {
        List<String> names = new ArrayList<>(List.of("v"));
        for (int i = 0; i < source.audio().size(); i++) names.add("a" + i);
        return names;
    }

    static List<String> command(String ffmpeg, SourceFile source, Quality quality, boolean copy,
                                int startSegment, int segmentSec, String outputDir) {
        List<String> cmd = new ArrayList<>(List.of(ffmpeg, "-hide_banner", "-nostdin", "-v", "warning", "-y",
                "-fflags", "+genpts+discardcorrupt", "-err_detect", "ignore_err"));
        String offset = String.valueOf(startSegment * segmentSec);
        if (startSegment > 0) cmd.addAll(List.of("-ss", offset));
        cmd.addAll(List.of("-i", source.path(), "-map", "0:v:0"));
        for (int i = 0; i < source.audio().size(); i++) cmd.addAll(List.of("-map", "0:a:" + i));
        cmd.addAll(List.of("-sn", "-dn", "-map_chapters", "-1"));

        if (copy) {
            cmd.addAll(List.of("-c:v", "copy"));
        } else {
            cmd.addAll(List.of("-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                    "-maxrate", quality.maxKbps + "k", "-bufsize", quality.maxKbps * 2 + "k",
                    "-pix_fmt", "yuv420p",
                    "-vf", "scale=-2:'trunc(min(" + quality.maxHeight + ",ih)/2)*2'",
                    "-force_key_frames", "expr:gte(t,n_forced*" + segmentSec + ")", "-sc_threshold", "0"));
        }
        cmd.addAll(List.of("-c:a", "aac", "-b:a", "160k", "-ac", "2"));
        if (startSegment > 0) cmd.addAll(List.of("-output_ts_offset", offset));

        StringBuilder streams = new StringBuilder();
        if (source.audio().isEmpty()) {
            streams.append("v:0,name:v");
        } else {
            streams.append("v:0,agroup:aud,name:v");
            for (int i = 0; i < source.audio().size(); i++) {
                streams.append(" a:").append(i).append(",agroup:aud,name:a").append(i);
            }
        }
        cmd.addAll(List.of("-f", "hls", "-hls_time", String.valueOf(segmentSec), "-hls_list_size", "0",
                "-hls_playlist_type", "event", "-start_number", String.valueOf(startSegment),
                "-hls_flags", "independent_segments+temp_file",
                "-var_stream_map", streams.toString(),
                "-hls_segment_filename", outputDir + "/%v/seg_%06d.ts",
                outputDir + "/%v/ff.m3u8"));
        return cmd;
    }

    static String masterPlaylist(SourceFile source, Quality quality) {
        StringBuilder out = new StringBuilder("#EXTM3U\n#EXT-X-VERSION:6\n");
        for (int i = 0; i < source.audio().size(); i++) {
            SourceFile.Audio audio = source.audio().get(i);
            String name = !audio.title().isBlank() ? audio.title()
                    : !audio.language().equals("und") ? audio.language() : "Audio " + (i + 1);
            out.append("#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"aud\",NAME=\"")
               .append(name.replace('"', '\'')).append(' ').append('(').append(i + 1).append(")\",LANGUAGE=\"")
               .append(audio.language()).append("\",AUTOSELECT=YES,DEFAULT=").append(i == 0 ? "YES" : "NO")
               .append(",URI=\"a").append(i).append("/index.m3u8\"\n");
        }
        out.append("#EXT-X-STREAM-INF:BANDWIDTH=").append(quality.maxKbps * 1000);
        if (!source.audio().isEmpty()) out.append(",AUDIO=\"aud\"");
        return out.append("\nv/index.m3u8\n").toString();
    }

    /** The whole film listed up front, so the player can jump anywhere before it is converted. */
    static String vodPlaylist(double durationSec, int segmentSec) {
        int count = segmentCount(durationSec, segmentSec);
        StringBuilder out = new StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-PLAYLIST-TYPE:VOD\n")
                .append("#EXT-X-TARGETDURATION:").append(segmentSec + 1).append("\n#EXT-X-MEDIA-SEQUENCE:0\n");
        for (int i = 0; i < count; i++) {
            double length = i < count - 1 ? segmentSec : Math.max(0.2, durationSec - (double) i * segmentSec);
            out.append(String.format(Locale.ROOT, "#EXTINF:%.3f,\nseg_%06d.ts\n", length, i));
        }
        return out.append("#EXT-X-ENDLIST\n").toString();
    }

    /** Seconds of video listed in a playlist written by FFmpeg. */
    static double playlistSeconds(String playlist) {
        double total = 0;
        for (String line : playlist.split("\n")) {
            if (line.startsWith("#EXTINF:")) {
                total += Double.parseDouble(line.substring(8, line.indexOf(',')));
            }
        }
        return total;
    }

    /** True when the output covers the whole source, allowing for rounding at the end. */
    static boolean reachesEnd(double producedSec, double durationSec) {
        return producedSec >= durationSec - Math.max(10, durationSec * 0.02);
    }

    static String clock(double seconds) {
        long s = (long) seconds;
        return String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }
}
