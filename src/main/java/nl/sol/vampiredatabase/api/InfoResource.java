package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.info.service.InfoService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/info")
@Produces(MediaType.APPLICATION_JSON)
public class InfoResource {

  private final AuthService authService;
  private final InfoService infoService;
  private final JsonWebToken jsonWebToken;

  public InfoResource(AuthService authService, InfoService infoService, JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.infoService = infoService;
    this.jsonWebToken = jsonWebToken;
  }

  @DELETE
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Person")
  public Response deleteInfo(@PathParam("id") UUID id) {
    try {
      infoService.delete(authService.activeAuthenticatedUser(jsonWebToken), id);
      return Response.noContent().build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }
}
