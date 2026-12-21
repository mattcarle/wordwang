package com.wordwang.admin;

import com.wordwang.config.AppProperties;
import com.wordwang.config.OidcConfig;
import com.wordwang.highscore.HighScoreService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/**
 * Admin actions, and the small set of endpoints the admin page uses to log in. Login itself happens at the shared
 * identity provider: the browser is sent to {@code /api/auth/login}, then on to the provider, and comes back through
 * Spring Security's callback (see SecurityConfig). Logout is {@code POST /api/auth/logout}, also in SecurityConfig.
 */
@RestController
public class AdminController {

    private final HighScoreService highScoreService;
    private final AppProperties props;

    public AdminController(HighScoreService highScoreService, AppProperties props) {
        this.highScoreService = highScoreService;
        this.props = props;
    }

    /** What the admin page needs to know about the current login. Public. */
    public record AuthStatus(String name, String email, boolean loggedIn, boolean isAdmin) {
    }

    @GetMapping("/api/auth/status")
    public AuthStatus status(Authentication authentication) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken
                || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof OidcUser oidc)) {
            return new AuthStatus(null, null, false, false);
        }
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return new AuthStatus(oidc.getFullName(), oidc.getEmail(), true, admin);
    }

    /**
     * Starts a login: redirects to the identity provider. Absolute, because the app is served under a path prefix that
     * the edge proxy strips.
     */
    @GetMapping("/api/auth/login")
    public void login(HttpServletResponse response) throws IOException {
        response.sendRedirect(props.baseUrl() + OidcConfig.AUTHORIZATION_PATH + "/" + OidcConfig.REGISTRATION_ID);
    }

    /** Reachable only by an admin (see SecurityConfig) - the frontend uses this to check access on load. */
    @GetMapping("/api/admin/me")
    public ResponseEntity<Void> me() {
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/admin/highscores")
    public ResponseEntity<Void> clearHighScores() {
        highScoreService.clearAll();
        return ResponseEntity.noContent().build();
    }
}
