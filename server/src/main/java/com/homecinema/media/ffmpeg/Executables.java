package com.homecinema.media.ffmpeg;

import java.io.File;

/** Finds ffmpeg and ffprobe: the configured path, with or without .exe, or else the system PATH. */
public final class Executables {

    private Executables() {}

    public static String resolve(String configured) {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        String withExtension = windows && !configured.endsWith(".exe") ? configured + ".exe" : configured;
        for (String candidate : new String[] {configured, withExtension}) {
            File file = new File(candidate);
            if (file.isFile()) return file.getAbsolutePath();
        }
        String name = new File(withExtension).getName();
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(File.pathSeparator)) {
                File file = new File(dir, name);
                if (file.isFile()) return file.getAbsolutePath();
            }
        }
        return configured;
    }
}
