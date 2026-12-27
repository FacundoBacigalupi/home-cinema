package com.homecinema.tv;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Installs the APK the server offers when it is newer than this one. Android only accepts it
 * when it is signed with the same key, and asks the person first.
 */
class Updater {

    private final Context context;

    Updater(Context context) {
        this.context = context;
    }

    /** False too when the server does not say, or does not answer. Runs off the main thread. */
    boolean isNewerAt(String server) {
        HttpURLConnection connection = null;
        try {
            connection = open(server + "/tv.apk.version");
            if (connection.getResponseCode() != 200) return false;
            try (BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream(), "UTF-8"))) {
                String line = in.readLine();
                @SuppressWarnings("deprecation")
                int own = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionCode;
                return line != null && Integer.parseInt(line.trim()) > own;
            }
        } catch (IOException | NumberFormatException | PackageManager.NameNotFoundException e) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** Downloads straight into an install session. Runs off the main thread. */
    void install(String server) throws IOException {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(context.getPackageName());
        int id = installer.createSession(params);
        boolean committed = false;
        HttpURLConnection connection = null;
        try (PackageInstaller.Session session = installer.openSession(id)) {
            connection = open(server + "/tv.apk");
            if (connection.getResponseCode() != 200) throw new IOException("No APK");
            try (InputStream in = connection.getInputStream();
                 OutputStream out = session.openWrite("homecinema", 0, -1)) {
                byte[] buffer = new byte[65536];
                for (int read; (read = in.read(buffer)) >= 0; ) out.write(buffer, 0, read);
                session.fsync(out);
            }
            // The installer writes its answer into this intent, so it must be mutable.
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent answer = PendingIntent.getBroadcast(context, id,
                    new Intent(context, InstallReceiver.class), flags);
            session.commit(answer.getIntentSender());
            committed = true;
        } finally {
            if (connection != null) connection.disconnect();
            if (!committed) installer.abandonSession(id);
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(30000);
        return connection;
    }
}
