package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.ErrorResponse;
import nl.sol.vampiredatabase.generated.model.PageResponsePersonSearchResult;
import nl.sol.vampiredatabase.generated.model.PersonSearchRequest;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;




import java.io.InputStream;
import java.util.Map;
import java.util.List;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

@org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition(
   info = @org.eclipse.microprofile.openapi.annotations.info.Info(
        title = "Queries", version="1.0.0-dev", description="Paged query endpoints for larger result sets."
   ),
   tags = @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Queries", description="Paged query endpoints for larger result sets.")
)
@org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Queries", description="Paged query endpoints for larger result sets.")
@org.eclipse.microprofile.openapi.annotations.security.SecuritySchemes(value = {
    @org.eclipse.microprofile.openapi.annotations.security.SecurityScheme(
        securitySchemeName = "bearerAuth",
        type = org.eclipse.microprofile.openapi.annotations.enums.SecuritySchemeType.HTTP,
        description = "",
        scheme = "bearer", bearerFormat = "JWT"
    )
})
@Path("/api/queries/person/search")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T22:44:16.666996200+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public interface QueriesApi {

    @POST
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "searchPerson", summary = "Search people", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Queries")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Paged search results",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = PageResponsePersonSearchResult.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "400", description = "Invalid search request",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response searchPerson(@Valid @NotNull PersonSearchRequest personSearchRequest);
}
