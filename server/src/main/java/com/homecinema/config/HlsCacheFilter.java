package com.homecinema.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Overrides Cache-Control for HLS .ts segments to allow browser caching.
 * The ResourceHandler sets no-store for all /hls/** files (required for .m3u8 playlists),
 * but .ts segments are immutable once written and benefit from aggressive caching.
 */
@Component
public class HlsCacheFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (uri.startsWith("/hls/") && uri.endsWith(".ts")) {
            chain.doFilter(request, new CacheOverrideWrapper(response));
        } else {
            chain.doFilter(request, response);
        }
    }

    private static class CacheOverrideWrapper extends HttpServletResponseWrapper {
        CacheOverrideWrapper(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void setHeader(String name, String value) {
            if ("Cache-Control".equalsIgnoreCase(name)) {
                super.setHeader(name, "public, max-age=604800, immutable");
            } else {
                super.setHeader(name, value);
            }
        }

        @Override
        public void addHeader(String name, String value) {
            if ("Cache-Control".equalsIgnoreCase(name)) {
                super.setHeader(name, "public, max-age=604800, immutable");
            } else {
                super.addHeader(name, value);
            }
        }
    }
}
