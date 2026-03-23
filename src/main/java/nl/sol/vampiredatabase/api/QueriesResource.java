package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.generated.api.QueriesApi;
import nl.sol.vampiredatabase.generated.model.PersonSearchRequest;
import nl.sol.vampiredatabase.person.service.PersonSearchService;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
public class QueriesResource implements QueriesApi {

  private final AuthService authService;
  private final JsonWebToken jsonWebToken;
  private final PersonSearchService personSearchService;

  public QueriesResource(
      AuthService authService, JsonWebToken jsonWebToken, PersonSearchService personSearchService) {
    this.authService = authService;
    this.jsonWebToken = jsonWebToken;
    this.personSearchService = personSearchService;
  }

  @Authenticated
  @Tag(name = "Queries")
  @Override
  public Response searchPerson(PersonSearchRequest personSearchRequest) {
    return Response.ok(
            personSearchService.search(
                authService.activeAuthenticatedUser(jsonWebToken), personSearchRequest))
        .build();
  }
}
