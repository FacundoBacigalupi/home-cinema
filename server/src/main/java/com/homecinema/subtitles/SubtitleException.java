package com.homecinema.subtitles;

import lombok.Getter;

@Getter
public class SubtitleException extends RuntimeException {

    private final String code;
    private final int status;

    public SubtitleException(String code, int status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }
}
