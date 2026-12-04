package com.authoritypro.platform.runtime.infrastructure.http;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.security.web.session.DisableEncodeUrlFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class HttpSecurityConfiguration {

    @Bean
    CookieCsrfTokenRepository csrfTokenRepository(@Value("${authority.session.secure}") boolean secureCookie) {
        CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
        repository.setCookiePath("/");
        // The SPA reads this value and echoes it in X-XSRF-TOKEN; the session cookie stays HttpOnly.
        repository.setCookieCustomizer(
                cookie -> cookie.httpOnly(false).sameSite("Lax").secure(secureCookie));
        return repository;
    }

    @Bean
    FilterRegistrationBean<Filter> securityHeadersFilter(
            @Value("${authority.http.hsts-max-age}") long hstsMaxAgeSeconds) {
        var registration = new FilterRegistrationBean<Filter>(new SecurityHeadersFilter(hstsMaxAgeSeconds));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 5);
        return registration;
    }

    @Bean
    SecurityFilterChain closedHttpBoundary(
            HttpSecurity http, HttpProblems problems, CookieCsrfTokenRepository repository) throws Exception {
        // Match the original URI, not a decoded/normalized MVC pattern or a HEAD alias.
        RequestMatcher exactProbeGet = request -> request.getDispatcherType() == DispatcherType.REQUEST
                && "GET".equals(request.getMethod())
                && request.getContextPath().isEmpty()
                && ("/actuator/health/liveness".equals(request.getRequestURI())
                        || "/actuator/health/readiness".equals(request.getRequestURI()));
        // The scrape target is a direct local peer; a proxied request rewrites the peer or
        // carries forwarding headers, so both cases stay closed.
        RequestMatcher directScrapeGet = request -> request.getDispatcherType() == DispatcherType.REQUEST
                && "GET".equals(request.getMethod())
                && request.getContextPath().isEmpty()
                && "/actuator/prometheus".equals(request.getRequestURI())
                && directLoopback(request);

        http.authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(exactProbeGet)
                        .permitAll()
                        .requestMatchers(directScrapeGet)
                        .permitAll()
                        .anyRequest()
                        .denyAll())
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .anonymous(AbstractHttpConfigurer::disable)
                .servletApi(AbstractHttpConfigurer::disable)
                .rememberMe(AbstractHttpConfigurer::disable)
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository())
                        .requireExplicitSave(true))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.csrfTokenRepository(repository)
                        .csrfTokenRequestHandler(new XorCsrfTokenRequestAttributeHandler()))
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(problems).accessDeniedHandler(problems))
                .addFilterBefore(new HttpProblemBoundaryFilter(problems), DisableEncodeUrlFilter.class);
        return http.build();
    }

    private static boolean directLoopback(jakarta.servlet.http.HttpServletRequest request) {
        if (request.getHeader("X-Forwarded-For") != null
                || request.getHeader("X-Real-IP") != null
                || request.getHeader("Forwarded") != null) {
            return false;
        }
        String remote = request.getRemoteAddr();
        if (remote == null || remote.isBlank()) return false;
        try {
            return java.net.InetAddress.getByName(remote).isLoopbackAddress();
        } catch (java.net.UnknownHostException invalidAddress) {
            return false;
        }
    }

    @Bean
    WebSecurityCustomizer closedFirewall(HttpProblems problems) {
        StrictHttpFirewall firewall = new StrictHttpFirewall();
        // Syntactically valid standard methods reach denyAll (including TRACE/CONNECT).
        // Malformed methods and unsafe path encodings remain firewall bad requests.
        firewall.setAllowedHttpMethods(
                List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "TRACE", "CONNECT"));
        return web -> web.httpFirewall(firewall).requestRejectedHandler(problems);
    }
}
