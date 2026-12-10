package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;
import nl.sol.vampiredatabase.indexboon.service.IndexBoonService;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategoryReference;
import nl.sol.vampiredatabase.indexcategory.service.IndexCategoryService;
import nl.sol.vampiredatabase.indexevent.service.IndexEventService;
import nl.sol.vampiredatabase.indexinfo.service.IndexInfoService;
import nl.sol.vampiredatabase.indexlanguage.service.IndexLanguageService;
import nl.sol.vampiredatabase.indextag.model.EditableTagDefinitionReference;
import nl.sol.vampiredatabase.indextag.model.IndexTagDetails;
import nl.sol.vampiredatabase.indextag.model.IndexTagNoteReference;
import nl.sol.vampiredatabase.indextag.service.IndexTagService;
import nl.sol.vampiredatabase.note.service.NoteService;
import nl.sol.vampiredatabase.person.service.PersonReferenceService;
import nl.sol.vampiredatabase.siteelements.service.SiteTranslationService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

@ApplicationScoped
@Path("/api/references")
@Produces(MediaType.APPLICATION_JSON)
public class ReferencesResource {

  private final AuthService authService;
  private final IndexCategoryService indexCategoryService;
  private final IndexInfoService indexInfoService;
  private final IndexBoonService indexBoonService;
  private final IndexEventService indexEventService;
  private final IndexLanguageService indexLanguageService;
  private final IndexTagService indexTagService;
  private final NoteService noteService;
  private final PersonReferenceService personReferenceService;
  private final SiteTranslationService siteTranslationService;
  private final ApiModelMapper apiModelMapper;
  private final DSLContext dsl;
  private final JsonWebToken jsonWebToken;

  public ReferencesResource(
      DSLContext dsl,
      AuthService authService,
      IndexCategoryService indexCategoryService,
      IndexInfoService indexInfoService,
      IndexBoonService indexBoonService,
      IndexEventService indexEventService,
      IndexLanguageService indexLanguageService,
      IndexTagService indexTagService,
      NoteService noteService,
      PersonReferenceService personReferenceService,
      SiteTranslationService siteTranslationService,
      ApiModelMapper apiModelMapper,
      JsonWebToken jsonWebToken) {
    this.dsl = dsl;
    this.authService = authService;
    this.indexCategoryService = indexCategoryService;
    this.indexInfoService = indexInfoService;
    this.indexBoonService = indexBoonService;
    this.indexEventService = indexEventService;
    this.indexLanguageService = indexLanguageService;
    this.indexTagService = indexTagService;
    this.noteService = noteService;
    this.personReferenceService = personReferenceService;
    this.siteTranslationService = siteTranslationService;
    this.apiModelMapper = apiModelMapper;
    this.jsonWebToken = jsonWebToken;
  }

  @GET
  @Path("/info-types")
  @Authenticated
  @Tag(name = "References")
  public Response getInfoTypes() {
    List<ReferenceOption> options =
        indexInfoService
            .listVisibleEditableReferences(authService.activeAuthenticatedUser(jsonWebToken))
            .stream()
            .map(
                indexInfo ->
                    apiModelMapper.toReferenceOption(indexInfo.id(), indexInfo.displayName()))
            .toList();

    return Response.ok(options).build();
  }

  @GET
  @Path("/search/info-types")
  @Authenticated
  @Tag(name = "References")
  public Response getSearchInfoTypes() {
    List<ReferenceOption> options =
        indexInfoService
            .listVisibleReferences(authService.activeAuthenticatedUser(jsonWebToken))
            .stream()
            .map(
                indexInfo ->
                    apiModelMapper.toReferenceOption(indexInfo.id(), indexInfo.displayName()))
            .toList();

    return Response.ok(options).build();
  }

  @GET
  @Path("/categories")
  @Authenticated
  @Tag(name = "References")
  public Response getCategories() {
    List<IndexCategoryReference> options =
        indexCategoryService.listVisibleReferences(
            authService.activeAuthenticatedUser(jsonWebToken));

    return Response.ok(options).build();
  }

  @GET
  @Path("/categories/{id}/tags")
  @Authenticated
  @Tag(name = "References")
  public Response getCategoryTags(@PathParam("id") UUID id) {
    try {
      indexCategoryService.getVisibleById(authService.activeAuthenticatedUser(jsonWebToken), id);
      List<ReferenceOption> options =
          indexTagService
              .listVisibleReferencesByCategory(
                  authService.activeAuthenticatedUser(jsonWebToken), id)
              .stream()
              .map(tag -> apiModelMapper.toReferenceOption(tag.id(), tag.displayName()))
              .toList();
      return Response.ok(options).build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }

  @GET
  @Path("/tags/{id}")
  @Authenticated
  @Tag(name = "References")
  public Response getTag(@PathParam("id") UUID id) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      var tag = indexTagService.getVisibleReferenceById(actor, id);
      List<IndexTagNoteReference> notes =
          noteService.getCurrentForTarget(actor, "index_tag", id).stream()
              .map(
                  note ->
                      new IndexTagNoteReference(
                          note.entityId(), note.value(), note.privacyInd(), note.lastEdit()))
              .toList();

      return Response.ok(new IndexTagDetails(tag.id(), tag.displayName(), notes)).build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    }
  }

  @GET
  @Path("/people")
  @Authenticated
  @Tag(name = "References")
  public Response getPeople(
      @jakarta.ws.rs.QueryParam("query") String query,
      @jakarta.ws.rs.QueryParam("limit") Integer limit) {
    var actor = authService.activeAuthenticatedUser(jsonWebToken);
    return Response.ok(personReferenceService.searchVisible(actor, query, limit)).build();
  }

  @GET
  @Path("/tag-definitions")
  @Authenticated
  @Tag(name = "References")
  public Response getTagDefinitions() {
    var actor = authService.activeAuthenticatedUser(jsonWebToken);
    List<EditableTagDefinitionReference> options =
        indexTagService.listVisible(actor).stream()
            .map(
                tag -> {
                  String displayName =
                      indexTagService.getVisibleReferenceById(actor, tag.id()).displayName();
                  return new EditableTagDefinitionReference(
                      tag.id(),
                      displayName,
                      tag.badgeFilename(),
                      tag.parentTagId(),
                      tag.relatedIndexTagId(),
                      tag.relatedCategoryId(),
                      tag.categoryId());
                })
            .toList();
    return Response.ok(options).build();
  }

  @GET
  @Path("/languages")
  @Authenticated
  @Tag(name = "References")
  public Response getLanguages() {
    authService.activeAuthenticatedUser(jsonWebToken);
    var options =
        indexLanguageService.listAll().stream()
            .map(language -> apiModelMapper.toLanguageOption(language.id(), language.name()))
            .toList();

    return Response.ok(options).build();
  }

  @GET
  @Path("/boon-types")
  @Authenticated
  @Tag(name = "References")
  public Response getBoonTypes() {
    var actor = authService.activeAuthenticatedUser(jsonWebToken);
    List<ReferenceOption> options =
        indexBoonService.listReferences(getChosenLanguage(actor, null)).stream()
            .map(
                indexBoon ->
                    apiModelMapper.toReferenceOption(indexBoon.id(), indexBoon.displayName()))
            .toList();

    return Response.ok(options).build();
  }

  @GET
  @Path("/domain-tags")
  @Authenticated
  @Tag(name = "References")
  public Response getDomainTags() {
    authService.activeAuthenticatedUser(jsonWebToken);
    var domainCategory = indexCategoryService.getByName("domain");
    List<ReferenceOption> options =
        indexTagService.listAll().stream()
            .filter(tag -> domainCategory.id().equals(tag.categoryId()))
            .sorted(
                java.util.Comparator.comparing(
                        nl.sol.vampiredatabase.indextag.model.IndexTagDefinition::viewOrder)
                    .thenComparing(nl.sol.vampiredatabase.indextag.model.IndexTagDefinition::name))
            .map(tag -> apiModelMapper.toReferenceOption(tag.id(), tag.name()))
            .toList();
    return Response.ok(options).build();
  }

  @GET
  @Path("/event-templates")
  @Authenticated
  @Tag(name = "References")
  public Response getEventTemplates() {
    authService.activeAuthenticatedUser(jsonWebToken);
    List<ReferenceOption> options =
        indexEventService.listReferences().stream()
            .map(
                indexEvent ->
                    apiModelMapper.toReferenceOption(indexEvent.id(), indexEvent.displayName()))
            .toList();

    return Response.ok(options).build();
  }

  @GET
  @Path("/data-security")
  @Authenticated
  @Tag(name = "References")
  public Response getDataSecurityOptions() {
    AuthenticatedUser actor = authService.activeAuthenticatedUser(jsonWebToken);
    boolean privileged = actor.permissions().contains("Owner");
    var indexDataSecurity = DSL.table(DSL.name("index_data_security"));
    var userDataSecurity = DSL.table(DSL.name("user_data_security"));
    var id = DSL.field(DSL.name("index_data_security", "id"), UUID.class);
    var name = DSL.field(DSL.name("index_data_security", "name"), String.class);
    var userId = DSL.field(DSL.name("user_data_security", "user_id"), UUID.class);
    var securityId =
        DSL.field(DSL.name("user_data_security", "index_data_security_id"), UUID.class);

    List<ReferenceOption> options =
        (privileged
                ? dsl.select(id, name).from(indexDataSecurity).orderBy(name.asc())
                : dsl.select(id, name)
                    .from(indexDataSecurity)
                    .join(userDataSecurity)
                    .on(securityId.eq(id))
                    .and(userId.eq(actor.id()))
                    .orderBy(name.asc()))
            .fetch(record -> apiModelMapper.toReferenceOption(record.get(id), record.get(name)));
    return Response.ok(options).build();
  }

  @GET
  @Path("/permissions")
  @Authenticated
  @Tag(name = "References")
  public Response getPermissionOptions() {
    AuthenticatedUser actor = authService.activeAuthenticatedUser(jsonWebToken);
    if (!actor.permissions().contains("Admin")) {
      throw new ForbiddenException("Admin permission required");
    }

    var indexUserPermission = DSL.table(DSL.name("index_user_permission"));
    var id = DSL.field(DSL.name("index_user_permission", "id"), UUID.class);
    var name = DSL.field(DSL.name("index_user_permission", "name"), String.class);

    List<ReferenceOption> options =
        dsl.select(id, name)
            .from(indexUserPermission)
            .orderBy(name.asc())
            .fetch(record -> apiModelMapper.toReferenceOption(record.get(id), record.get(name)));
    return Response.ok(options).build();
  }

  @GET
  @Path("/site-elements/translation")
  @Tag(name = "References")
  public Response getTranslation(
      @jakarta.ws.rs.QueryParam("page") String page,
      @jakarta.ws.rs.QueryParam("translationKey") String translationKey,
      @jakarta.ws.rs.QueryParam("language") String language) {
    var actor = authService.optionalActiveAuthenticatedUser(jsonWebToken).orElse(null);
    return Response.ok(
            siteTranslationService.getTranslation(
                page, translationKey, getChosenLanguage(actor, language)))
        .build();
  }

  @GET
  @Path("/site-elements/translations/{page}")
  @Tag(name = "References")
  public Response getPageTranslation(
      @PathParam("page") String page, @jakarta.ws.rs.QueryParam("language") String language) {
    var actor = authService.optionalActiveAuthenticatedUser(jsonWebToken).orElse(null);
    return Response.ok(
            siteTranslationService.getTranslationsForPage(page, getChosenLanguage(actor, language)))
        .build();
  }

  private String getChosenLanguage(AuthenticatedUser actor, String language) {
    if (language != null && !language.isBlank()) {
      return language;
    }
    if (actor != null && actor.languageId() != null && !actor.languageId().isBlank()) {
      return actor.languageId();
    }
    return "EN";
  }
}
