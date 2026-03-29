package nl.sol.vampiredatabase.generated.api;

import nl.sol.vampiredatabase.generated.model.AuthResponse;
import nl.sol.vampiredatabase.generated.model.ErrorResponse;
import nl.sol.vampiredatabase.generated.model.LoginRequest;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;




import java.io.InputStream;
import java.util.Map;
import java.util.List;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

@org.eclipse.microprofile.openapi.annotations.OpenAPIDefinition(
   info = @org.eclipse.microprofile.openapi.annotations.info.Info(
        title = "Auth", version="1.0.0-dev", description="Authentication and refresh-token lifecycle."
   ),
   tags = @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Auth", description="Authentication and refresh-token lifecycle.")
)
@org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Auth", description="Authentication and refresh-token lifecycle.")
@org.eclipse.microprofile.openapi.annotations.security.SecuritySchemes(value = {
    @org.eclipse.microprofile.openapi.annotations.security.SecurityScheme(
        securitySchemeName = "bearerAuth",
        type = org.eclipse.microprofile.openapi.annotations.enums.SecuritySchemeType.HTTP,
        description = "",
        scheme = "bearer", bearerFormat = "JWT"
    )
})
@Path("/api/auth")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T22:44:16.666996200+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public interface AuthApi {

    @POST
    @Path("/login")
    @Consumes({ "application/json" })
    @Produces({ "application/json" })
    
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "login", summary = "Exchange credentials for an access token and refresh-token cookie", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Auth")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Login succeeded",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AuthResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Invalid credentials",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response login(@Valid @NotNull LoginRequest loginRequest);

    @POST
    @Path("/logout")
    
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "logout", summary = "Revoke the current refresh token and clear the cookie", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Auth")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "204", description = "Logout completed",  content = {
            
        })
    })
    Response logout();

    @POST
    @Path("/refresh")
    @Produces({ "application/json" })
    
    @org.eclipse.microprofile.openapi.annotations.Operation(operationId = "refresh", summary = "Rotate the refresh token and return a new access token", description = "")
    @org.eclipse.microprofile.openapi.annotations.tags.Tag(name="Auth")
    @org.eclipse.microprofile.openapi.annotations.responses.APIResponses(value = { 
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "200", description = "Refresh succeeded",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = AuthResponse.class))
        }),
        @org.eclipse.microprofile.openapi.annotations.responses.APIResponse(responseCode = "401", description = "Missing or invalid refresh token",  content = { 
               @org.eclipse.microprofile.openapi.annotations.media.Content(mediaType = "application/json", schema = @org.eclipse.microprofile.openapi.annotations.media.Schema(implementation = ErrorResponse.class))
        })
    })
    Response refresh();
}
