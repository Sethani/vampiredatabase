package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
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
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.indexboon.service.IndexBoonService;
import nl.sol.vampiredatabase.indexcategory.service.IndexCategoryService;
import nl.sol.vampiredatabase.indexinfo.service.IndexInfoService;
import nl.sol.vampiredatabase.indexlanguage.service.IndexLanguageService;
import nl.sol.vampiredatabase.indextag.model.EditableTagDefinitionReference;
import nl.sol.vampiredatabase.indextag.model.IndexTagDetails;
import nl.sol.vampiredatabase.indextag.model.IndexTagNoteReference;
import nl.sol.vampiredatabase.indextag.service.IndexTagService;
import nl.sol.vampiredatabase.note.service.NoteService;
import nl.sol.vampiredatabase.person.service.PersonReferenceService;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/references")
@Produces(MediaType.APPLICATION_JSON)
public class ReferencesResource {

  private final AuthService authService;
  private final IndexCategoryService indexCategoryService;
  private final IndexInfoService indexInfoService;
  private final IndexBoonService indexBoonService;
  private final IndexLanguageService indexLanguageService;
  private final IndexTagService indexTagService;
  private final NoteService noteService;
  private final PersonReferenceService personReferenceService;
  private final ApiModelMapper apiModelMapper;
  private final JsonWebToken jsonWebToken;

  public ReferencesResource(
      AuthService authService,
      IndexCategoryService indexCategoryService,
      IndexInfoService indexInfoService,
      IndexBoonService indexBoonService,
      IndexLanguageService indexLanguageService,
      IndexTagService indexTagService,
      NoteService noteService,
      PersonReferenceService personReferenceService,
      ApiModelMapper apiModelMapper,
      JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.indexCategoryService = indexCategoryService;
    this.indexInfoService = indexInfoService;
    this.indexBoonService = indexBoonService;
    this.indexLanguageService = indexLanguageService;
    this.indexTagService = indexTagService;
    this.noteService = noteService;
    this.personReferenceService = personReferenceService;
    this.apiModelMapper = apiModelMapper;
    this.jsonWebToken = jsonWebToken;
  }

  @GET
  @Path("/info-types")
  @Authenticated
  @Tag(name = "References")
  public Response getInfoTypes() {
    List<ReferenceOption> options =
        indexInfoService.listVisibleReferences(authService.activeAuthenticatedUser(jsonWebToken)).stream()
            .map(indexInfo -> apiModelMapper.toReferenceOption(indexInfo.id(), indexInfo.displayName()))
            .toList();

    return Response.ok(options).build();
  }

  @GET
  @Path("/categories")
  @Authenticated
  @Tag(name = "References")
  public Response getCategories() {
    List<ReferenceOption> options =
        indexCategoryService.listVisibleReferences(authService.activeAuthenticatedUser(jsonWebToken)).stream()
            .map(category -> apiModelMapper.toReferenceOption(category.id(), category.displayName()))
            .toList();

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
              .listVisibleReferencesByCategory(authService.activeAuthenticatedUser(jsonWebToken), id)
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
              .map(note -> new IndexTagNoteReference(note.entityId(), note.value()))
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
                  String displayName = indexTagService.getVisibleReferenceById(actor, tag.id()).displayName();
                  return new EditableTagDefinitionReference(
                      tag.id(),
                      displayName,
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
    authService.activeAuthenticatedUser(jsonWebToken);
    List<ReferenceOption> options =
        indexBoonService.listReferences().stream()
            .map(indexBoon -> apiModelMapper.toReferenceOption(indexBoon.id(), indexBoon.displayName()))
            .toList();

    return Response.ok(options).build();
  }
}
