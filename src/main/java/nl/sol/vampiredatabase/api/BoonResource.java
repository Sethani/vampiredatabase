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
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.OffsetDateTime;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import nl.sol.vampiredatabase.boon.service.BoonService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/boon")
@Produces(MediaType.APPLICATION_JSON)
public class BoonResource {

  private final AuthService authService;
  private final BoonService boonService;
  private final JsonWebToken jsonWebToken;

  public BoonResource(AuthService authService, BoonService boonService, JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.boonService = boonService;
    this.jsonWebToken = jsonWebToken;
  }

  @GET
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Boon")
  public Response getBoon(@PathParam("id") UUID id, @QueryParam("at") OffsetDateTime at) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      return Response.ok(
              at == null ? boonService.getById(actor, id) : boonService.getByIdAt(actor, id, at))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @GET
  @Authenticated
  @Tag(name = "Boon")
  public Response listVisibleBoons(
      @QueryParam("page") Integer page,
      @QueryParam("size") Integer size,
      @QueryParam("sort") String sort) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      if (page != null || size != null) {
        return Response.ok(
                boonService.listVisiblePage(
                    actor, page == null ? 0 : page, size == null ? 25 : size, sort))
            .build();
      }
      return Response.ok(boonService.listVisible(actor, sort)).build();
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    } catch (BadRequestException exception) {
      throw exception;
    }
  }

  @GET
  @Path("/{id}/history")
  @Authenticated
  @Tag(name = "Boon")
  public Response getBoonHistory(
      @PathParam("id") UUID id,
      @QueryParam("from") OffsetDateTime from,
      @QueryParam("until") OffsetDateTime until) {
    OffsetDateTime effectiveUntil = until == null ? OffsetDateTime.now() : until;
    OffsetDateTime effectiveFrom = from == null ? effectiveUntil.minusYears(50) : from;
    return Response.ok(
            boonService.listVersionsBetweenEnriched(
                authService.activeAuthenticatedUser(jsonWebToken),
                id,
                effectiveFrom,
                effectiveUntil))
        .build();
  }

  @GET
  @Path("/person/{personId}")
  @Authenticated
  @Tag(name = "Boon")
  public Response listBoonsForPerson(@PathParam("personId") UUID personId) {
    return Response.ok(
            boonService.listByPerson(authService.activeAuthenticatedUser(jsonWebToken), personId))
        .build();
  }

  @POST
  @Authenticated
  @Tag(name = "Boon")
  public Response createBoon(@Valid BoonWriteRequest request) {
    try {
      return Response.ok(
              boonService.createEnriched(
                  authService.activeAuthenticatedUser(jsonWebToken), request))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @PUT
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Boon")
  public Response updateBoon(@PathParam("id") UUID id, @Valid BoonWriteRequest request) {
    try {
      return Response.ok(
              boonService.updateEnriched(
                  authService.activeAuthenticatedUser(jsonWebToken), id, request))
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
  @Tag(name = "Boon")
  public Response deleteBoon(@PathParam("id") UUID id) {
    try {
      boonService.delete(authService.activeAuthenticatedUser(jsonWebToken), id);
      return Response.noContent().build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }
}
