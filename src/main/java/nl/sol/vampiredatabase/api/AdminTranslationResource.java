package nl.sol.vampiredatabase.api;

import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import nl.sol.vampiredatabase.admintranslation.model.AdminTranslationUpdate;
import nl.sol.vampiredatabase.admintranslation.service.AdminTranslationService;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.AuthService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
@Path("/api/admin/translations")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AdminTranslationResource {

  private final AdminTranslationService adminTranslationService;
  private final AuthService authService;
  private final JsonWebToken jsonWebToken;

  public AdminTranslationResource(
      AdminTranslationService adminTranslationService,
      AuthService authService,
      JsonWebToken jsonWebToken) {
    this.adminTranslationService = adminTranslationService;
    this.authService = authService;
    this.jsonWebToken = jsonWebToken;
  }

  @GET
  @RolesAllowed({"Admin", "Developer"})
  @Tag(name = "Admin")
  public Response listTranslations() {
    requirePrivilegedActor();
    return Response.ok(adminTranslationService.listAll()).build();
  }

  @PUT
  @Path("/row")
  @RolesAllowed({"Admin", "Developer"})
  @Tag(name = "Admin")
  public Response saveRow(AdminTranslationUpdate request) {
    requirePrivilegedActor();
    return Response.ok(adminTranslationService.save(request)).build();
  }

  @PUT
  @RolesAllowed({"Admin", "Developer"})
  @Tag(name = "Admin")
  public Response saveAll(List<AdminTranslationUpdate> requests) {
    requirePrivilegedActor();
    return Response.ok(adminTranslationService.saveAll(requests)).build();
  }

  private AuthenticatedUser requirePrivilegedActor() {
    AuthenticatedUser actor = authService.authenticatedUser(jsonWebToken);
    authService.requireActive(actor);
    return actor;
  }
}
