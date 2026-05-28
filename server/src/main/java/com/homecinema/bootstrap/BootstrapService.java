package com.homecinema.bootstrap;

import com.homecinema.config.AppProperties;
import com.homecinema.settings.SettingsService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.awt.*;
import java.io.File;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URI;
import java.util.*;
import java.util.List;

@Slf4j
@Service
public class BootstrapService {

    private final AppProperties props;
    private final SettingsService settingsService;
    private int serverPort = 8090;

    public BootstrapService(AppProperties props, SettingsService settingsService) {
        this.props = props;
        this.settingsService = settingsService;
    }

    @PostConstruct
    public void init() {
        createDirectories();
    }

    @EventListener(WebServerInitializedEvent.class)
    public void onServerStarted(WebServerInitializedEvent event) {
        this.serverPort = event.getWebServer().getPort();
        log.info("HomeCinema server started on port {}", serverPort);
        log.info("Open: http://localhost:{}", serverPort);
        detectAndLogLanUrls();
        openBrowserIfDesktop();
    }

    private void createDirectories() {
        List<String> dirs = List.of(
                props.getMedia().getMoviesPath(),
                props.getMedia().getSeriesPath(),
                props.getMedia().getIncomingPath(),
                props.getStreaming().getCachePath(),
                props.getPoster().getCachePath(),
                props.getLogging().getPath(),
                "data"
        );
        for (String dir : dirs) {
            File f = new File(dir);
            if (!f.exists()) {
                boolean created = f.mkdirs();
                if (created) log.info("Created directory: {}", f.getAbsolutePath());
            }
        }
    }

    private void detectAndLogLanUrls() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr.isLoopbackAddress() || addr instanceof java.net.Inet6Address) continue;
                    log.info("LAN URL: http://{}:{}", addr.getHostAddress(), serverPort);
                }
            }
        } catch (Exception e) {
            log.debug("Could not detect LAN URLs: {}", e.getMessage());
        }
    }

    private void openBrowserIfDesktop() {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI("http://localhost:" + serverPort));
                log.info("Opened browser at http://localhost:{}", serverPort);
            }
        } catch (Exception e) {
            log.debug("Could not open browser: {}", e.getMessage());
        }
    }

    public void applyInitialSettings(String tmdbApiKey, String uiLanguage) {
        if (tmdbApiKey != null && !tmdbApiKey.isBlank()) {
            settingsService.set("metadata.tmdbApiKey", tmdbApiKey, "global");
        }
        if (uiLanguage != null && !uiLanguage.isBlank()) {
            settingsService.set("ui.defaultLanguage", uiLanguage, "global");
        }
    }

    public Map<String, Object> getServerInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("version", "1.0.0");
        info.put("port", serverPort);
        info.put("moviesPath", new File(props.getMedia().getMoviesPath()).getAbsolutePath());
        info.put("seriesPath", new File(props.getMedia().getSeriesPath()).getAbsolutePath());
        info.put("incomingPath", new File(props.getMedia().getIncomingPath()).getAbsolutePath());

        List<String> lanUrls = new ArrayList<>();
        lanUrls.add("http://localhost:" + serverPort);
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                Enumeration<InetAddress> addresses = ni.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr.isLoopbackAddress() || addr instanceof java.net.Inet6Address) continue;
                    lanUrls.add("http://" + addr.getHostAddress() + ":" + serverPort);
                }
            }
        } catch (Exception ignored) {}
        info.put("lanUrls", lanUrls);
        return info;
    }
}
