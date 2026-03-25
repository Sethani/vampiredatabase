package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.core.Response;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.generated.api.MeApi;
import nl.sol.vampiredatabase.generated.model.PersonWriteRequest;
import nl.sol.vampiredatabase.generated.model.PersonSearchLayoutRequest;
import nl.sol.vampiredatabase.person.service.PersonEditorService;
import nl.sol.vampiredatabase.person.service.RecursivePersonService;
import nl.sol.vampiredatabase.searchlayout.service.PersonSearchLayoutService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
public class MeResource implements MeApi {

  private final AuthService authService;
  private final JsonWebToken jsonWebToken;
  private final PersonSearchLayoutService personSearchLayoutService;
  private final ApiModelMapper apiModelMapper;
  private final RecursivePersonService recursivePersonService;
  private final PersonEditorService personEditorService;

  public MeResource(
      AuthService authService,
      JsonWebToken jsonWebToken,
      PersonSearchLayoutService personSearchLayoutService,
      ApiModelMapper apiModelMapper,
      RecursivePersonService recursivePersonService,
      PersonEditorService personEditorService) {
    this.authService = authService;
    this.jsonWebToken = jsonWebToken;
    this.personSearchLayoutService = personSearchLayoutService;
    this.apiModelMapper = apiModelMapper;
    this.recursivePersonService = recursivePersonService;
    this.personEditorService = personEditorService;
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response getCurrentUser() {
    return Response.ok(authService.currentUser(jsonWebToken)).build();
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response listCurrentUserPersonSearchLayouts() {
    return Response.ok(
            personSearchLayoutService.listForUser(authService.authenticatedUser(jsonWebToken).id()).stream()
                .map(apiModelMapper::toPersonSearchLayoutResponse)
                .toList())
        .build();
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response createCurrentUserPersonSearchLayout(
      PersonSearchLayoutRequest personSearchLayoutRequest) {
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toPersonSearchLayoutResponse(
                personSearchLayoutService.create(
                    authService.authenticatedUser(jsonWebToken).id(), personSearchLayoutRequest)))
        .build();
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response getCurrentUserDefaultPersonSearchLayout() {
    try {
      return Response.ok(
              apiModelMapper.toPersonSearchLayoutResponse(
                  personSearchLayoutService.getDefault(
                      authService.authenticatedUser(jsonWebToken).id())))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response getCurrentUserPersonSearchLayoutById(UUID id) {
    try {
      return Response.ok(
              apiModelMapper.toPersonSearchLayoutResponse(
                  personSearchLayoutService.getById(
                      authService.authenticatedUser(jsonWebToken).id(), id)))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response replaceCurrentUserPersonSearchLayout(
      UUID id, PersonSearchLayoutRequest personSearchLayoutRequest) {
    try {
      return Response.ok(
              apiModelMapper.toPersonSearchLayoutResponse(
                  personSearchLayoutService.update(
                      authService.authenticatedUser(jsonWebToken).id(),
                      id,
                      personSearchLayoutRequest)))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response deleteCurrentUserPersonSearchLayout(UUID id) {
    try {
      personSearchLayoutService.delete(authService.authenticatedUser(jsonWebToken).id(), id);
      return Response.noContent().build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }

  @Authenticated
  @GET
  @Path("/person")
  @Tag(name = "Me")
  public Response getCurrentUserPerson() {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      if (actor.personEntityId() == null) {
        throw new NotFoundException("No linked person");
      }
      return Response.ok(apiModelMapper.toPerson(recursivePersonService.getCurrent(actor, actor.personEntityId(), 1)))
          .build();
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }

  @Authenticated
  @PUT
  @Path("/person")
  @Tag(name = "Me")
  public Response replaceCurrentUserPerson(PersonWriteRequest request) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      UUID entityId = personEditorService.updateOwnProfileInfos(actor, request);
      return Response.ok(apiModelMapper.toPerson(recursivePersonService.getCurrent(actor, entityId, 1))).build();
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }
}
