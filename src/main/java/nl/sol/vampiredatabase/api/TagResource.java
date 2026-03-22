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
import nl.sol.vampiredatabase.tag.service.TagService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/tag")
@Produces(MediaType.APPLICATION_JSON)
public class TagResource {

  private final AuthService authService;
  private final TagService tagService;
  private final JsonWebToken jsonWebToken;

  public TagResource(AuthService authService, TagService tagService, JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.tagService = tagService;
    this.jsonWebToken = jsonWebToken;
  }

  @DELETE
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Person")
  public Response deleteTag(@PathParam("id") UUID id) {
    try {
      tagService.delete(authService.activeAuthenticatedUser(jsonWebToken), id);
      return Response.noContent().build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }
}
