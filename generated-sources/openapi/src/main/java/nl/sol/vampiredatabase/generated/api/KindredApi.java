package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.ErrorResponse;
import nl.sol.vampiredatabase.generated.model.KindredWithIds;
import nl.sol.vampiredatabase.generated.model.KindredWithObjects;
import java.util.UUID;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;




import java.io.InputStream;
import java.util.Map;
import java.util.List;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

@org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition(
   info = @org.eclipse.microprofile.openapi.annotations.info.Info(
        title = "Kindred", version="1.0.0-dev", description="Kindred CRUD and detail endpoints."
   ),
   tags = @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Kindred", description="Kindred CRUD and detail endpoints.")
)
@org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Kindred", description="Kindred CRUD and detail endpoints.")
@org.eclipse.microprofile.openapi.annotations.security.SecuritySchemes(value = {
    @org.eclipse.microprofile.openapi.annotations.security.SecurityScheme(
        securitySchemeName = "bearerAuth",
        type = org.eclipse.microprofile.openapi.annotations.enums.SecuritySchemeType.HTTP,
        description = "",
        scheme = "bearer", bearerFormat = "JWT"
    )
})
@Path("/api/kindred")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T18:38:57.170663200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public interface KindredApi {

    @POST
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "createKindred", summary = "Create a kindred", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Kindred")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "201", description = "Kindred created",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = KindredWithObjects.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "400", description = "Invalid kindred payload",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response createKindred(@Valid @NotNull KindredWithIds kindredWithIds);

    @DELETE
    @Path("/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "deleteKindred", summary = "Delete a kindred", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Kindred")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "204", description = "Kindred deleted",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json")
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Kindred not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response deleteKindred(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id);

    @GET
    @Path("/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getKindredById", summary = "Get full kindred details", description = "Returns full recursive kindred details. If recursionDepth is omitted, the backend may expand to the full available depth allowed by the domain and permissions. ")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Kindred")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Full kindred details",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = KindredWithObjects.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Kindred not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getKindredById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id,@QueryParam("recursionDepth") @Min(0)  @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Maximum recursion depth for recursively expanded linked kindred. If omitted, the backend may return the full permitted recursive depth. ")  Integer recursionDepth);

    @PUT
    @Path("/{id}")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "replaceKindred", summary = "Replace a kindred", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Kindred")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Updated kindred",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = KindredWithObjects.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "400", description = "Invalid kindred payload",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Kindred not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response replaceKindred(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id,@Valid @NotNull KindredWithIds kindredWithIds,@QueryParam("recursionDepth") @Min(0)  @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Maximum recursion depth for recursively expanded linked kindred. If omitted, the backend may return the full permitted recursive depth. ")  Integer recursionDepth);
}
