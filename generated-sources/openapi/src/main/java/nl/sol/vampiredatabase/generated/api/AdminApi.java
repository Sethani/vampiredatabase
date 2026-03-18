package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.AdminPingResponse;
import nl.sol.vampiredatabase.generated.model.ErrorResponse;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;




import java.io.InputStream;
import java.util.Map;
import java.util.List;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

@org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition(
   info = @org.eclipse.microprofile.openapi.annotations.info.Info(
        title = "Admin", version="1.0.0-dev", description="Example administrative extension point."
   ),
   tags = @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin", description="Example administrative extension point.")
)
@org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin", description="Example administrative extension point.")
@org.eclipse.microprofile.openapi.annotations.security.SecuritySchemes(value = {
    @org.eclipse.microprofile.openapi.annotations.security.SecurityScheme(
        securitySchemeName = "bearerAuth",
        type = org.eclipse.microprofile.openapi.annotations.enums.SecuritySchemeType.HTTP,
        description = "",
        scheme = "bearer", bearerFormat = "JWT"
    )
})
@Path("/api/admin/ping")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T18:38:57.170663200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public interface AdminApi {

    @GET
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "adminPing", summary = "Example admin-only endpoint", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Admin endpoint reachable",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminPingResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response adminPing();
}
