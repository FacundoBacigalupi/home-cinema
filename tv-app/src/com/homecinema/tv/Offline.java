package com.homecinema.tv;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * What the app keeps so the catalog works with the computer off: the TMDb settings and the library,
 * copied from the server while it answers, and the requests waiting to be sent to it.
 */
class Offline {

    private static final String TMDB_KEY = "tmdbKey";
    private static final String REGION = "region";
    private static final String LANGUAGE = "language";
    private static final String LIBRARY = "library";
    private static final String PENDING = "pendingRequests";
    private static final String REQUESTED = "requested";
    private static final String NOTIFY_TOPIC = "ntfyTopic";
    /** The language chosen in the web app, so both look the same. */
    private static final String WEB_LANGUAGE = "webLanguage";

    private final SharedPreferences preferences;

    Offline(SharedPreferences preferences) {
        this.preferences = preferences;
    }

    boolean available() {
        return !preferences.getString(TMDB_KEY, "").isEmpty();
    }

    String config(String language) {
        try {
            return new JSONObject()
                    .put("key", preferences.getString(TMDB_KEY, ""))
                    .put("region", preferences.getString(REGION, "UY"))
                    .put("language", preferences.getString(WEB_LANGUAGE, preferences.getString(LANGUAGE, language)))
                    .put("library", new JSONArray(preferences.getString(LIBRARY, "[]")))
                    .put("requested", new JSONArray(preferences.getString(REQUESTED, "[]")))
                    .toString();
        } catch (JSONException e) {
            return "{\"key\":\"\",\"region\":\"UY\",\"language\":\"es-ES\",\"library\":[],\"requested\":[]}";
        }
    }

    void webLanguage(String language) {
        preferences.edit().putString(WEB_LANGUAGE, language).apply();
    }

    synchronized String pending() {
        return preferences.getString(PENDING, "[]");
    }

    void add(String entry) {
        store(entry);
        new Thread(() -> announce(entry)).start();
    }

    /** With the server off, the app sends the notice itself and says so when it passes the request on. */
    private void announce(String entry) {
        String topic = preferences.getString(NOTIFY_TOPIC, "");
        if (!topic.matches("[A-Za-z0-9_-]{8,64}")) return;
        try {
            JSONObject added = new JSONObject(entry);
            String kind = "SERIES".equals(added.getString("type")) ? "Serie solicitada: " : "Película solicitada: ";
            String notice = new JSONObject().put("topic", topic).put("title", "HomeCinema")
                    .put("message", kind + added.optString("title")).toString();
            if (post("https://ntfy.sh/", notice) != 200) return;
            synchronized (this) {
                JSONArray list = new JSONArray(pending());
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.getJSONObject(i);
                    if (item.getString("externalId").equals(added.getString("externalId"))
                            && item.getString("type").equals(added.getString("type"))) {
                        item.put("notified", true);
                    }
                }
                preferences.edit().putString(PENDING, list.toString()).apply();
            }
        } catch (IOException | JSONException ignored) {
            // No internet: the server sends it when the request reaches it.
        }
    }

    private synchronized void store(String entry) {
        try {
            JSONObject added = new JSONObject(entry);
            JSONArray list = without(added.getString("externalId"), added.getString("type"));
            list.put(added);
            preferences.edit().putString(PENDING, list.toString()).apply();
        } catch (JSONException ignored) {
            // Only the offline page writes here.
        }
    }

    synchronized void remove(String externalId, String type) {
        try {
            preferences.edit().putString(PENDING, without(externalId, type).toString()).apply();
        } catch (JSONException ignored) {
            // A damaged list is replaced by the next add.
        }
    }

    private JSONArray without(String externalId, String type) throws JSONException {
        JSONArray list = new JSONArray(pending());
        JSONArray kept = new JSONArray();
        for (int i = 0; i < list.length(); i++) {
            JSONObject item = list.getJSONObject(i);
            if (!item.getString("externalId").equals(externalId) || !item.getString("type").equals(type)) {
                kept.put(item);
            }
        }
        return kept;
    }

    private synchronized void keepRequested(JSONObject item) throws JSONException {
        JSONArray list = new JSONArray(preferences.getString(REQUESTED, "[]"));
        list.put(item);
        preferences.edit().putString(REQUESTED, list.toString()).apply();
    }

    /** Sends what is waiting and refreshes the copies. Runs off the main thread. */
    void sync(String server) {
        try {
            JSONArray list = new JSONArray(pending());
            for (int i = 0; i < list.length(); i++) {
                JSONObject item = list.getJSONObject(i);
                int status = post(server + "/api/v1/requests", new JSONObject()
                        .put("externalId", item.getString("externalId"))
                        .put("type", item.getString("type"))
                        .put("title", item.optString("title"))
                        .put("notified", item.optBoolean("notified"))
                        .toString());
                // 409: it had been requested already.
                if (status == 200 || status == 409) {
                    // Kept as requested even if the server goes off before its list is read.
                    keepRequested(item);
                    remove(item.getString("externalId"), item.getString("type"));
                }
            }

            JSONObject settings = new JSONObject(get(server + "/api/v1/settings"));
            SharedPreferences.Editor editor = preferences.edit();
            String key = settings.optString("metadata.tmdbApiKey");
            if (!key.isEmpty()) editor.putString(TMDB_KEY, key);
            // Empty when the notices were turned off.
            editor.putString(NOTIFY_TOPIC, settings.optString("notifications.ntfyTopic"));
            editor.putString(REGION, settings.optString("metadata.region", "UY"));
            String language = settings.optString("ui.defaultLanguage");
            if (!language.isEmpty()) editor.putString(LANGUAGE, language.startsWith("es") ? "es-ES" : "en-US");

            editor.putString(LIBRARY, new JSONArray(get(server + "/api/v1/library/titles?size=500")).toString());
            editor.putString(REQUESTED, new JSONArray(get(server + "/api/v1/catalog/requested")).toString());
            editor.apply();
        } catch (IOException | JSONException ignored) {
            // The server went away: it is tried again the next time it answers.
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(5000);
        // Creating a request fetches the title from TMDb first.
        connection.setReadTimeout(20000);
        return connection;
    }

    private static String get(String url) throws IOException {
        HttpURLConnection connection = open(url);
        try (InputStream in = connection.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int read; (read = in.read(buffer)) >= 0; ) out.write(buffer, 0, read);
            return out.toString("UTF-8");
        } finally {
            connection.disconnect();
        }
    }

    private static int post(String url, String body) throws IOException {
        HttpURLConnection connection = open(url);
        try {
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes("UTF-8"));
            }
            return connection.getResponseCode();
        } finally {
            connection.disconnect();
        }
    }
}
