// INF 345 Week 12 - request metrics and a log line per request, for a Spring Boot app.
//
// 1. Dependencies (versions come from Spring Boot):
//      Maven:  spring-boot-starter-actuator  and  io.micrometer:micrometer-registry-prometheus
//      Gradle: implementation 'org.springframework.boot:spring-boot-starter-actuator'
//              runtimeOnly 'io.micrometer:micrometer-registry-prometheus'
// 2. application.properties - the three lines in application.properties next to this file.
// 3. Put this class in your application's package, change the package line, fill the THREE
//    blanks (____).
// Spring Boot then serves GET /actuator/prometheus (not /metrics - the M6 marker accepts it).
package com.note.note_service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

@Component
public class RequestMetrics extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestMetrics.class);
    private final MeterRegistry registry;

    public RequestMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            Duration took = Duration.ofNanos(System.nanoTime() - start);
            // BLANK 3 - the route TEMPLATE Spring matched ("/notes/{id}"), never
            // request.getRequestURI() ("/notes/42"). Spring stores it in a request attribute.
            Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
            String route = pattern != null ? pattern.toString() : "unmatched";
            String method = request.getMethod();
            String code = String.valueOf(response.getStatus());

            // BLANK 1 - which meter only ever goes up? For Prometheus, Micrometer names it
            // http_requests_total.
            Counter.builder("http.requests")
                    .description("Requests served, by method, route and status code.")
                    .tags("method", method, "route", route, "code", code)
                    .register(registry)
                    .increment();

            // BLANK 2 - which meter measures durations? With fixed buckets it is exported as a
            // Prometheus HISTOGRAM: http_request_duration_seconds_bucket, _count and _sum.
            Timer.builder("http.request.duration")
                    .description("Time to answer a request, in seconds.")
                    .tags("method", method, "route", route)
                    .serviceLevelObjectives(Duration.ofMillis(5), Duration.ofMillis(10),
                            Duration.ofMillis(25), Duration.ofMillis(50), Duration.ofMillis(100),
                            Duration.ofMillis(250), Duration.ofMillis(500), Duration.ofSeconds(1),
                            Duration.ofMillis(2500), Duration.ofSeconds(5))
                    .register(registry)
                    .record(took);

            log.info("request method={} route={} status={} duration_s={}", method, route, code,
                    took.toNanos() / 1e9);
        }
    }
}
