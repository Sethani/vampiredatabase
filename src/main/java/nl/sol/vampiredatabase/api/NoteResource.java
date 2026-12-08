package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.Valid;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.note.model.NoteWriteRequest;
import nl.sol.vampiredatabase.note.service.NoteService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/note")
@Produces(MediaType.APPLICATION_JSON)
public class NoteResource {

  private final AuthService authService;
  private final NoteService noteService;
  private final JsonWebToken jsonWebToken;

  public NoteResource(AuthService authService, NoteService noteService, JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.noteService = noteService;
    this.jsonWebToken = jsonWebToken;
  }

  @POST
  @Authenticated
  @Tag(name = "Note")
  public Response createNote(@Valid NoteWriteRequest request) {
    try {
      return Response.ok(
              noteService.create(authService.activeAuthenticatedUser(jsonWebToken), request))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @GET
  @Path("/target/{itemType}/{itemId}")
  @Authenticated
  @Tag(name = "Note")
  public Response listNotesForTarget(
      @PathParam("itemType") String itemType, @PathParam("itemId") UUID itemId) {
    try {
      return Response.ok(
              noteService.getCurrentForTarget(
                  authService.activeAuthenticatedUser(jsonWebToken), itemType, itemId))
          .build();
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @PUT
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Note")
  public Response updateNote(@PathParam("id") UUID id, @Valid NoteWriteRequest request) {
    try {
      return Response.ok(
              noteService.update(authService.activeAuthenticatedUser(jsonWebToken), id, request))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @DELETE
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Note")
  public Response deleteNote(@PathParam("id") UUID id) {
    try {
      noteService.delete(authService.activeAuthenticatedUser(jsonWebToken), id);
      return Response.noContent().build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }
}
