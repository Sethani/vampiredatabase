package nl.sol.vampiredatabase.api.mapper;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Map;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AdminUserAccess;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.model.UserProfile;
import nl.sol.vampiredatabase.generated.model.AdminPingResponse;
import nl.sol.vampiredatabase.generated.model.AdminUserAccessResponse;
import nl.sol.vampiredatabase.generated.model.AuthResponse;
import nl.sol.vampiredatabase.generated.model.CurrentUserResponse;
import nl.sol.vampiredatabase.generated.model.HealthResponse;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;
import nl.sol.vampiredatabase.generated.model.UserResponse;

@ApplicationScoped
public class ApiModelMapper {

  public AuthResponse toAuthResponse(
      String accessToken, long expiresInSeconds, AuthenticatedUser user) {
    return new AuthResponse()
        .accessToken(accessToken)
        .tokenType("Bearer")
        .expiresInSeconds(Math.toIntExact(expiresInSeconds))
        .user(toCurrentUserResponse(user));
  }

  public CurrentUserResponse toCurrentUserResponse(AuthenticatedUser user) {
    return new CurrentUserResponse()
        .id(user.id())
        .username(user.username())
        .displayName(user.displayName())
        .personEntityId(user.personEntityId())
        .active(user.active())
        .permissions(user.permissions().stream().sorted().toList());
  }

  public HealthResponse toHealthResponse(String status, String service) {
    return new HealthResponse().status(status).service(service);
  }

  public UserResponse toUserResponse(UserProfile user) {
    return new UserResponse()
        .id(user.id())
        .username(user.username())
        .displayName(user.displayName())
        .email(user.email())
        .languageId(user.languageId())
        .personEntityId(user.personEntityId())
        .escapeWebsite(user.escapeWebsite())
        .active(user.active());
  }

  public AdminUserAccessResponse toAdminUserAccessResponse(AdminUserAccess access) {
    return new AdminUserAccessResponse()
        .user(toUserResponse(access.user()))
        .permissions(access.permissions().stream().sorted().toList())
        .dataSecurityIds(access.dataSecurityIds().stream().sorted().toList());
  }

  public AdminPingResponse toAdminPingResponse(Map<String, String> values) {
    return new AdminPingResponse().message(values.get("message"));
  }

  public ReferenceOption toReferenceOption(UUID id, String displayName) {
    return new ReferenceOption().id(id).displayName(displayName);
  }
}
