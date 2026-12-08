package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.generated.model.PersonWriteRequest;
import nl.sol.vampiredatabase.person.model.PersonView;
import nl.sol.vampiredatabase.person.service.PersonEditorService;
import nl.sol.vampiredatabase.person.service.RecursivePersonService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/person")
@Produces(MediaType.APPLICATION_JSON)
public class PersonResource {

  private final AuthService authService;
  private final RecursivePersonService recursivePersonService;
  private final PersonEditorService personEditorService;
  private final ApiModelMapper apiModelMapper;
  private final JsonWebToken jsonWebToken;

  public PersonResource(
      AuthService authService,
      RecursivePersonService recursivePersonService,
      PersonEditorService personEditorService,
      ApiModelMapper apiModelMapper,
      JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.recursivePersonService = recursivePersonService;
    this.personEditorService = personEditorService;
    this.apiModelMapper = apiModelMapper;
    this.jsonWebToken = jsonWebToken;
  }

  @jakarta.ws.rs.POST
  @Authenticated
  @Tag(name = "Person")
  public Response createPerson(PersonWriteRequest request, @Context UriInfo uriInfo) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      UUID entityId = personEditorService.create(actor, request);
      PersonView person = recursivePersonService.getCurrent(actor, entityId, 1);
      return Response.created(uriInfo.getAbsolutePathBuilder().path(entityId.toString()).build())
          .entity(apiModelMapper.toPerson(person))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(java.util.Map.of("message", exception.getMessage()))
          .build();
    }
  }

  @jakarta.ws.rs.GET
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Person")
  public Response getPersonById(
      @PathParam("id") UUID id, @QueryParam("recursionDepth") Integer recursionDepth) {
    try {
      int level = recursionDepth == null ? 1 : Math.max(recursionDepth, 0);
      PersonView person =
          recursivePersonService.getCurrent(
              authService.activeAuthenticatedUser(jsonWebToken), id, level);
      return Response.ok(apiModelMapper.toPerson(person)).build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @jakarta.ws.rs.PUT
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Person")
  public Response replacePerson(
      @PathParam("id") UUID id,
      PersonWriteRequest request,
      @QueryParam("recursionDepth") Integer recursionDepth) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      int level = recursionDepth == null ? 1 : Math.max(recursionDepth, 0);
      UUID entityId = personEditorService.update(actor, id, request);
      PersonView person = recursivePersonService.getCurrent(actor, entityId, level);
      return Response.ok(apiModelMapper.toPerson(person)).build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      return Response.status(Response.Status.BAD_REQUEST)
          .entity(java.util.Map.of("message", exception.getMessage()))
          .build();
    }
  }

  @jakarta.ws.rs.DELETE
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Person")
  public Response deletePerson(@PathParam("id") UUID id) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      personEditorService.remove(actor, id);
      return Response.noContent().build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }
}
