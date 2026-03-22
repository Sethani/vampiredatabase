package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.AdminPingResponse;
import nl.sol.vampiredatabase.generated.model.AdminUserAccessRequest;
import nl.sol.vampiredatabase.generated.model.AdminUserAccessResponse;
import nl.sol.vampiredatabase.generated.model.ErrorResponse;
import nl.sol.vampiredatabase.generated.model.HistoricalPerson;
import java.time.OffsetDateTime;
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
@Path("/api/admin")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-22T18:05:05.285620600+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public interface AdminApi {

    @GET
    @Path("/ping")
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

    @GET
    @Path("/person/{id}/history")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getPersonHistoryById", summary = "Get historical person details", description = "Returns a historical recursive person snapshot for administrative use. Only the top-level person carries revision navigation metadata; nested infos and tags only indicate whether they changed in the last revision. ")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Historical person details",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = HistoricalPerson.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized for historical data",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Person not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getPersonHistoryById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id,@QueryParam("recursionDepth") @Min(0)  @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Maximum recursion depth for recursively expanded related people. If omitted, the backend may return the default permitted recursive depth. ")  Integer recursionDepth,@QueryParam("at")  @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Historical timestamp to resolve. If omitted, the backend may use the latest available version visible to the caller. ")  OffsetDateTime at);

    @GET
    @Path("/users/{id}/access")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getUserAccessById", summary = "Get admin-managed access state for a user", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "User access state",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminUserAccessResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "User not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getUserAccessById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id);

    @PUT
    @Path("/users/{id}/access")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "replaceUserAccessById", summary = "Replace person link, permissions, data-security grants, and activation for a user", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Updated user access state",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminUserAccessResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "400", description = "Invalid access payload",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "User or linked person not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response replaceUserAccessById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id,@Valid @NotNull AdminUserAccessRequest adminUserAccessRequest);
}
