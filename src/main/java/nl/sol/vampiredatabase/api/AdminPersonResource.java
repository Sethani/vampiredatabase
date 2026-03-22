package nl.sol.vampiredatabase.api;

import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.time.OffsetDateTime;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.person.service.PersonRollbackService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/admin/person")
public class AdminPersonResource {

  private final PersonRollbackService personRollbackService;
  private final AuthService authService;
  private final JsonWebToken jsonWebToken;

  public AdminPersonResource(
      PersonRollbackService personRollbackService,
      AuthService authService,
      JsonWebToken jsonWebToken) {
    this.personRollbackService = personRollbackService;
    this.authService = authService;
    this.jsonWebToken = jsonWebToken;
  }

  @POST
  @Path("/{id}/rollback")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response rollbackPersonTo(@PathParam("id") UUID id, @QueryParam("at") OffsetDateTime at) {
    authService.requireActive(authService.authenticatedUser(jsonWebToken));
    if (at == null) {
      throw new BadRequestException("Rollback timestamp is required");
    }

    personRollbackService.rollbackTo(id, at);
    return Response.noContent().build();
  }
}
