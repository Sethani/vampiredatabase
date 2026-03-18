package nl.sol.vampiredatabase.api.mapper;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.Map;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.generated.model.AdminPingResponse;
import nl.sol.vampiredatabase.generated.model.AuthResponse;
import nl.sol.vampiredatabase.generated.model.CurrentUserResponse;
import nl.sol.vampiredatabase.generated.model.HealthResponse;

@ApplicationScoped
public class ApiModelMapper {

    public AuthResponse toAuthResponse(String accessToken, long expiresInSeconds, AuthenticatedUser user) {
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
            .clearanceLevel(user.clearanceLevel())
            .roles(new ArrayList<>(user.roles()))
            .permissions(new ArrayList<>(user.permissions()));
    }

    public HealthResponse toHealthResponse(String status, String service) {
        return new HealthResponse()
            .status(status)
            .service(service);
    }

    public AdminPingResponse toAdminPingResponse(Map<String, String> values) {
        return new AdminPingResponse()
            .message(values.get("message"));
    }
}
