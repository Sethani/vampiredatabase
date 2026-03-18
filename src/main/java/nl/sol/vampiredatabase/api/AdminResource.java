package nl.sol.vampiredatabase.api;

import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.service.AuthConfig;
import nl.sol.vampiredatabase.generated.api.AdminApi;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
public class AdminResource implements AdminApi {

    private final AuthConfig authConfig;
    private final ApiModelMapper apiModelMapper;

    public AdminResource(AuthConfig authConfig, ApiModelMapper apiModelMapper) {
        this.authConfig = authConfig;
        this.apiModelMapper = apiModelMapper;
    }

    @RolesAllowed("ADMIN")
    @Tag(name = "Admin")
    @Override
    public Response adminPing() {
        return Response.ok(apiModelMapper.toAdminPingResponse(java.util.Map.of(
            "message", "admin endpoint reachable",
            "requiredRole", authConfig.adminRole()
        ))).build();
    }
}
