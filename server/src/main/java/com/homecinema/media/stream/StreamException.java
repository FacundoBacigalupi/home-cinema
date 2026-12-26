package com.homecinema.media.stream;

/** A problem the player can explain to the user. The code is translated by the web app. */
public class StreamException extends RuntimeException {

    public final String code;
    public final int status;

    public StreamException(String code, int status, String message) {
        super(message);
        this.code = code;
        this.status = status;
    }
}
