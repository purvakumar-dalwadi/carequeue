package com.carequeue.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        long accessTokenMinutes,
        long refreshTokenDays,
        String refreshCookieName,
        boolean cookieSecure,
        String cookieSameSite,
        String csrfCookieName
) {}
