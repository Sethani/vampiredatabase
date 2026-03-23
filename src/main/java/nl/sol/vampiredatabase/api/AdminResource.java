package nl.sol.vampiredatabase.api;

import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.OffsetDateTime;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.service.AuthConfig;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.auth.service.UserService;
import nl.sol.vampiredatabase.generated.model.AdminUserAccessRequest;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/admin")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AdminResource {

  private final AuthConfig authConfig;
  private final ApiModelMapper apiModelMapper;
  private final AuthService authService;
  private final UserService userService;
  private final JsonWebToken jsonWebToken;

  public AdminResource(
      AuthConfig authConfig,
      ApiModelMapper apiModelMapper,
      AuthService authService,
      UserService userService,
      JsonWebToken jsonWebToken) {
    this.authConfig = authConfig;
    this.apiModelMapper = apiModelMapper;
    this.authService = authService;
    this.userService = userService;
    this.jsonWebToken = jsonWebToken;
  }

  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  @GET
  @Path("/ping")
  public Response adminPing() {
    authService.requireActive(authService.authenticatedUser(jsonWebToken));
    return Response.ok(
            apiModelMapper.toAdminPingResponse(
                java.util.Map.of(
                    "message", "admin endpoint reachable", "requiredRole", authConfig.adminRole())))
        .build();
  }

  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  @GET
  @Path("/person/{id}/history")
  public Response getPersonHistoryById(
      @PathParam("id") UUID id,
      @QueryParam("recursionDepth") Integer recursionDepth,
      @QueryParam("at") OffsetDateTime at) {
    authService.requireActive(authService.authenticatedUser(jsonWebToken));
    return Response.status(Response.Status.NOT_IMPLEMENTED).build();
  }

  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  @GET
  @Path("/users/{id}/access")
  public Response getUserAccessById(@PathParam("id") UUID id) {
    authService.requireActive(authService.authenticatedUser(jsonWebToken));
    return Response.ok(apiModelMapper.toAdminUserAccessResponse(userService.getAdminAccess(id))).build();
  }

  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  @PUT
  @Path("/users/{id}/access")
  public Response replaceUserAccessById(
      @PathParam("id") UUID id, AdminUserAccessRequest adminUserAccessRequest) {
    authService.requireActive(authService.authenticatedUser(jsonWebToken));
    return Response.ok(
            apiModelMapper.toAdminUserAccessResponse(
                userService.updateAdminAccess(id, adminUserAccessRequest)))
        .build();
  }
}
