package com.homecinema.media.ffmpeg;

import com.homecinema.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.List;

@Slf4j
@Service
public class FfmpegService {

    private final AppProperties props;

    public FfmpegService(AppProperties props) {
        this.props = props;
    }

    public void extractSubtitles(String inputPath, int streamIndex, Path outputVtt) throws Exception {
        String ffmpegPath = props.getFfmpeg().getFfmpegPath();
        String ffmpeg = Executables.resolve(ffmpegPath);
        List<String> cmd = List.of(
                ffmpeg, "-i", inputPath,
                "-map", "0:" + streamIndex,
                "-c:s", "webvtt",
                outputVtt.toString(),
                "-y"
        );
        try {
            Process process = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            byte[] output = process.getInputStream().readAllBytes();
            if (process.waitFor() != 0) {
                String text = new String(output);
                throw new RuntimeException("Could not extract the subtitles: "
                        + text.substring(Math.max(0, text.length() - 500)));
            }
        } catch (java.io.IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("CreateProcess error=2")) {
                throw new RuntimeException("ffmpeg not found at '" + ffmpeg + "'", e);
            }
            throw e;
        }
    }
}
