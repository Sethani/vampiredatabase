package nl.sol.vampiredatabase.auth.service;

import io.smallrye.config.ConfigMapping;
import java.time.Duration;

@ConfigMapping(prefix = "app.auth")
public interface AuthConfig {

    Duration accessTokenTtl();

    Duration refreshTokenTtl();

    String refreshCookieName();

    boolean refreshCookieSecure();

    String refreshCookiePath();

    String issuer();

    String adminRole();
}
