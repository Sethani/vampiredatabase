package nl.sol.vampiredatabase.api;

import jakarta.annotation.security.PermitAll;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Cookie;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.generated.api.AuthApi;
import nl.sol.vampiredatabase.generated.model.LoginRequest;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@PermitAll
public class AuthResource implements AuthApi {

    private static final String REFRESH_COOKIE_NAME = "vd_refresh_token";

    private final AuthService authService;

    @Context
    HttpHeaders httpHeaders;

    public AuthResource(AuthService authService) {
        this.authService = authService;
    }

    @Tag(name = "Auth")
    @Override
    public Response login(LoginRequest loginRequest) {
        AuthService.AuthResult result = authService.login(loginRequest, httpHeaders.getHeaderString("User-Agent"), null);
        return Response.ok(result.payload())
            .cookie(result.refreshCookie())
            .build();
    }

    @Tag(name = "Auth")
    @Override
    public Response refresh() {
        AuthService.AuthResult result = authService.refresh(readRefreshToken(), httpHeaders.getHeaderString("User-Agent"), null);
        return Response.ok(result.payload())
            .cookie(result.refreshCookie())
            .build();
    }

    @Tag(name = "Auth")
    @Override
    public Response logout() {
        authService.logout(readRefreshToken());
        return Response.noContent()
            .cookie(authService.expiredRefreshCookie())
            .build();
    }

    private String readRefreshToken() {
        Cookie cookie = httpHeaders.getCookies().get(REFRESH_COOKIE_NAME);
        return cookie == null ? null : cookie.getValue();
    }
}
