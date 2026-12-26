package com.homecinema.media.ffmpeg;

import lombok.Data;

@Data
public class StreamInfo {
    private String pixelFormat;
    private int index;
    private String codecType;
    private String codecName;
    private String language;
    private String title;
    private boolean isDefault;
    private boolean isForced;
    private int width;
    private int height;
    private int channels;
    private long bitRate;
}
