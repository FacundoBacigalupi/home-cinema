package com.homecinema.admin;

/** A request that cannot be done; the code is translated by the web app. */
public class MediaManagementException extends RuntimeException {
    public MediaManagementException(String code) {
        super(code);
    }
}
