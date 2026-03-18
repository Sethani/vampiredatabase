package nl.sol.vampiredatabase.api;

import jakarta.annotation.security.PermitAll;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.generated.api.HealthApi;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@PermitAll
public class HealthResource implements HealthApi {

    private final ApiModelMapper apiModelMapper;

    public HealthResource(ApiModelMapper apiModelMapper) {
        this.apiModelMapper = apiModelMapper;
    }

    @Tag(name = "Health")
    @Override
    public Response getHealth() {
        return Response.ok(apiModelMapper.toHealthResponse("UP", "api")).build();
    }
}
