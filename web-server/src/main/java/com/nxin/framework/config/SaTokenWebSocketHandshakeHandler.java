package com.nxin.framework.config;

import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.security.Principal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
@Component
public class SaTokenWebSocketHandshakeHandler extends DefaultHandshakeHandler {

    private static final String BEARER_PREFIX = "Bearer ";

    @Override
    protected Principal determineUser(
            ServerHttpRequest request,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {
        String token = resolveToken(request);
        if (!StringUtils.hasText(token)) {
            log.info("WebSocket handshake without Sa-Token, uri={}", request.getURI());
            return super.determineUser(request, wsHandler, attributes);
        }
        try {
            Object loginId = getLoginIdByToken(token);
            if (loginId != null && StringUtils.hasText(loginId.toString())) {
                log.info("WebSocket handshake resolved principal={}, uri={}", loginId, request.getURI().getPath());
                return new StompPrincipal(loginId.toString());
            }
            log.info("WebSocket handshake token resolved empty loginId, uri={}", request.getURI().getPath());
        } catch (Exception e) {
            log.warn("Failed to resolve websocket principal by Sa-Token", e);
        }
        return super.determineUser(request, wsHandler, attributes);
    }

    protected Object getLoginIdByToken(String token) {
        return StpUtil.getLoginIdByToken(token);
    }

    private String resolveToken(ServerHttpRequest request) {
        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization)) {
            authorization = UriComponentsBuilder.fromUri(request.getURI())
                    .build()
                    .getQueryParams()
                    .getFirst(HttpHeaders.AUTHORIZATION);
        }
        if (StringUtils.hasText(authorization)) {
            return stripBearerPrefix(authorization);
        }
        String token = UriComponentsBuilder.fromUri(request.getURI())
                .build()
                .getQueryParams()
                .getFirst("token");
        return StringUtils.hasText(token) ? stripBearerPrefix(token) : null;
    }

    private String stripBearerPrefix(String value) {
        String token = URLDecoder.decode(value, StandardCharsets.UTF_8).trim();
        if (token.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return token.substring(BEARER_PREFIX.length()).trim();
        }
        return token;
    }

    private static class StompPrincipal implements Principal {
        private final String name;

        private StompPrincipal(String name) {
            this.name = name;
        }

        @Override
        public String getName() {
            return name;
        }
    }
}
