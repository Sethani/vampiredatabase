package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.AdminIndexBoonRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexBoonResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexCategoryRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexCategoryResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexEventRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexEventResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexInfoRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexInfoResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexLanguageRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexLanguageResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexTagRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexTagResponse;
import nl.sol.vampiredatabase.generated.model.AdminPingResponse;
import nl.sol.vampiredatabase.generated.model.AdminReorderRequest;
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
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", comments = "Generator version: 7.28.0")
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


    @POST
    @Path("/index/boon-types")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "createAdminIndexBoon", summary = "Create a boon type", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "201", description = "Created boon type",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexBoonResponse.class))
        })
    })
    Response createAdminIndexBoon(@Valid @NotNull AdminIndexBoonRequest adminIndexBoonRequest
);


    @POST
    @Path("/index/categories")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "createAdminIndexCategory", summary = "Create a category index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "201", description = "Created category index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexCategoryResponse.class))
        })
    })
    Response createAdminIndexCategory(@Valid @NotNull AdminIndexCategoryRequest adminIndexCategoryRequest
);


    @POST
    @Path("/index/event-templates")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "createAdminIndexEvent", summary = "Create an event template", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "201", description = "Created event template",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexEventResponse.class))
        })
    })
    Response createAdminIndexEvent(@Valid @NotNull AdminIndexEventRequest adminIndexEventRequest
);


    @POST
    @Path("/index/info-types")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "createAdminIndexInfo", summary = "Create an info index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "201", description = "Created info index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexInfoResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "400", description = "Invalid request payload",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response createAdminIndexInfo(@Valid @NotNull AdminIndexInfoRequest adminIndexInfoRequest
);


    @POST
    @Path("/index/languages")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "createAdminIndexLanguage", summary = "Create a language", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "201", description = "Created language",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexLanguageResponse.class))
        })
    })
    Response createAdminIndexLanguage(@Valid @NotNull AdminIndexLanguageRequest adminIndexLanguageRequest
);


    @POST
    @Path("/index/tags")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "createAdminIndexTag", summary = "Create a tag index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "201", description = "Created tag index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexTagResponse.class))
        })
    })
    Response createAdminIndexTag(@Valid @NotNull AdminIndexTagRequest adminIndexTagRequest
);


    @DELETE
    @Path("/index/boon-types/{id}")
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "deleteAdminIndexBoonById", summary = "Delete a boon type", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "204", description = "Boon type deleted",  content = {
            
        })
    })
    Response deleteAdminIndexBoonById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @DELETE
    @Path("/index/categories/{id}")
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "deleteAdminIndexCategoryById", summary = "Delete a category index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "204", description = "Category index deleted",  content = {
            
        })
    })
    Response deleteAdminIndexCategoryById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @DELETE
    @Path("/index/event-templates/{id}")
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "deleteAdminIndexEventById", summary = "Delete an event template", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "204", description = "Event template deleted",  content = {
            
        })
    })
    Response deleteAdminIndexEventById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @DELETE
    @Path("/index/info-types/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "deleteAdminIndexInfoById", summary = "Delete an info index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "204", description = "Info index deleted",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json")
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Info index not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response deleteAdminIndexInfoById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @DELETE
    @Path("/index/languages/{languageId}")
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "deleteAdminIndexLanguageById", summary = "Delete a language", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "204", description = "Language deleted",  content = {
            
        })
    })
    Response deleteAdminIndexLanguageById(@PathParam("languageId") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Language identifier") String languageId
);


    @DELETE
    @Path("/index/tags/{id}")
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "deleteAdminIndexTagById", summary = "Delete a tag index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "204", description = "Tag index deleted",  content = {
            
        })
    })
    Response deleteAdminIndexTagById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @GET
    @Path("/index/boon-types/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getAdminIndexBoonById", summary = "Get a boon type", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Boon type",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexBoonResponse.class))
        })
    })
    Response getAdminIndexBoonById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @GET
    @Path("/index/categories/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getAdminIndexCategoryById", summary = "Get a category index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Category index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexCategoryResponse.class))
        })
    })
    Response getAdminIndexCategoryById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @GET
    @Path("/index/event-templates/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getAdminIndexEventById", summary = "Get an event template", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Event template",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexEventResponse.class))
        })
    })
    Response getAdminIndexEventById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @GET
    @Path("/index/info-types/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getAdminIndexInfoById", summary = "Get an info index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Info index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexInfoResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Info index not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getAdminIndexInfoById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @GET
    @Path("/index/languages/{languageId}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getAdminIndexLanguageById", summary = "Get a language", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Language",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexLanguageResponse.class))
        })
    })
    Response getAdminIndexLanguageById(@PathParam("languageId") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Language identifier") String languageId
);


    @GET
    @Path("/index/tags/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getAdminIndexTagById", summary = "Get a tag index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Tag index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexTagResponse.class))
        })
    })
    Response getAdminIndexTagById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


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
    Response getPersonHistoryById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
,@QueryParam("recursionDepth") @Min(0)  @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Maximum recursion depth for recursively expanded related people. If omitted, the backend may return the default permitted recursive depth. ")  Integer recursionDepth
,@QueryParam("at")  @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Historical timestamp to resolve. If omitted, the backend may use the latest available version visible to the caller. ")  OffsetDateTime at
);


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
    Response getUserAccessById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
);


    @GET
    @Path("/index/boon-types")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "listAdminIndexBoons", summary = "List boon types", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Boon types",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexBoonResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        })
    })
    Response listAdminIndexBoons();


    @GET
    @Path("/index/categories")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "listAdminIndexCategories", summary = "List category index definitions", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Category index definitions",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexCategoryResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        })
    })
    Response listAdminIndexCategories();


    @GET
    @Path("/index/event-templates")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "listAdminIndexEvents", summary = "List event templates", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Event templates",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexEventResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        })
    })
    Response listAdminIndexEvents();


    @GET
    @Path("/index/info-types")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "listAdminIndexInfos", summary = "List info index definitions", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Info index definitions",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexInfoResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response listAdminIndexInfos();


    @GET
    @Path("/index/languages")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "listAdminIndexLanguages", summary = "List languages", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Languages",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexLanguageResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        })
    })
    Response listAdminIndexLanguages();


    @GET
    @Path("/index/tags")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "listAdminIndexTags", summary = "List tag index definitions", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Tag index definitions",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexTagResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        })
    })
    Response listAdminIndexTags();


    @PUT
    @Path("/index/categories/reorder")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "reorderAdminIndexCategories", summary = "Reorder category index definitions", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Reordered category index definitions",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexCategoryResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        })
    })
    Response reorderAdminIndexCategories(@Valid @NotNull AdminReorderRequest adminReorderRequest
);


    @PUT
    @Path("/index/info-types/reorder")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "reorderAdminIndexInfos", summary = "Reorder info index definitions", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Reordered info index definitions",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexInfoResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        })
    })
    Response reorderAdminIndexInfos(@Valid @NotNull AdminReorderRequest adminReorderRequest
);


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
    Response replaceUserAccessById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
,@Valid @NotNull AdminUserAccessRequest adminUserAccessRequest
);


    @PUT
    @Path("/index/boon-types/{id}")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "updateAdminIndexBoonById", summary = "Update a boon type", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Updated boon type",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexBoonResponse.class))
        })
    })
    Response updateAdminIndexBoonById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
,@Valid @NotNull AdminIndexBoonRequest adminIndexBoonRequest
);


    @PUT
    @Path("/index/categories/{id}")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "updateAdminIndexCategoryById", summary = "Update a category index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Updated category index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexCategoryResponse.class))
        })
    })
    Response updateAdminIndexCategoryById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
,@Valid @NotNull AdminIndexCategoryRequest adminIndexCategoryRequest
);


    @PUT
    @Path("/index/event-templates/{id}")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "updateAdminIndexEventById", summary = "Update an event template", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Updated event template",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexEventResponse.class))
        })
    })
    Response updateAdminIndexEventById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
,@Valid @NotNull AdminIndexEventRequest adminIndexEventRequest
);


    @PUT
    @Path("/index/info-types/{id}")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "updateAdminIndexInfoById", summary = "Update an info index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Updated info index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexInfoResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "400", description = "Invalid request payload",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "403", description = "Authenticated but not authorized",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Info index not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response updateAdminIndexInfoById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
,@Valid @NotNull AdminIndexInfoRequest adminIndexInfoRequest
);


    @PUT
    @Path("/index/languages/{languageId}")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "updateAdminIndexLanguageById", summary = "Update a language", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Updated language",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexLanguageResponse.class))
        })
    })
    Response updateAdminIndexLanguageById(@PathParam("languageId") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Language identifier") String languageId
,@Valid @NotNull AdminIndexLanguageRequest adminIndexLanguageRequest
);


    @PUT
    @Path("/index/tags/{id}")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "updateAdminIndexTagById", summary = "Update a tag index definition", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Admin")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Updated tag index definition",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AdminIndexTagResponse.class))
        })
    })
    Response updateAdminIndexTagById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id
,@Valid @NotNull AdminIndexTagRequest adminIndexTagRequest
);

}
