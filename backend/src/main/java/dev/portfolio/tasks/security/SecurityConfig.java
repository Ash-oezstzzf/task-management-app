package dev.portfolio.tasks.security;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.header.writers.CrossOriginOpenerPolicyHeaderWriter.CrossOriginOpenerPolicy;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    private static final RequestMatcher FAVICON = PathPatternRequestMatcher.withDefaults().matcher("/favicon.svg");


    private static final String PERMISSIONS_POLICY = "camera=(), microphone=(), geolocation=(), payment=(), usb=()";

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http,
                            JwtDecoder jwtDecoder,
                            JwtAuthenticationConverter jwtAuthenticationConverter,
                            SessionCookie sessionCookie,
                            @Value("${SESSION_COOKIE_SECURE:true}") boolean secureCookies,
                            @Value("${AUTH_RATE_LIMIT_PER_MINUTE:10}") int authLimit,
                            @Value("${API_RATE_LIMIT_PER_MINUTE:120}") int apiLimit,
                            @Value("${SIGNUP_RATE_LIMIT_PER_HOUR:5}") int signupLimit,
                            @Value("${MAIL_RATE_LIMIT_PER_HOUR:10}") int mailLimit) throws Exception {
        return http
                // The session is a cookie, so every state-changing request must also echo the XSRF-TOKEN cookie
                // in the X-XSRF-TOKEN header (double submit). Angular's HttpClient does this automatically.
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens(secureCookies)))
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        // Content-Security-Policy is set per request, with a nonce, by ContentSecurityPolicyFilter.
                        .httpStrictTransportSecurity(hsts -> hsts.maxAgeInSeconds(31_536_000).includeSubDomains(true))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy", PERMISSIONS_POLICY))
                        // Keep other sites' windows and pages from getting a handle on ours or embedding our files.
                        .crossOriginOpenerPolicy(coop -> coop.policy(CrossOriginOpenerPolicy.SAME_ORIGIN))
                        // Cross-Origin-Resource-Policy: same-origin everywhere except the favicon, which the
                        // portfolio's wake-up page loads from another site to see whether this free demo is awake.
                        .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(FAVICON,
                                new StaticHeadersWriter("Cross-Origin-Resource-Policy", "cross-origin")))
                        .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(new NegatedRequestMatcher(FAVICON),
                                new StaticHeadersWriter("Cross-Origin-Resource-Policy", "same-origin"))))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/auth/**", "/actuator/health", "/error").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/**").authenticated()
                        // The Angular app and its static files are public; all data sits behind /api.
                        .anyRequest().permitAll())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(JsonErrors.unauthorized(sessionCookie))
                        .accessDeniedHandler(JsonErrors.forbidden()))
                .addFilterBefore(new RateLimitFilter(authLimit, apiLimit, signupLimit, mailLimit), CsrfFilter.class)
                .addFilterBefore(sessionTokenFilter(jwtDecoder, jwtAuthenticationConverter, sessionCookie),
                        AnonymousAuthenticationFilter.class)
                .build();
    }

    /**
     * Checks the JWT from the session cookie. Wired by hand rather than with http.oauth2ResourceServer():
     * that DSL switches CSRF protection off for every request carrying a token, which is right for
     * Authorization headers but would leave a cookie-based session open to cross-site request forgery.
     */
    private static BearerTokenAuthenticationFilter sessionTokenFilter(JwtDecoder decoder,
                                                                      JwtAuthenticationConverter converter,
                                                                      SessionCookie sessionCookie) {
        JwtAuthenticationProvider provider = new JwtAuthenticationProvider(decoder);
        provider.setJwtAuthenticationConverter(converter);
        BearerTokenAuthenticationFilter filter = new BearerTokenAuthenticationFilter(new ProviderManager(provider));
        filter.setBearerTokenResolver(new CookieTokenResolver(sessionCookie));
        filter.setAuthenticationFailureHandler(new AuthenticationEntryPointFailureHandler(JsonErrors.unauthorized(sessionCookie)));
        return filter;
    }

    private static CookieCsrfTokenRepository csrfTokens(boolean secure) {
        CookieCsrfTokenRepository tokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        tokens.setCookieCustomizer(cookie -> cookie.secure(secure).sameSite("Strict").path("/"));
        return tokens;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${CORS_ALLOWED_ORIGINS:http://localhost:4300}") String origins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::strip).toList());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));
        cors.setExposedHeaders(List.of("Retry-After"));
        cors.setAllowCredentials(false);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }
}
