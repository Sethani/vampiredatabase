package nl.sol.vampiredatabase.api;

import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Objects;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.api.model.AdminIndexTagMultipartForm;
import nl.sol.vampiredatabase.api.model.AdminReorderRequest;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.generated.model.AdminIndexBoonRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexCategoryRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexEventRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexInfoRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexLanguageRequest;
import nl.sol.vampiredatabase.generated.model.AdminIndexTagRequest;
import nl.sol.vampiredatabase.indexboon.model.IndexBoonWriteRequest;
import nl.sol.vampiredatabase.indexboon.service.IndexBoonService;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategoryWriteRequest;
import nl.sol.vampiredatabase.indexcategory.service.IndexCategoryService;
import nl.sol.vampiredatabase.indexevent.model.IndexEventWriteRequest;
import nl.sol.vampiredatabase.indexevent.service.IndexEventService;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfoWriteRequest;
import nl.sol.vampiredatabase.indexinfo.service.IndexInfoService;
import nl.sol.vampiredatabase.indexlanguage.service.IndexLanguageService;
import nl.sol.vampiredatabase.indextag.model.IndexTagWriteRequest;
import nl.sol.vampiredatabase.indextag.service.BadgeStorageService;
import nl.sol.vampiredatabase.indextag.service.IndexTagService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/admin/index")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AdminIndexResource {

  private final ApiModelMapper apiModelMapper;
  private final AuthService authService;
  private final JsonWebToken jsonWebToken;
  private final IndexInfoService indexInfoService;
  private final IndexCategoryService indexCategoryService;
  private final IndexTagService indexTagService;
  private final BadgeStorageService badgeStorageService;
  private final IndexEventService indexEventService;
  private final IndexBoonService indexBoonService;
  private final IndexLanguageService indexLanguageService;

  public AdminIndexResource(
      ApiModelMapper apiModelMapper,
      AuthService authService,
      JsonWebToken jsonWebToken,
      IndexInfoService indexInfoService,
      IndexCategoryService indexCategoryService,
      IndexTagService indexTagService,
      BadgeStorageService badgeStorageService,
      IndexEventService indexEventService,
      IndexBoonService indexBoonService,
      IndexLanguageService indexLanguageService) {
    this.apiModelMapper = apiModelMapper;
    this.authService = authService;
    this.jsonWebToken = jsonWebToken;
    this.indexInfoService = indexInfoService;
    this.indexCategoryService = indexCategoryService;
    this.indexTagService = indexTagService;
    this.badgeStorageService = badgeStorageService;
    this.indexEventService = indexEventService;
    this.indexBoonService = indexBoonService;
    this.indexLanguageService = indexLanguageService;
  }

  @GET
  @Path("/info-types")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response listInfoTypes() {
    requireAdminActor();
    return Response.ok(
            indexInfoService.listAll().stream()
                .map(apiModelMapper::toAdminIndexInfoResponse)
                .toList())
        .build();
  }

  @POST
  @Path("/info-types")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response createInfoType(AdminIndexInfoRequest request) {
    requireAdminActor();
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toAdminIndexInfoResponse(
                indexInfoService.create(toIndexInfoWriteRequest(request))))
        .build();
  }

  @GET
  @Path("/info-types/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response getInfoType(@PathParam("id") UUID id) {
    requireAdminActor();
    return Response.ok(apiModelMapper.toAdminIndexInfoResponse(indexInfoService.getById(id)))
        .build();
  }

  @PUT
  @Path("/info-types/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response updateInfoType(@PathParam("id") UUID id, AdminIndexInfoRequest request) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexInfoResponse(
                indexInfoService.update(id, toIndexInfoWriteRequest(request))))
        .build();
  }

  @PUT
  @Path("/info-types/reorder")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response reorderInfoTypes(AdminReorderRequest request) {
    requireAdminActor();
    return Response.ok(
            indexInfoService.reorder(request == null ? null : request.ids()).stream()
                .map(apiModelMapper::toAdminIndexInfoResponse)
                .toList())
        .build();
  }

  @DELETE
  @Path("/info-types/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response deleteInfoType(@PathParam("id") UUID id) {
    requireAdminActor();
    indexInfoService.delete(id);
    return Response.noContent().build();
  }

  @GET
  @Path("/categories")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response listCategories() {
    requireAdminActor();
    return Response.ok(
            indexCategoryService.listAll().stream()
                .map(apiModelMapper::toAdminIndexCategoryResponse)
                .toList())
        .build();
  }

  @POST
  @Path("/categories")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response createCategory(AdminIndexCategoryRequest request) {
    requireAdminActor();
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toAdminIndexCategoryResponse(
                indexCategoryService.create(toIndexCategoryWriteRequest(request))))
        .build();
  }

  @GET
  @Path("/categories/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response getCategory(@PathParam("id") UUID id) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexCategoryResponse(indexCategoryService.getById(id)))
        .build();
  }

  @PUT
  @Path("/categories/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response updateCategory(@PathParam("id") UUID id, AdminIndexCategoryRequest request) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexCategoryResponse(
                indexCategoryService.update(id, toIndexCategoryWriteRequest(request))))
        .build();
  }

  @PUT
  @Path("/categories/reorder")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response reorderCategories(AdminReorderRequest request) {
    requireAdminActor();
    return Response.ok(
            indexCategoryService.reorder(request == null ? null : request.ids()).stream()
                .map(apiModelMapper::toAdminIndexCategoryResponse)
                .toList())
        .build();
  }

  @DELETE
  @Path("/categories/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response deleteCategory(@PathParam("id") UUID id) {
    requireAdminActor();
    indexCategoryService.delete(id);
    return Response.noContent().build();
  }

  @GET
  @Path("/tags")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response listTags() {
    requireAdminActor();
    return Response.ok(
            indexTagService.listAll().stream()
                .map(apiModelMapper::toAdminIndexTagResponse)
                .toList())
        .build();
  }

  @POST
  @Path("/tags")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response createTag(AdminIndexTagRequest request) {
    requireAdminActor();
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toAdminIndexTagResponse(
                indexTagService.create(toIndexTagWriteRequest(request))))
        .build();
  }

  @POST
  @Path("/tags")
  @Consumes(MediaType.MULTIPART_FORM_DATA)
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response createTagMultipart(AdminIndexTagMultipartForm form) {
    requireAdminActor();
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toAdminIndexTagResponse(
                indexTagService.create(toIndexTagWriteRequest(form))))
        .build();
  }

  @GET
  @Path("/tags/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response getTag(@PathParam("id") UUID id) {
    requireAdminActor();
    return Response.ok(apiModelMapper.toAdminIndexTagResponse(indexTagService.getById(id))).build();
  }

  @PUT
  @Path("/tags/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response updateTag(@PathParam("id") UUID id, AdminIndexTagRequest request) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexTagResponse(
                indexTagService.update(id, toIndexTagWriteRequest(request))))
        .build();
  }

  @PUT
  @Path("/tags/{id}")
  @Consumes(MediaType.MULTIPART_FORM_DATA)
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response updateTagMultipart(@PathParam("id") UUID id, AdminIndexTagMultipartForm form) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexTagResponse(
                indexTagService.update(id, toIndexTagWriteRequest(form))))
        .build();
  }

  @DELETE
  @Path("/tags/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response deleteTag(@PathParam("id") UUID id) {
    requireAdminActor();
    indexTagService.delete(id);
    return Response.noContent().build();
  }

  @GET
  @Path("/event-templates")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response listEventTemplates() {
    requireAdminActor();
    return Response.ok(
            indexEventService.listAll().stream()
                .map(apiModelMapper::toAdminIndexEventResponse)
                .toList())
        .build();
  }

  @POST
  @Path("/event-templates")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response createEventTemplate(AdminIndexEventRequest request) {
    requireAdminActor();
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toAdminIndexEventResponse(
                indexEventService.create(toIndexEventWriteRequest(request))))
        .build();
  }

  @GET
  @Path("/event-templates/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response getEventTemplate(@PathParam("id") UUID id) {
    requireAdminActor();
    return Response.ok(apiModelMapper.toAdminIndexEventResponse(indexEventService.getById(id)))
        .build();
  }

  @PUT
  @Path("/event-templates/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response updateEventTemplate(@PathParam("id") UUID id, AdminIndexEventRequest request) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexEventResponse(
                indexEventService.update(id, toIndexEventWriteRequest(request))))
        .build();
  }

  @DELETE
  @Path("/event-templates/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response deleteEventTemplate(@PathParam("id") UUID id) {
    requireAdminActor();
    indexEventService.delete(id);
    return Response.noContent().build();
  }

  @GET
  @Path("/boon-types")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response listBoonTypes() {
    requireAdminActor();
    return Response.ok(
            indexBoonService.listAll().stream()
                .map(apiModelMapper::toAdminIndexBoonResponse)
                .toList())
        .build();
  }

  @POST
  @Path("/boon-types")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response createBoonType(AdminIndexBoonRequest request) {
    requireAdminActor();
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toAdminIndexBoonResponse(
                indexBoonService.create(toIndexBoonWriteRequest(request))))
        .build();
  }

  @GET
  @Path("/boon-types/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response getBoonType(@PathParam("id") UUID id) {
    requireAdminActor();
    return Response.ok(apiModelMapper.toAdminIndexBoonResponse(indexBoonService.getById(id)))
        .build();
  }

  @PUT
  @Path("/boon-types/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response updateBoonType(@PathParam("id") UUID id, AdminIndexBoonRequest request) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexBoonResponse(
                indexBoonService.update(id, toIndexBoonWriteRequest(request))))
        .build();
  }

  @DELETE
  @Path("/boon-types/{id}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response deleteBoonType(@PathParam("id") UUID id) {
    requireAdminActor();
    indexBoonService.delete(id);
    return Response.noContent().build();
  }

  @GET
  @Path("/languages")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response listLanguages() {
    requireAdminActor();
    return Response.ok(
            indexLanguageService.listAll().stream()
                .map(apiModelMapper::toAdminIndexLanguageResponse)
                .toList())
        .build();
  }

  @POST
  @Path("/languages")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response createLanguage(AdminIndexLanguageRequest request) {
    requireAdminActor();
    return Response.status(Response.Status.CREATED)
        .entity(
            apiModelMapper.toAdminIndexLanguageResponse(
                indexLanguageService.create(
                    Objects.requireNonNull(request.getId(), "Language id is required"),
                    request.getName())))
        .build();
  }

  @GET
  @Path("/languages/{languageId}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response getLanguage(@PathParam("languageId") String languageId) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexLanguageResponse(indexLanguageService.getById(languageId)))
        .build();
  }

  @PUT
  @Path("/languages/{languageId}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response updateLanguage(
      @PathParam("languageId") String languageId, AdminIndexLanguageRequest request) {
    requireAdminActor();
    return Response.ok(
            apiModelMapper.toAdminIndexLanguageResponse(
                indexLanguageService.update(languageId, request.getName())))
        .build();
  }

  @DELETE
  @Path("/languages/{languageId}")
  @RolesAllowed("Admin")
  @Tag(name = "Admin")
  public Response deleteLanguage(@PathParam("languageId") String languageId) {
    requireAdminActor();
    indexLanguageService.delete(languageId);
    return Response.noContent().build();
  }

  private AuthenticatedUser requireAdminActor() {
    AuthenticatedUser actor = authService.authenticatedUser(jsonWebToken);
    authService.requireActive(actor);
    return actor;
  }

  private IndexInfoWriteRequest toIndexInfoWriteRequest(AdminIndexInfoRequest request) {
    return new IndexInfoWriteRequest(
        request.getName(),
        request.getIndexDataSecurityId(),
        Boolean.TRUE.equals(request.getBaseInfo()),
        request.getViewOrder());
  }

  private IndexCategoryWriteRequest toIndexCategoryWriteRequest(AdminIndexCategoryRequest request) {
    return new IndexCategoryWriteRequest(
        request.getName(),
        request.getIndexDataSecurityId(),
        request.getMenu() == null || Boolean.TRUE.equals(request.getMenu()),
        request.getViewOrder());
  }

  private IndexTagWriteRequest toIndexTagWriteRequest(AdminIndexTagRequest request) {
    return new IndexTagWriteRequest(
        request.getName(),
        request.getBadgeFilename(),
        request.getParentTagId(),
        request.getRelatedIndexTagId(),
        request.getRelatedCategoryId(),
        request.getCategoryId(),
        request.getIndexDataSecurityId(),
        request.getRankPoints().shortValue());
  }

  private IndexTagWriteRequest toIndexTagWriteRequest(AdminIndexTagMultipartForm form) {
    String badgeFilename = form.badgeFilename();
    if (form.badgeFile() != null) {
      badgeFilename = badgeStorageService.storeUploadedBadge(form.badgeFile());
    }
    short rankPoints = form.rankPoints();
    if (form.name() == null || form.name().isBlank()) {
      throw new WebApplicationException("Name is required", Response.Status.BAD_REQUEST);
    }
    if (form.categoryId() == null) {
      throw new WebApplicationException("Category id is required", Response.Status.BAD_REQUEST);
    }
    return new IndexTagWriteRequest(
        form.name(),
        badgeFilename == null || badgeFilename.isBlank() ? null : badgeFilename,
        form.parentTagId(),
        form.relatedIndexTagId(),
        form.relatedCategoryId(),
        form.categoryId(),
        form.indexDataSecurityId(),
        rankPoints);
  }

  private IndexEventWriteRequest toIndexEventWriteRequest(AdminIndexEventRequest request) {
    return new IndexEventWriteRequest(
        request.getName(),
        request.getDefaultAddress(),
        request.getDefaultDomainId(),
        request.getDefaultHostTitleId(),
        request.getXp().shortValue());
  }

  private IndexBoonWriteRequest toIndexBoonWriteRequest(AdminIndexBoonRequest request) {
    return new IndexBoonWriteRequest(request.getName(), request.getSize().shortValue());
  }
}
