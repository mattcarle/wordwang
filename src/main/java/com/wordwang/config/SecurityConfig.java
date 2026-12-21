package com.wordwang.config;

import com.wordwang.security.CsrfCookieFilter;
import com.wordwang.security.RoleMappingOidcUserService;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Only /api/admin/** and /api/auth/** go through Spring Security (see securityMatcher below) - gameplay
 * (/api/games/**, /ws/**, /api/highscores) stays exactly as before, reachable without a session or CSRF token,
 * matching the game's "no login to play" design. The admin pages log in through the shared identity provider (Keycloak,
 * the carle7-auth repo) with oauth2Login; the realm role {@code wordwang-admin} is what makes someone an admin.
 */
@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    // Scopes the CSRF cookie to this app's own path prefix (see application.properties'
    // server.servlet.session.cookie.path for the session cookie) so they don't clobber, or get
    // clobbered by, another app's cookies sharing the carle7.com domain.
    @Value("${app.base-path}")
    private String appBasePath;

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AppProperties props,
            ClientRegistrationRepository registrations,
            RoleMappingOidcUserService oidcUserService) throws Exception {
        CookieCsrfTokenRepository csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokenRepository.setCookiePath(appBasePath);

        http
                .securityMatcher("/api/admin/**", "/api/auth/**")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .authorizeHttpRequests(auth -> auth
                        // status, the login start, the provider's callback and logout
                        .requestMatchers("/api/auth/**").permitAll()
                        .anyRequest().hasRole("ADMIN"))
                .oauth2Login(login -> login
                        .authorizationEndpoint(endpoint -> endpoint
                                .baseUri(OidcConfig.AUTHORIZATION_PATH)
                                .authorizationRequestResolver(authorizationRequestResolver(registrations)))
                        .redirectionEndpoint(endpoint -> endpoint.baseUri(OidcConfig.CALLBACK_PATH + "/*"))
                        .userInfoEndpoint(info -> info.oidcUserService(oidcUserService))
                        // Back to the admin page, under the app's public base URL (it is served under a path prefix).
                        .successHandler((request, response, authentication) ->
                                response.sendRedirect(props.baseUrl() + "/admin"))
                        .failureHandler((request, response, exception) -> {
                            log.warn("Login failed: {}", exception.getMessage());
                            response.sendRedirect(props.baseUrl() + "/admin?loginFailed=1");
                        }))
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        // Also ends the identity provider's session; otherwise logging in again would sign straight back in.
                        // The SPA navigates to the returned URL (a fetch can't follow a cross-site redirect).
                        .logoutSuccessHandler((request, response, authentication) -> {
                            String back = props.baseUrl() + "/";
                            String url = back;
                            if (authentication != null && authentication.getPrincipal() instanceof OidcUser oidc
                                    && oidc.getIdToken() != null) {
                                url = props.oidc().issuer() + "/protocol/openid-connect/logout?id_token_hint="
                                        + encode(oidc.getIdToken().getTokenValue())
                                        + "&post_logout_redirect_uri=" + encode(back);
                            }
                            response.setStatus(HttpStatus.OK.value());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            // The url is built from percent-encoded parts, so it holds no characters that need JSON escaping.
                            response.getWriter().write("{\"logoutUrl\":\"" + url + "\"}");
                        }))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Forbidden")))
                .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable);

        return http.build();
    }

    /** Adds PKCE to the authorization request. */
    private static OAuth2AuthorizationRequestResolver authorizationRequestResolver(ClientRegistrationRepository registrations) {
        DefaultOAuth2AuthorizationRequestResolver resolver =
                new DefaultOAuth2AuthorizationRequestResolver(registrations, OidcConfig.AUTHORIZATION_PATH);
        resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
        return resolver;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
