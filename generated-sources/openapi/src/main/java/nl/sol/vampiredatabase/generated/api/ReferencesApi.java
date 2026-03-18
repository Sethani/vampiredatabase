package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.ErrorResponse;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;




import java.io.InputStream;
import java.util.Map;
import java.util.List;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

@org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition(
   info = @org.eclipse.microprofile.openapi.annotations.info.Info(
        title = "References", version="1.0.0-dev", description="Reference-data endpoints for frontend controls."
   ),
   tags = @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References", description="Reference-data endpoints for frontend controls.")
)
@org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References", description="Reference-data endpoints for frontend controls.")
@org.eclipse.microprofile.openapi.annotations.security.SecuritySchemes(value = {
    @org.eclipse.microprofile.openapi.annotations.security.SecurityScheme(
        securitySchemeName = "bearerAuth",
        type = org.eclipse.microprofile.openapi.annotations.enums.SecuritySchemeType.HTTP,
        description = "",
        scheme = "bearer", bearerFormat = "JWT"
    )
})
@Path("/api/references/clans")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T21:45:19.536326300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public interface ReferencesApi {

    @GET
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getClans", summary = "Get all clans for dropdowns and other frontend controls", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "List of clans",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ReferenceOption.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getClans();
}
