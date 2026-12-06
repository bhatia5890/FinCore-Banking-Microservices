package com.fincore.apigateway.filter;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

@Component
public class GatewayCircuitBreakerFilter {

    private static final Logger log = LoggerFactory.getLogger(GatewayCircuitBreakerFilter.class);
    private final CircuitBreakerRegistry registry;

    public GatewayCircuitBreakerFilter(CircuitBreakerRegistry registry) {
        this.registry = registry;
    }

    public GatewayFilter apply(String circuitBreakerName, String serviceName) {
        CircuitBreaker circuitBreaker = registry.circuitBreaker(circuitBreakerName);
        return (ServerWebExchange exchange, GatewayFilterChain chain) ->
                chain.filter(exchange)
                        .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                        .onErrorResume(error -> {
                            log.warn("Gateway circuit breaker '{}' rejected/failed request to {}: {}",
                                    circuitBreakerName, serviceName, error.toString());
                            var response = exchange.getResponse();
                            if (response.isCommitted()) {
                                return Mono.error(error);
                            }
                            response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
                            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                            response.getHeaders().set(HttpHeaders.RETRY_AFTER, "5");
                            String body = "{\"status\":503,\"error\":\"Service temporarily unavailable\","
                                    + "\"service\":\"" + serviceName + "\","
                                    + "\"message\":\"Please retry shortly.\"}";
                            DataBuffer buffer = response.bufferFactory()
                                    .wrap(body.getBytes(StandardCharsets.UTF_8));
                            return response.writeWith(Mono.just(buffer));
                        });
    }
}
