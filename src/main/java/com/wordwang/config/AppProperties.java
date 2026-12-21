package com.wordwang.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Where this instance is reached by browsers, and the shared identity provider it logs in through. Prod sets these from
 * the environment (docker-compose.yml): this app is the `wordwang` client at the
 * identity provider, each with its own client id and secret.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @DefaultValue("http://localhost:5174/wordwang") String baseUrl,
        @DefaultValue Oidc oidc) {

    /** The shared identity provider (Keycloak realm). The defaults match the dev realm in carle7-auth. */
    public record Oidc(
            @DefaultValue("http://localhost:8180/realms/carle7") String issuer,
            @DefaultValue("wordwang") String clientId,
            @DefaultValue("dev-secret-wordwang") String clientSecret) {
    }
}
