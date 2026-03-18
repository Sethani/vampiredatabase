package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.generated.api.MeApi;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
public class MeResource implements MeApi {

    private final AuthService authService;
    private final JsonWebToken jsonWebToken;

    public MeResource(AuthService authService, JsonWebToken jsonWebToken) {
        this.authService = authService;
        this.jsonWebToken = jsonWebToken;
    }

    @Authenticated
    @Tag(name = "Me")
    @Override
    public Response getCurrentUser() {
        return Response.ok(authService.currentUser(jsonWebToken)).build();
    }
}
