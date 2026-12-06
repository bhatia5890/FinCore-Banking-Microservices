
package com.fincore.apigateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
public class TraceIdFilter implements GlobalFilter, Ordered {

    private static final Logger log =
            LoggerFactory.getLogger(TraceIdFilter.class);

    private static final String TRACE_ID_HEADER = "X-Trace-Id";

    @Override
    public Mono<Void> filter(
            ServerWebExchange exchange,
            GatewayFilterChain chain) {

        String traceId = exchange.getRequest()
                .getHeaders()
                .getFirst(TRACE_ID_HEADER);

        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }

        final String finalTraceId = traceId;

        ServerHttpRequest request = exchange.getRequest()
                .mutate()
                .headers(headers ->
                        headers.set(TRACE_ID_HEADER, finalTraceId))
                .build();

        ServerWebExchange mutatedExchange = exchange.mutate()
                .request(request)
                .response(exchange.getResponse())
                .build();

        mutatedExchange.getResponse()
                .getHeaders()
                .set(TRACE_ID_HEADER, finalTraceId);

        log.info("Incoming request: traceId={}, method={}, path={}",
                finalTraceId,
                request.getMethod(),
                request.getURI().getPath());

        return chain.filter(mutatedExchange)
                .doOnSuccess(unused ->
                        log.info("Request completed: traceId={}", finalTraceId))
                .doOnError(error ->
                        log.error("Request failed: traceId={}, error={}",
                                finalTraceId, error.getMessage()));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
