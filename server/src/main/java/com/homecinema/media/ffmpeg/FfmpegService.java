package com.homecinema.media.ffmpeg;

import com.homecinema.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class FfmpegService {

    private final AppProperties props;

    public FfmpegService(AppProperties props) {
        this.props = props;
    }

    public void generateHls(String inputPath, String cacheSlug, String profile) throws Exception {
        String ffmpegPath = props.getFfmpeg().getFfmpegPath();
        String ffmpeg = resolvePath(ffmpegPath);
        Path outputDir = Path.of(props.getStreaming().getCachePath(), cacheSlug);
        Files.createDirectories(outputDir);

        Path qualityDir = outputDir.resolve("1080p");
        Files.createDirectories(qualityDir);

        List<String> cmd = buildHlsCommand(ffmpeg, inputPath, qualityDir.toString(), profile);
        log.info("Starting HLS generation for {}: {}", cacheSlug, String.join(" ", cmd));

        try {
            Process process = new ProcessBuilder(cmd)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();

            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new RuntimeException("FFmpeg failed with exit code " + exitCode);
            }

            if (!qualityDir.resolve("index.m3u8").toFile().exists()) {
                throw new RuntimeException("FFmpeg did not produce output");
            }

            writeMasterPlaylist(outputDir.resolve("master.m3u8"));
            log.info("HLS fully encoded for {}", cacheSlug);
        } catch (java.io.IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("CreateProcess error=2")) {
                String errorMsg = "ffmpeg executable not found at '" + ffmpeg + "'. Install FFmpeg and add to PATH.";
                log.error(errorMsg);
                throw new RuntimeException(errorMsg, e);
            }
            throw e;
        }
    }

    private List<String> buildHlsCommand(String ffmpeg, String input, String outputDir, String profile) {
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpeg);
        cmd.addAll(List.of("-i", input));

        if ("copy".equals(profile)) {
            cmd.addAll(List.of("-c:v", "copy", "-c:a", "aac", "-b:a", "192k"));
        } else {
            cmd.addAll(List.of(
                    "-c:v", "libx264", "-preset", "fast", "-crf", "23",
                    "-vf", "scale='min(1920,iw)':-2",
                    "-c:a", "aac", "-b:a", "192k",
                    "-map_metadata", "-1"
            ));
        }

        cmd.addAll(List.of(
                "-f", "hls",
                "-hls_time", String.valueOf(props.getStreaming().getSegmentDuration()),
                "-hls_list_size", "0",
                "-hls_segment_filename", outputDir + "/seg_%06d.ts",
                "-hls_flags", "independent_segments",
                outputDir + "/index.m3u8"
        ));
        return cmd;
    }

    private void writeMasterPlaylist(Path masterM3u8) throws Exception {
        String content = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-STREAM-INF:BANDWIDTH=4000000,RESOLUTION=1920x1080\n1080p/index.m3u8\n";
        Files.writeString(masterM3u8, content);
    }

    public void extractSubtitles(String inputPath, int streamIndex, Path outputVtt) throws Exception {
        String ffmpegPath = props.getFfmpeg().getFfmpegPath();
        String ffmpeg = resolvePath(ffmpegPath);
        List<String> cmd = List.of(
                ffmpeg, "-i", inputPath,
                "-map", "0:" + streamIndex,
                "-c:s", "webvtt",
                outputVtt.toString(),
                "-y"
        );
        try {
            Process process = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            process.getInputStream().readAllBytes();
            process.waitFor();
        } catch (java.io.IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("CreateProcess error=2")) {
                throw new RuntimeException("ffmpeg not found at '" + ffmpeg + "'", e);
            }
            throw e;
        }
    }

    private String resolvePath(String path) {
        String osName = System.getProperty("os.name").toLowerCase();
        boolean isWindows = osName.contains("win");
        File f = new File(path);
        if (f.exists()) return f.getAbsolutePath();
        if (isWindows && !path.endsWith(".exe")) {
            File winF = new File(path + ".exe");
            if (winF.exists()) return winF.getAbsolutePath();
        }
        String appDir = System.getProperty("user.dir");
        File appRelative = new File(appDir, path);
        if (appRelative.exists()) return appRelative.getAbsolutePath();
        if (isWindows && !path.endsWith(".exe")) {
            File appRelativeExe = new File(appDir, path + ".exe");
            if (appRelativeExe.exists()) return appRelativeExe.getAbsolutePath();
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            String[] pathDirs = pathEnv.split(File.pathSeparator);
            String execName = isWindows && !path.endsWith(".exe") ? path + ".exe" : path;
            String baseName = new File(execName).getName();
            for (String dir : pathDirs) {
                File pathFile = new File(dir, baseName);
                if (pathFile.exists()) return pathFile.getAbsolutePath();
            }
        }
        String[] portableDirs = { "tools/ffmpeg", "./tools/ffmpeg", "../tools/ffmpeg", "bin", "./bin" };
        String baseName = new File(path).getName();
        for (String dir : portableDirs) {
            File toolFile = new File(dir, baseName);
            if (toolFile.exists()) return toolFile.getAbsolutePath();
            if (isWindows && !baseName.endsWith(".exe")) {
                File toolFileExe = new File(dir, baseName + ".exe");
                if (toolFileExe.exists()) return toolFileExe.getAbsolutePath();
            }
        }
        log.warn("ffmpeg executable not found at {}, falling back to system PATH", path);
        return path;
    }
}
