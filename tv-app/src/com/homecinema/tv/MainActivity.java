package com.homecinema.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.net.Uri;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/** The interface is the HomeCinema web app; this only remembers where the server is and shows it. */
public class MainActivity extends Activity {

    private static final String KEY = "serverAddress";
    /** Optional second address, such as a Tailscale one, used when the first does not answer. */
    private static final String OUTSIDE_KEY = "outsideAddress";
    private static final String HISTORY_KEY = "serverHistory";
    private static final String SUGGESTED = "192.168.1.3:8090";
    /** Where the web app packed in the APK appears to come from. ".invalid" never exists on a network. */
    private static final String PACKED_HOST = "homecinema.invalid";

    private SharedPreferences preferences;
    private FrameLayout root;
    private WebView web;
    private View fullscreen;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private boolean heldBack;
    private int attempt;
    private Offline offline;
    /** Set while the catalog that works without the computer is on screen. */
    private boolean showingCatalog;
    /** Asked about once per run: "later" must not come back with every screen. */
    private boolean updateOffered;
    private Updater updater;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        preferences = getSharedPreferences("homecinema", MODE_PRIVATE);
        offline = new Offline(preferences);
        updater = new Updater(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(10, 10, 15));
        setContentView(root);

        if (preferences.getString(KEY, null) == null) showSetup(null);
        else openReachable();
    }

    /** The home address is faster, so it goes first; the outside one is used only when home is silent. */
    private void openReachable() {
        final String home = preferences.getString(KEY, null);
        final String outside = preferences.getString(OUTSIDE_KEY, null);
        showingCatalog = false;
        root.removeAllViews();
        destroyWeb();
        root.addView(text("Conectando…", 20, Color.LTGRAY), fill());
        final int current = ++attempt;
        new Thread(() -> {
            final String address = answers(home) ? home : outside != null && answers(outside) ? outside : null;
            runOnUiThread(() -> {
                // The address screen may have been opened while waiting.
                if (current != attempt || isDestroyed()) return;
                if (address != null) open(address);
                else unreachable();
            });
        }).start();
    }

    /** The computer is off or away: the catalog if the app has what it needs, or the address screen. */
    private void unreachable() {
        if (offline.available()) showCatalog();
        else showSetup("No se pudo conectar. Revisá que la compu esté prendida y la dirección.");
    }

    private void showCatalog() {
        final int current = ++attempt;
        showingCatalog = true;
        root.removeAllViews();
        destroyWeb();
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(10, 10, 15));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        // Only the web app packed in the APK may run here, since it can call the bridge.
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                return PACKED_HOST.equals(uri.getHost()) ? packed(uri.getPath()) : null;
            }
        });
        web.addJavascriptInterface(new Bridge(), "HomeCinema");
        root.addView(web, fill());
        web.loadUrl("https://" + PACKED_HOST + "/");
        web.requestFocus();
        watchForServer(current);
    }

    /** A file of the packed web app, or a poster, which the server normally passes on from TMDb. */
    private WebResourceResponse packed(String path) {
        if (path.startsWith("/posters/tmdb/")) return poster(path.substring("/posters/tmdb/".length()));
        if (path.startsWith("/api/")) return missing();
        InputStream file = asset(path);
        // Any other address is a screen of the app, which the start page draws.
        if (file == null) {
            path = "/index.html";
            file = asset(path);
        }
        if (file == null) return missing();
        String type = path.endsWith(".js") ? "text/javascript"
                : path.endsWith(".css") ? "text/css"
                : path.endsWith(".png") ? "image/png"
                : path.endsWith(".svg") ? "image/svg+xml"
                : "text/html";
        return new WebResourceResponse(type, "UTF-8", file);
    }

    private InputStream asset(String path) {
        try {
            return getAssets().open("web" + path);
        } catch (IOException e) {
            return null;
        }
    }

    private static WebResourceResponse poster(String name) {
        if (!name.matches("w\\d+/[A-Za-z0-9_-]+\\.(jpg|png)")) return missing();
        try {
            HttpURLConnection connection = (HttpURLConnection) new URL("https://image.tmdb.org/t/p/" + name).openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(15000);
            return new WebResourceResponse(name.endsWith(".png") ? "image/png" : "image/jpeg", null,
                    connection.getInputStream());
        } catch (IOException e) {
            return missing();
        }
    }

    private static WebResourceResponse missing() {
        return new WebResourceResponse("text/plain", "UTF-8", 404, "Not found",
                new HashMap<String, String>(), null);
    }

    /** While the catalog is open, looks for the server and sends the requests when it answers. */
    private void watchForServer(final int current) {
        handler.postDelayed(() -> {
            if (current != attempt || isDestroyed()) return;
            final String home = preferences.getString(KEY, null);
            final String outside = preferences.getString(OUTSIDE_KEY, null);
            new Thread(() -> {
                final String address = answers(home) ? home : outside != null && answers(outside) ? outside : null;
                if (address != null) offline.sync(address);
                runOnUiThread(() -> {
                    if (current != attempt || isDestroyed() || web == null) return;
                    if (address != null) web.evaluateJavascript("serverIsBack()", null);
                    watchForServer(current);
                });
            }).start();
        }, 20000);
    }

    /** What the packed web app can ask of the app. */
    private class Bridge {
        @JavascriptInterface
        public String config() {
            return offline.config(Locale.getDefault().getLanguage().equals("en") ? "en-US" : "es-ES");
        }

        @JavascriptInterface
        public String pending() {
            return offline.pending();
        }

        @JavascriptInterface
        public void add(String entry) {
            offline.add(entry);
        }

        @JavascriptInterface
        public void remove(String externalId, String type) {
            offline.remove(externalId, type);
        }

        @JavascriptInterface
        public void retry() {
            runOnUiThread(() -> openReachable());
        }

        @JavascriptInterface
        public void settings() {
            runOnUiThread(() -> showSetup(null));
        }
    }

    private static boolean answers(String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address + "/api/v1/health").openConnection();
            connection.setConnectTimeout(2500);
            connection.setReadTimeout(2500);
            return connection.getResponseCode() == 200;
        } catch (IOException e) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    /** Addresses that have worked, newest first, offered as buttons so they are not typed again. */
    private List<String> history() {
        String stored = preferences.getString(HISTORY_KEY, "");
        List<String> list = new ArrayList<>();
        for (String address : stored.split("\n")) if (!address.isEmpty()) list.add(address);
        return list;
    }

    /**
     * Records a page that loaded. A new address means the server was changed in the web settings,
     * so it becomes the one to open next time.
     */
    private void remember(String url) {
        Uri uri = Uri.parse(url);
        if (uri.getScheme() == null || uri.getAuthority() == null) return;
        String address = uri.getScheme() + "://" + uri.getAuthority();
        List<String> list = history();
        list.remove(address);
        list.add(0, address);
        SharedPreferences.Editor editor = preferences.edit()
                .putString(HISTORY_KEY, TextUtils.join("\n", list.subList(0, Math.min(list.size(), 5))));
        if (!address.equals(preferences.getString(KEY, null))
                && !address.equals(preferences.getString(OUTSIDE_KEY, null))) {
            editor.putString(KEY, address).remove(OUTSIDE_KEY);
            // Back must not return to the previous server.
            web.clearHistory();
        }
        editor.apply();
        new Thread(() -> offline.sync(address)).start();
    }

    private void open(String address) {
        showingCatalog = false;
        root.removeAllViews();
        destroyWeb();
        web = new WebView(this);
        web.setBackgroundColor(Color.rgb(10, 10, 15));
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                if (view != web) return;
                remember(url);
                view.evaluateJavascript("localStorage.getItem('homecinema-lang')", value -> {
                    String language = value == null ? "" : value.replace("\"", "");
                    if (language.startsWith("es") || language.startsWith("en")) offline.webLanguage(language);
                });
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                // Only the page itself: a missing poster must not send the user back to the setup screen.
                if (request.isForMainFrame() && view == web) {
                    unreachable();
                }
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                fullscreen = view;
                fullscreenCallback = callback;
                root.addView(view, fill());
            }

            @Override
            public void onHideCustomView() {
                leaveFullscreen();
            }
        });
        root.addView(web, fill());
        web.loadUrl(address);
        web.requestFocus();
        keepCopy(address, attempt);
        lookForUpdate(address);
    }

    /** Requests made while browsing must be in the copy before the server is turned off. */
    private void keepCopy(final String address, final int current) {
        handler.postDelayed(() -> {
            if (current != attempt || isDestroyed()) return;
            new Thread(() -> offline.sync(address)).start();
            keepCopy(address, current);
        }, 30000);
    }

    private void lookForUpdate(final String address) {
        if (updateOffered) return;
        new Thread(() -> {
            if (!updater.isNewerAt(address)) return;
            runOnUiThread(() -> {
                if (updateOffered || isFinishing() || isDestroyed()) return;
                updateOffered = true;
                AlertDialog dialog = new AlertDialog.Builder(this)
                        .setTitle("Hay una actualización de HomeCinema")
                        .setMessage("Se instala en un momento. Android va a pedir que lo confirmes.")
                        .setPositiveButton("Instalar", (shown, which) -> install(address))
                        .setNegativeButton("Después", null)
                        .show();
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).requestFocus();
            });
        }).start();
    }

    private void install(final String address) {
        Toast.makeText(this, "Descargando la actualización…", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            try {
                updater.install(address);
            } catch (IOException | RuntimeException e) {
                runOnUiThread(() -> Toast.makeText(this, "No se pudo descargar la actualización.",
                        Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void showSetup(String problem) {
        attempt++;
        showingCatalog = false;
        root.removeAllViews();
        destroyWeb();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);

        box.addView(text("HomeCinema", 34, Color.WHITE));
        box.addView(text("Dirección en casa", 16, Color.LTGRAY));
        final EditText home = field(preferences.getString(KEY, "http://" + SUGGESTED));
        box.addView(home, new LinearLayout.LayoutParams(dp(360), ViewGroup.LayoutParams.WRAP_CONTENT));

        box.addView(text("Dirección fuera de casa (opcional, la de Tailscale)", 16, Color.LTGRAY));
        final EditText outside = field(preferences.getString(OUTSIDE_KEY, ""));
        box.addView(outside, new LinearLayout.LayoutParams(dp(360), ViewGroup.LayoutParams.WRAP_CONTENT));
        outside.setOnEditorActionListener((view, action, event) -> {
            connect(home.getText().toString(), outside.getText().toString());
            return true;
        });

        Button button = new Button(this);
        button.setText("Conectar");
        button.setOnClickListener(view -> connect(home.getText().toString(), outside.getText().toString()));
        box.addView(button, new LinearLayout.LayoutParams(dp(200), ViewGroup.LayoutParams.WRAP_CONTENT));

        if (problem != null) box.addView(text(problem, 15, Color.rgb(248, 113, 113)));

        for (final String address : history()) {
            Button previous = new Button(this);
            previous.setAllCaps(false);
            previous.setText(address.replaceFirst("^http://", ""));
            previous.setOnClickListener(view -> connect(address, ""));
            box.addView(previous, new LinearLayout.LayoutParams(dp(360), ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(box);
        root.addView(scroll, fill());
        button.requestFocus();
    }

    private EditText field(String address) {
        EditText input = new EditText(this);
        input.setText(address.replaceFirst("^http://", ""));
        input.setTextColor(Color.WHITE);
        input.setGravity(Gravity.CENTER);
        input.setSingleLine();
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        return input;
    }

    private void connect(String home, String outside) {
        String homeAddress = normalize(home);
        if (homeAddress == null) return;
        String outsideAddress = normalize(outside);
        SharedPreferences.Editor editor = preferences.edit().putString(KEY, homeAddress);
        if (outsideAddress == null) editor.remove(OUTSIDE_KEY);
        else editor.putString(OUTSIDE_KEY, outsideAddress);
        editor.apply();
        openReachable();
    }

    private static String normalize(String typed) {
        String address = typed.trim().replaceAll("/+$", "");
        if (address.isEmpty()) return null;
        return address.matches("(?i)^https?://.*") ? address : "http://" + address;
    }

    /** Back closes full screen, then goes back inside HomeCinema, then leaves the app. */
    @Override
    public void onBackPressed() {
        if (fullscreen != null) leaveFullscreen();
        else if (web != null) {
            web.evaluateJavascript("window.offlineBack && window.offlineBack()", closed -> {
                if ("true".equals(closed) || web == null) return;
                // The page asks to leave when Back is pressed on the tabs of the home screen.
                if (!"\"exit\"".equals(closed) && web.canGoBack()) web.goBack();
                else finish();
            });
        }
        else super.onBackPressed();
    }

    /**
     * Holding Back (or pressing Menu) opens the address screen: most TV remotes have no Menu key.
     * Handled here because the web view would otherwise take the key first.
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (code == KeyEvent.KEYCODE_MENU && down) {
            showSetup(null);
            return true;
        }
        if (code == KeyEvent.KEYCODE_BACK) {
            if (down && event.getRepeatCount() == 0) heldBack = false;
            if (down && !heldBack && event.getEventTime() - event.getDownTime() > 1000) {
                heldBack = true;
                showSetup(null);
            }
            // Releasing a long press must not also go back.
            if (heldBack) return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        destroyWeb();
        super.onDestroy();
    }

    private void leaveFullscreen() {
        if (fullscreen == null) return;
        root.removeView(fullscreen);
        fullscreen = null;
        fullscreenCallback.onCustomViewHidden();
        if (web != null) web.requestFocus();
    }

    private void destroyWeb() {
        fullscreen = null;
        if (web == null) return;
        WebView old = web;
        web = null;
        old.destroy();
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(16), dp(8), dp(16), dp(8));
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }
}
