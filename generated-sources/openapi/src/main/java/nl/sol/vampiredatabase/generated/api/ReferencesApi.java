package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.CategoryReferenceOption;
import nl.sol.vampiredatabase.generated.model.ErrorResponse;
import nl.sol.vampiredatabase.generated.model.LanguageOption;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;
import nl.sol.vampiredatabase.generated.model.ReferenceTagDetails;
import nl.sol.vampiredatabase.generated.model.SiteElementTranslationResponse;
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
@Path("/api")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-26T11:33:53.463071900+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public interface ReferencesApi {

    @GET
    @Path("/references/categories")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getCategories", summary = "Get all visible categories for dropdowns and other frontend controls", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "List of visible categories",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = CategoryReferenceOption.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getCategories();

    @GET
    @Path("/references/categories/{id}/tags")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getCategoryTags", summary = "Get all visible tag indexes inside one visible category", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "List of visible tag indexes in the category",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ReferenceOption.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Category not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getCategoryTags(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id);

    @GET
    @Path("/references/info-types")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getInfoTypes", summary = "Get all visible info types for dropdowns and other frontend controls", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "List of visible info types",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = LanguageOption.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getInfoTypes();

    @GET
    @Path("/references/languages")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getLanguages", summary = "Get all languages for profile preferences", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "List of languages",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ReferenceOption.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getLanguages();

    @GET
    @Path("/site-elements/translations/{page}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getPageTranslations", summary = "Get translated site elements for a page", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Translated site elements",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = SiteElementTranslationResponse.class, type = org.eclipse.microprofile.openapi.annotations.enums.SchemaType.ARRAY ))
        })
    })
    Response getPageTranslations(@PathParam("page") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Page to get translation tokens for") String page,@QueryParam("language")  @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Optional language override")  String language);

    @GET
    @Path("/site-elements/translation")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getSiteElementTranslation", summary = "Get a translated site element text", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Translated site element",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = SiteElementTranslationResponse.class))
        })
    })
    Response getSiteElementTranslation(@QueryParam("page") @NotNull   String page,@QueryParam("translationKey") @NotNull   String translationKey,@QueryParam("language")   String language);

    @GET
    @Path("/references/tags/{id}")
    @Produces({ "application/json" })
    @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirements(value = {
             @org.eclipse.microprofile.openapi.annotations.security.SecurityRequirement(name = "bearerAuth")
    })
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "getTagReferenceById", summary = "Get one visible tag reference with its current notes", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="References")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Tag reference details",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ReferenceTagDetails.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid access token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "404", description = "Tag not found",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response getTagReferenceById(@PathParam("id") @org.eclipse.microprofile.openapi.annotations.parameters.Parameter(description="Object identifier") UUID id);
}
