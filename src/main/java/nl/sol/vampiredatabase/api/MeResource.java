package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.generated.api.MeApi;
import nl.sol.vampiredatabase.generated.model.PersonSearchLayoutRequest;
import nl.sol.vampiredatabase.generated.model.PersonWriteRequest;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;
import nl.sol.vampiredatabase.person.service.PersonEditorService;
import nl.sol.vampiredatabase.person.service.RecursivePersonService;
import nl.sol.vampiredatabase.searchlayout.service.PersonSearchLayoutService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

@ApplicationScoped
public class MeResource implements MeApi {

  private final AuthService authService;
  private final JsonWebToken jsonWebToken;
  private final PersonSearchLayoutService personSearchLayoutService;
  private final ApiModelMapper apiModelMapper;
  private final RecursivePersonService recursivePersonService;
  private final PersonEditorService personEditorService;
  private final DSLContext dsl;

  public MeResource(
      AuthService authService,
      JsonWebToken jsonWebToken,
      PersonSearchLayoutService personSearchLayoutService,
      ApiModelMapper apiModelMapper,
      RecursivePersonService recursivePersonService,
      PersonEditorService personEditorService,
      DSLContext dsl) {
    this.authService = authService;
    this.jsonWebToken = jsonWebToken;
    this.personSearchLayoutService = personSearchLayoutService;
    this.apiModelMapper = apiModelMapper;
    this.recursivePersonService = recursivePersonService;
    this.personEditorService = personEditorService;
    this.dsl = dsl;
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
    var actor = authService.authenticatedUser(jsonWebToken);
    return Response.ok(
            personSearchLayoutService.listForUser(actor).stream()
                .map(apiModelMapper::toPersonSearchLayoutResponse)
                .toList())
        .build();
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response createCurrentUserPersonSearchLayout(
      PersonSearchLayoutRequest personSearchLayoutRequest) {
    var actor = authService.authenticatedUser(jsonWebToken);
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toPersonSearchLayoutResponse(
                personSearchLayoutService.create(actor, personSearchLayoutRequest)))
        .build();
  }

  @Authenticated
  @Tag(name = "Me")
  @Override
  public Response getCurrentUserDefaultPersonSearchLayout() {
    try {
      var actor = authService.authenticatedUser(jsonWebToken);
      return Response.ok(
              apiModelMapper.toPersonSearchLayoutResponse(
                  personSearchLayoutService.getDefault(actor)))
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
      var actor = authService.authenticatedUser(jsonWebToken);
      return Response.ok(
              apiModelMapper.toPersonSearchLayoutResponse(
                  personSearchLayoutService.getById(actor, id)))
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
      var actor = authService.authenticatedUser(jsonWebToken);
      return Response.ok(
              apiModelMapper.toPersonSearchLayoutResponse(
                  personSearchLayoutService.update(actor, id, personSearchLayoutRequest)))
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
      personSearchLayoutService.delete(authService.authenticatedUser(jsonWebToken), id);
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
      return Response.ok(
              apiModelMapper.toPerson(
                  recursivePersonService.getCurrent(actor, actor.personEntityId(), 1)))
          .build();
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }

  @Authenticated
  @GET
  @Path("/data-security")
  @Tag(name = "Me")
  public Response getCurrentUserDataSecurity() {
    var actor = authService.activeAuthenticatedUser(jsonWebToken);
    var indexDataSecurity = DSL.table(DSL.name("index_data_security"));
    var userDataSecurity = DSL.table(DSL.name("user_data_security"));
    var id = DSL.field(DSL.name("index_data_security", "id"), UUID.class);
    var name = DSL.field(DSL.name("index_data_security", "name"), String.class);
    var userId = DSL.field(DSL.name("user_data_security", "user_id"), UUID.class);
    var securityId =
        DSL.field(DSL.name("user_data_security", "index_data_security_id"), UUID.class);

    java.util.List<ReferenceOption> options =
        dsl.select(id, name)
            .from(indexDataSecurity)
            .join(userDataSecurity)
            .on(securityId.eq(id))
            .and(userId.eq(actor.id()))
            .orderBy(name.asc())
            .fetch(record -> apiModelMapper.toReferenceOption(record.get(id), record.get(name)));
    return Response.ok(options).build();
  }

  @Authenticated
  @PUT
  @Path("/person")
  @Tag(name = "Me")
  public Response replaceCurrentUserPerson(PersonWriteRequest request) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      UUID entityId = personEditorService.updateOwnProfileInfos(actor, request);
      return Response.ok(
              apiModelMapper.toPerson(recursivePersonService.getCurrent(actor, entityId, 1)))
          .build();
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }
}
