package com.homecinema.media.ffmpeg;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homecinema.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class FfprobeService {

    private final AppProperties props;
    private final ObjectMapper mapper;

    public FfprobeService(AppProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    public FfprobeResult probe(String filePath) throws Exception {
        String ffprobePath = props.getFfmpeg().getFfprobePath();
        String ffprobe = resolvePath(ffprobePath);
        
        List<String> cmd = List.of(
                ffprobe, "-v", "error",
                "-print_format", "json",
                "-show_format", "-show_streams",
                filePath
        );
        
        try {
            Process process = new ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .start();
            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new RuntimeException("ffprobe failed with exit code " + exitCode + ": " + output.substring(0, Math.min(500, output.length())));
            }
            return parseProbeResult(output);
        } catch (java.io.IOException e) {
            if (e.getMessage() != null && e.getMessage().contains("CreateProcess error=2")) {
                String errorMsg = String.format(
                    "ffprobe executable not found at '%s'. Please install FFmpeg and ensure ffprobe is available via:\n" +
                    "1. System PATH (recommended): Install FFmpeg and add to PATH\n" +
                    "2. Custom path: Set HOMECINEMA_FFPROBE environment variable\n" +
                    "3. Local directory: Place ffprobe in ./bin/ or tools/ffmpeg/ directory",
                    ffprobe
                );
                log.error(errorMsg);
                throw new RuntimeException(errorMsg, e);
            }
            throw e;
        }
    }

    private FfprobeResult parseProbeResult(String json) throws Exception {
        JsonNode root = mapper.readTree(json);
        FfprobeResult result = new FfprobeResult();

        JsonNode format = root.path("format");
        result.setDurationSec((int) format.path("duration").asDouble(0));
        result.setSize(format.path("size").asLong(0));
        result.setFormatName(format.path("format_name").asText(""));

        JsonNode streams = root.path("streams");
        List<StreamInfo> streamInfos = new ArrayList<>();
        for (JsonNode stream : streams) {
            StreamInfo si = new StreamInfo();
            si.setIndex(stream.path("index").asInt(0));
            si.setCodecType(stream.path("codec_type").asText(""));
            si.setCodecName(stream.path("codec_name").asText(""));

            JsonNode tags = stream.path("tags");
            si.setLanguage(normalizeLanguage(tags.path("language").asText("")));
            si.setTitle(tags.path("title").asText(""));
            si.setDefault(stream.path("disposition").path("default").asInt(0) == 1);
            si.setForced(stream.path("disposition").path("forced").asInt(0) == 1);

            if ("video".equals(si.getCodecType())) {
                si.setWidth(stream.path("width").asInt(0));
                si.setHeight(stream.path("height").asInt(0));
                result.setVideoCodec(si.getCodecName());
                result.setWidth(si.getWidth());
                result.setHeight(si.getHeight());
            }
            if ("audio".equals(si.getCodecType())) {
                si.setChannels(stream.path("channels").asInt(0));
                si.setBitRate(stream.path("bit_rate").asLong(0));
            }
            streamInfos.add(si);
        }
        result.setStreams(streamInfos);
        return result;
    }

    private String normalizeLanguage(String lang) {
        if (lang == null || lang.isBlank()) return "und";
        return switch (lang.toLowerCase()) {
            case "eng" -> "en";
            case "spa", "esp" -> "es";
            case "jpn" -> "ja";
            case "por" -> "pt";
            case "fra", "fre" -> "fr";
            case "deu", "ger" -> "de";
            case "ita" -> "it";
            case "zho", "chi" -> "zh";
            case "kor" -> "ko";
            case "ara" -> "ar";
            case "rus" -> "ru";
            default -> lang.toLowerCase();
        };
    }

    private String resolvePath(String path) {
        String osName = System.getProperty("os.name").toLowerCase();
        boolean isWindows = osName.contains("win");
        
        // 1. Try exact path as configured
        File f = new File(path);
        if (f.exists()) return f.getAbsolutePath();
        
        // 2. If relative path, try with .exe extension on Windows
        if (isWindows && !path.endsWith(".exe")) {
            File winF = new File(path + ".exe");
            if (winF.exists()) return winF.getAbsolutePath();
        }
        
        // 3. Try relative to application directory (user.dir)
        String appDir = System.getProperty("user.dir");
        File appRelative = new File(appDir, path);
        if (appRelative.exists()) return appRelative.getAbsolutePath();
        
        // 4. Try with .exe in application directory
        if (isWindows && !path.endsWith(".exe")) {
            File appRelativeExe = new File(appDir, path + ".exe");
            if (appRelativeExe.exists()) return appRelativeExe.getAbsolutePath();
        }
        
        // 5. Try to find in system PATH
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
        
        // 6. Try portable tools directories
        String[] portableDirs = {
            "tools/ffmpeg",
            "./tools/ffmpeg",
            "../tools/ffmpeg",
            "bin",
            "./bin"
        };
        
        String baseName = new File(path).getName();
        for (String dir : portableDirs) {
            File toolFile = new File(dir, baseName);
            if (toolFile.exists()) return toolFile.getAbsolutePath();
            
            if (isWindows && !baseName.endsWith(".exe")) {
                File toolFileExe = new File(dir, baseName + ".exe");
                if (toolFileExe.exists()) return toolFileExe.getAbsolutePath();
            }
        }
        
        // 7. If all else fails, log warning and return the original path
        log.warn("ffprobe executable not found at {}, falling back to system PATH", path);
        return path;
    }
}
