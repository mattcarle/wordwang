package com.wordwang.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the identity provider's realm roles (the {@code roles} claim) into this app's one level: the
 * {@code wordwang-admin} role is ADMIN. An account without it still logs in, but has no authority here and is told it
 * has no access.
 */
@Component
public class RoleMappingOidcUserService extends OidcUserService {

    public static final String ADMIN_ROLE = "wordwang-admin";

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        OidcUser loaded = super.loadUser(request);
        List<GrantedAuthority> authorities = new ArrayList<>(loaded.getAuthorities());
        authorities.addAll(authoritiesFor(roles(loaded)));
        return new DefaultOidcUser(authorities, loaded.getIdToken(), loaded.getUserInfo(), "sub");
    }

    /** ROLE_ADMIN for the admin role; nothing for anyone else. */
    public static List<GrantedAuthority> authoritiesFor(List<String> roles) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (roles.contains(ADMIN_ROLE)) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        return authorities;
    }

    private static List<String> roles(OidcUser user) {
        List<String> fromIdToken = user.getIdToken() == null ? null : user.getIdToken().getClaimAsStringList("roles");
        if (fromIdToken != null) {
            return fromIdToken;
        }
        List<String> fromUserInfo = user.getUserInfo() == null ? null : user.getUserInfo().getClaimAsStringList("roles");
        return fromUserInfo == null ? List.of() : fromUserInfo;
    }
}
