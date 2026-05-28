package com.homecinema.media.ffmpeg;

import lombok.Data;
import java.util.List;

@Data
public class FfprobeResult {
    private int durationSec;
    private long size;
    private String formatName;
    private String videoCodec;
    private int width;
    private int height;
    private List<StreamInfo> streams;
}
