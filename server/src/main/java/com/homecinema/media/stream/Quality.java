package com.homecinema.media.stream;

/** Stream quality chosen in the player. AUTO copies the video when the browser can play it as it is. */
public enum Quality {
    AUTO("auto", 1080, 8000),
    FHD("1080p", 1080, 6000),
    HD("720p", 720, 3000),
    SD("480p", 480, 1500);

    public final String id;
    public final int maxHeight;
    public final int maxKbps;

    Quality(String id, int maxHeight, int maxKbps) {
        this.id = id;
        this.maxHeight = maxHeight;
        this.maxKbps = maxKbps;
    }

    public static Quality of(String id) {
        for (Quality quality : values()) {
            if (quality.id.equalsIgnoreCase(id)) return quality;
        }
        return AUTO;
    }
}
