package nl.sol.vampiredatabase.auth.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.core.NewCookie;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.model.RefreshTokenRecord;
import nl.sol.vampiredatabase.auth.model.UserAccount;
import nl.sol.vampiredatabase.auth.repository.AuthRepository;
import nl.sol.vampiredatabase.generated.model.AuthResponse;
import nl.sol.vampiredatabase.generated.model.CurrentUserResponse;
import nl.sol.vampiredatabase.generated.model.LoginRequest;
import org.eclipse.microprofile.jwt.JsonWebToken;

@ApplicationScoped
public class AuthService {

  private final AuthRepository authRepository;
  private final PasswordService passwordService;
  private final TokenService tokenService;
  private final AuthConfig authConfig;
  private final ApiModelMapper apiModelMapper;

  public AuthService(
          AuthRepository authRepository,
          PasswordService passwordService,
          TokenService tokenService,
          AuthConfig authConfig,
          ApiModelMapper apiModelMapper) {
    this.authRepository = authRepository;
    this.passwordService = passwordService;
    this.tokenService = tokenService;
    this.authConfig = authConfig;
    this.apiModelMapper = apiModelMapper;
  }

  public AuthResult login(LoginRequest loginRequest, String userAgent, String ipAddress) {
    if (loginRequest == null
            || isBlank(loginRequest.getUsername())
            || isBlank(loginRequest.getPassword())) {
      throw new BadRequestException("Username and password are required");
    }

    UserAccount userAccount =
            authRepository
                    .findUserByUsername(loginRequest.getUsername())
                    .filter(
                            user -> passwordService.matches(loginRequest.getPassword(), user.passwordHash()))
                    .orElseThrow(() -> new NotAuthorizedException("Invalid username or password"));

    AuthenticatedUser user = loadAuthenticatedUser(userAccount.id());
    return issueTokens(user, userAgent, ipAddress, Optional.empty());
  }

  public AuthResult refresh(String rawRefreshToken, String userAgent, String ipAddress) {
    if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
      throw new NotAuthorizedException("Missing refresh token");
    }

    String tokenHash = tokenService.hashRefreshToken(rawRefreshToken);
    RefreshTokenRecord refreshToken =
            authRepository
                    .findRefreshToken(tokenHash)
                    .filter(token -> token.revokedAt() == null)
                    .filter(token -> token.expiresAt().toInstant().isAfter(Instant.now()))
                    .orElseThrow(() -> new NotAuthorizedException("Refresh token is invalid or expired"));

    AuthenticatedUser user = loadAuthenticatedUser(refreshToken.userId());
    return issueTokens(user, userAgent, ipAddress, Optional.of(refreshToken.id()));
  }

  public void logout(String rawRefreshToken) {
    if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
      return;
    }

    authRepository
            .findRefreshToken(tokenService.hashRefreshToken(rawRefreshToken))
            .ifPresent(token -> authRepository.revokeRefreshToken(token.id()));
  }

  public CurrentUserResponse currentUser(JsonWebToken jwt) {
    AuthenticatedUser user = authenticatedUser(jwt);
    return apiModelMapper.toCurrentUserResponse(user);
  }

  public AuthenticatedUser authenticatedUser(JsonWebToken jwt) {
    UUID userId = UUID.fromString(jwt.getSubject());
    return loadAuthenticatedUser(userId);
  }

  public Optional<AuthenticatedUser> optionalAuthenticatedUser(JsonWebToken jwt) {
    if (jwt == null || isBlank(jwt.getSubject())) {
      return Optional.empty();
    }

    try {
      return Optional.of(authenticatedUser(jwt));
    } catch (RuntimeException ignored) {
      return Optional.empty();
    }
  }

  public AuthenticatedUser activeAuthenticatedUser(JsonWebToken jwt) {
    AuthenticatedUser user = authenticatedUser(jwt);
    requireActive(user);
    return user;
  }

  public Optional<AuthenticatedUser> optionalActiveAuthenticatedUser(JsonWebToken jwt) {
    return optionalAuthenticatedUser(jwt)
            .filter(
                    user -> {
                      try {
                        requireActive(user);
                        return true;
                      } catch (ForbiddenException ignored) {
                        return false;
                      }
                    });
  }

  public void requireActive(AuthenticatedUser user) {
    if (!user.active()) {
      throw new ForbiddenException("User account is not active");
    }
  }

  private AuthResult issueTokens(
          AuthenticatedUser user,
          String userAgent,
          String ipAddress,
          Optional<UUID> previousRefreshTokenId) {
    TokenService.RawRefreshToken newRefreshToken = tokenService.issueRefreshToken(user.id());

    authRepository.storeRefreshToken(
            newRefreshToken.tokenId(),
            newRefreshToken.userId(),
            newRefreshToken.tokenHash(),
            newRefreshToken.expiresAt(),
            userAgent,
            ipAddress);

    previousRefreshTokenId.ifPresent(
            previousTokenId -> {
              authRepository.rotateRefreshToken(previousTokenId, newRefreshToken.tokenId());
              authRepository.revokeRefreshToken(previousTokenId);
            });

    String accessToken = tokenService.createAccessToken(user);
    NewCookie refreshCookie =
            new NewCookie.Builder(authConfig.refreshCookieName())
                    .value(newRefreshToken.rawToken())
                    .httpOnly(true)
                    .secure(authConfig.refreshCookieSecure())
                    .path(authConfig.refreshCookiePath())
                    .maxAge((int) authConfig.refreshTokenTtl().toSeconds())
                    .build();

    return new AuthResult(
            apiModelMapper.toAuthResponse(
                    accessToken, tokenService.accessTokenExpiresInSeconds(), user),
            refreshCookie);
  }

  public NewCookie expiredRefreshCookie() {
    return new NewCookie.Builder(authConfig.refreshCookieName())
            .value("")
            .httpOnly(true)
            .secure(authConfig.refreshCookieSecure())
            .path(authConfig.refreshCookiePath())
            .maxAge(0)
            .build();
  }

  private AuthenticatedUser loadAuthenticatedUser(UUID userId) {
    return authRepository
            .findAuthenticatedUser(userId)
            .orElseThrow(() -> new NotAuthorizedException("User is not available"));
  }

  private boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  public record AuthResult(AuthResponse payload, NewCookie refreshCookie) {}
}