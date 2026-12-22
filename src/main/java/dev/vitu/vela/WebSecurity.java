package dev.vitu.vela;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * The panel has no login, so other sites open in the same browser must not reach it. The host check stops DNS rebinding,
 * the origin check stops cross-site requests, and the headers limit what a page can load and who can frame it.
 */
@Component
class WebSecurity extends OncePerRequestFilter {

    private final Set<String> hosts;

    WebSecurity(@Value("${vela.allowed-hosts:localhost,127.0.0.1}") Set<String> hosts) {
        this.hosts = hosts;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Content-Security-Policy", "default-src 'self'; img-src 'self' data:; object-src 'none'; "
                + "base-uri 'none'; form-action 'self'; frame-ancestors 'none'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        String path = request.getRequestURI();
        if (path.startsWith("/api/")) {
            response.setHeader("Cache-Control", "no-store");
        }
        if (path.startsWith("/api/") || path.startsWith("/painel")) {
            response.setHeader("X-Robots-Tag", "noindex, nofollow");
        }
        String origin = request.getHeader("Origin");
        String self = request.getScheme() + "://" + request.getHeader("Host");
        if (!hosts.contains(request.getServerName()) || origin != null && !origin.equals(self)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        chain.doFilter(request, response);
    }
}
