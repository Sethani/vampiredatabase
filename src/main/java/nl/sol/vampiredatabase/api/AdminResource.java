package nl.sol.vampiredatabase.api;

import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.OffsetDateTime;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.api.model.AdminPasswordResetRequest;
import nl.sol.vampiredatabase.api.model.AdminPasswordResetResponse;
import nl.sol.vampiredatabase.auth.service.AuthConfig;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.auth.service.UserService;
import nl.sol.vampiredatabase.generated.model.AdminUserAccessRequest;
import nl.sol.vampiredatabase.person.service.EnrichedPersonService;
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
  private final EnrichedPersonService enrichedPersonService;
  private final JsonWebToken jsonWebToken;

  public AdminResource(
      AuthConfig authConfig,
      ApiModelMapper apiModelMapper,
      AuthService authService,
      UserService userService,
      EnrichedPersonService enrichedPersonService,
      JsonWebToken jsonWebToken) {
    this.authConfig = authConfig;
    this.apiModelMapper = apiModelMapper;
    this.authService = authService;
    this.userService = userService;
    this.enrichedPersonService = enrichedPersonService;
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
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      OffsetDateTime snapshot = at == null ? OffsetDateTime.now() : at;
      return Response.ok(
              apiModelMapper.toHistoricalPerson(
                  enrichedPersonService.getVersionAt(actor, id, snapshot)))
          .build();
    } catch (NoSuchElementException exception) {
      return Response.status(Response.Status.NOT_FOUND)
          .entity(java.util.Map.of("message", exception.getMessage()))
          .build();
    } catch (SecurityException exception) {
      return Response.status(Response.Status.FORBIDDEN)
          .entity(java.util.Map.of("message", exception.getMessage()))
          .build();
    }
  }

  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  @GET
  @Path("/users")
  public Response listUsers() {
    authService.requireActive(authService.authenticatedUser(jsonWebToken));
    return Response.ok(userService.listAll().stream().map(apiModelMapper::toUserResponse).toList())
        .build();
  }

  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  @GET
  @Path("/users/{id}/access")
  public Response getUserAccessById(@PathParam("id") UUID id) {
    authService.requireActive(authService.authenticatedUser(jsonWebToken));
    return Response.ok(apiModelMapper.toAdminUserAccessResponse(userService.getAdminAccess(id)))
        .build();
  }

  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  @PUT
  @Path("/users/{id}/access")
  public Response replaceUserAccessById(
      @PathParam("id") UUID id, AdminUserAccessRequest adminUserAccessRequest) {
    var actor = authService.authenticatedUser(jsonWebToken);
    authService.requireActive(actor);
    return Response.ok(
            apiModelMapper.toAdminUserAccessResponse(
                userService.updateAdminAccess(actor, id, adminUserAccessRequest)))
        .build();
  }

  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  @POST
  @Path("/users/{id}/password-reset")
  public Response resetUserPassword(
      @PathParam("id") UUID id, AdminPasswordResetRequest adminPasswordResetRequest) {
    try {
      var result =
          userService.resetPassword(
              authService.authenticatedUser(jsonWebToken), id, adminPasswordResetRequest);
      return Response.ok(
              new AdminPasswordResetResponse(
                  result.temporaryPassword(),
                  apiModelMapper.toUserResponse(result.user()),
                  result.revokedRefreshTokenCount()))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }
}
