package com.wordwang.admin;

import com.wordwang.audit.AuditService;
import com.wordwang.game.dto.GameEndResult;
import com.wordwang.game.dto.PlayerAuditView;
import com.wordwang.game.dto.PlayerView;
import com.wordwang.security.RoleMappingOidcUserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The admin endpoints sit behind the shared identity provider's login and the {@code wordwang-admin} role; gameplay
 * endpoints stay open. Also covers the audit endpoint's pagination and date filtering against real persisted rows.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:admin-access-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class AdminAccessTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    AuditService auditService;

    private static RequestPostProcessor admin() {
        return oidcLogin().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Test
    void identityProviderRoleMapsToAdmin() {
        assertThat(RoleMappingOidcUserService.authoritiesFor(List.of("wordwang-admin")).stream()
                .map(GrantedAuthority::getAuthority)).containsExactly("ROLE_ADMIN");
        assertThat(RoleMappingOidcUserService.authoritiesFor(List.of("energytracker-admin"))).isEmpty();
    }

    @Test
    void loggedOutIsUnauthorizedButCanReadStatusAndGameplayStaysOpen() throws Exception {
        mvc.perform(get("/api/admin/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/audit")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/admin/highscores").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/status")).andExpect(status().isOk()).andExpect(jsonPath("$.loggedIn").value(false));
        mvc.perform(get("/api/highscores")).andExpect(status().isOk());
    }

    @Test
    void accountWithoutTheAdminRoleIsForbiddenAndToldSo() throws Exception {
        mvc.perform(get("/api/auth/status").with(oidcLogin())).andExpect(status().isOk())
                .andExpect(jsonPath("$.loggedIn").value(true)).andExpect(jsonPath("$.isAdmin").value(false));
        mvc.perform(get("/api/admin/me").with(oidcLogin())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/highscores").with(oidcLogin()).with(csrf())).andExpect(status().isForbidden());
    }

    @Test
    void adminCanUseAdminEndpointsAndClearingNeedsACsrfToken() throws Exception {
        mvc.perform(get("/api/auth/status").with(admin())).andExpect(jsonPath("$.isAdmin").value(true));
        mvc.perform(get("/api/admin/me").with(admin())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/highscores").with(admin())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/highscores").with(admin()).with(csrf())).andExpect(status().isNoContent());
    }

    @Test
    void auditTrailIsPagedAndFilteredByDate() throws Exception {
        Instant now = Instant.now();
        recordGame("55555", now.minus(Duration.ofDays(5)));
        recordGame("66666", now);

        mvc.perform(get("/api/admin/audit?page=0&size=20").with(admin())).andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("\"totalElements\":2"), containsString("55555"), containsString("66666"))));

        String from = now.minus(Duration.ofDays(1)).toString();
        mvc.perform(get("/api/admin/audit?page=0&size=20&from=" + from).with(admin())).andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("\"totalElements\":1"), containsString("66666"), not(containsString("55555")))));
    }

    private void recordGame(String gameId, Instant createdAt) {
        List<PlayerAuditView> playerAudits = List.of(
                new PlayerAuditView("Alice", true, 20, true, true, null, List.of("GRADIENT")));
        List<PlayerView> players = List.of(new PlayerView(UUID.randomUUID(), "Alice", 20));
        auditService.recordGame(new GameEndResult(gameId, createdAt, "GRADIENT", players, players, playerAudits, 100,
                null, null, createdAt, createdAt.plusSeconds(120), false));
    }
}
