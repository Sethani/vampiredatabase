package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.indexboon.service.IndexBoonService;
import nl.sol.vampiredatabase.indexcategory.service.IndexCategoryService;
import nl.sol.vampiredatabase.indexinfo.service.IndexInfoService;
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
  private final ApiModelMapper apiModelMapper;
  private final JsonWebToken jsonWebToken;

  public ReferencesResource(
      AuthService authService,
      IndexCategoryService indexCategoryService,
      IndexInfoService indexInfoService,
      IndexBoonService indexBoonService,
      ApiModelMapper apiModelMapper,
      JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.indexCategoryService = indexCategoryService;
    this.indexInfoService = indexInfoService;
    this.indexBoonService = indexBoonService;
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
