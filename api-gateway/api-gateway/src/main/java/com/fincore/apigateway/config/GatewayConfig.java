
package com.fincore.apigateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import com.fincore.apigateway.filter.GatewayCircuitBreakerFilter;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Configuration
public class GatewayConfig {

    @Bean
    public RedisRateLimiter redisRateLimiter() {
        return new RedisRateLimiter(100, 200, 1);
    }

    @Bean
    @Primary
    public KeyResolver userKeyResolver() {

        return exchange -> {

            String authorization = exchange.getRequest()
                    .getHeaders()
                    .getFirst("Authorization");

            // Authenticated request: hash the token
            if (authorization != null &&
                    authorization.startsWith("Bearer ")) {

                String token = authorization.substring(7);

                try {
                    MessageDigest digest =
                            MessageDigest.getInstance("SHA-256");

                    byte[] hash = digest.digest(
                            token.getBytes(java.nio.charset.StandardCharsets.UTF_8)
                    );

                    return reactor.core.publisher.Mono.just(
                            "token:" + HexFormat.of().formatHex(hash)
                    );

                } catch (NoSuchAlgorithmException exception) {
                    return reactor.core.publisher.Mono.error(exception);
                }
            }

            // Unauthenticated request: use client IP
            String clientIp = "unknown";

            if (exchange.getRequest().getRemoteAddress() != null &&
                    exchange.getRequest().getRemoteAddress().getAddress() != null) {

                clientIp = exchange.getRequest()
                        .getRemoteAddress()
                        .getAddress()
                        .getHostAddress();
            }

            return reactor.core.publisher.Mono.just("ip:" + clientIp);
        };
    }

    @Bean
    public RouteLocator gatewayRoutes(
            RouteLocatorBuilder builder,
            RedisRateLimiter redisRateLimiter,
            KeyResolver userKeyResolver,
            GatewayCircuitBreakerFilter circuitBreakerFilter) {

        return builder.routes()
                .route("auth-service", route -> route
                        .path("/auth/**")
                        .filters(filters -> filters
                                .requestRateLimiter(config -> config
                                        .setRateLimiter(redisRateLimiter)
                                        .setKeyResolver(userKeyResolver))
                                .filter(circuitBreakerFilter.apply("gatewayAuth", "auth-service")))
                        .uri("lb://auth-service"))
                .route("account-service", route -> route
                        .path("/accounts/**")
                        .filters(filters -> filters
                                .requestRateLimiter(config -> config
                                        .setRateLimiter(redisRateLimiter)
                                        .setKeyResolver(userKeyResolver))
                                .filter(circuitBreakerFilter.apply("gatewayAccount", "account-service")))
                        .uri("lb://account-service"))
                .route("payment-service", route -> route
                        .path("/payments/**")
                        .filters(filters -> filters
                                .requestRateLimiter(config -> config
                                        .setRateLimiter(redisRateLimiter)
                                        .setKeyResolver(userKeyResolver))
                                .filter(circuitBreakerFilter.apply("gatewayPayment", "payment-service")))
                        .uri("lb://payment-service"))
                .route("notification-service", route -> route
                        .path("/notifications/**")
                        .filters(filters -> filters
                                .requestRateLimiter(config -> config
                                        .setRateLimiter(redisRateLimiter)
                                        .setKeyResolver(userKeyResolver))
                                .filter(circuitBreakerFilter.apply("gatewayNotification", "notification-service")))
                        .uri("lb://notification-service"))
                .build();
    }
}
