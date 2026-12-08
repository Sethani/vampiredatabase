package nl.sol.vampiredatabase.auth.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import java.security.SecureRandom;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.api.model.AdminPasswordResetRequest;
import nl.sol.vampiredatabase.auth.model.AdminUserAccess;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.model.UserProfile;
import nl.sol.vampiredatabase.auth.model.UserUpsertCommand;
import nl.sol.vampiredatabase.auth.repository.AuthRepository;
import nl.sol.vampiredatabase.auth.repository.UserRepository;
import nl.sol.vampiredatabase.generated.model.AdminUserAccessRequest;
import nl.sol.vampiredatabase.generated.model.UserCreateRequest;
import nl.sol.vampiredatabase.generated.model.UserUpdateRequest;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import org.jooq.DSLContext;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;

@ApplicationScoped
public class UserService {
  private static final String OWNER_PERMISSION = "Owner";
  private static final String DEFAULT_LANGUAGE_ID = "EN";
  private static final String DEFAULT_ESCAPE_WEBSITE = "www.domain-utrecht.nl";
  private static final String DEFAULT_STYLESHEET = "business";
  private static final String GENERATED_PASSWORD_CHARS =
      "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%?";
  private static final int GENERATED_PASSWORD_LENGTH = 16;
  private static final java.util.regex.Pattern EMAIL_PATTERN =
      java.util.regex.Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
  private static final java.util.regex.Pattern PASSWORD_LETTER_PATTERN =
      java.util.regex.Pattern.compile("[A-Za-z]");
  private static final java.util.regex.Pattern PASSWORD_NUMBER_PATTERN =
      java.util.regex.Pattern.compile("\\d");
  private static final java.util.regex.Pattern PASSWORD_SPECIAL_PATTERN =
      java.util.regex.Pattern.compile("[^A-Za-z0-9]");

  private final UserRepository userRepository;
  private final AuthRepository authRepository;
  private final PasswordService passwordService;
  private final AuthConfig authConfig;
  private final PersonRepository personRepository;
  private final DSLContext dsl;
  private final SecureRandom secureRandom = new SecureRandom();

  public UserService(
      UserRepository userRepository,
      AuthRepository authRepository,
      PasswordService passwordService,
      AuthConfig authConfig,
      PersonRepository personRepository,
      DSLContext dsl) {
    this.userRepository = userRepository;
    this.authRepository = authRepository;
    this.passwordService = passwordService;
    this.authConfig = authConfig;
    this.personRepository = personRepository;
    this.dsl = dsl;
  }

  public UserProfile create(UserCreateRequest request) {
    validateCreateRequest(request);
    boolean bootstrapAdmin = userRepository.countUsers() == 0;
    try {
      UserProfile created =
          userRepository.insert(
              new UserUpsertCommand(
                  normalizeUsername(request.getUsername()),
                  passwordService.hash(request.getPassword().trim()),
                  normalizeOptionalText(request.getDisplayName()),
                  normalizeOptionalText(request.getEmail()),
                  normalizeLanguageId(request.getLanguageId()),
                  null,
                  normalizeEscapeWebsite(request.getEscapeWebsite()),
                  normalizeStylesheet(request.getStylesheet()),
                  bootstrapAdmin));
      if (bootstrapAdmin) {
        userRepository.ensurePermissionExists(authConfig.adminRole());
        userRepository.replacePermissions(created.id(), Set.of(authConfig.adminRole()));
      }
      return created;
    } catch (DataAccessException exception) {
      throw new BadRequestException("Invalid or duplicate user data");
    }
  }

  public UserProfile getById(AuthenticatedUser actor, UUID targetUserId) {
    requireSelfOrAdmin(actor, targetUserId);
    return userRepository
        .findById(targetUserId)
        .orElseThrow(() -> new NoSuchElementException("User not found"));
  }

  public UserProfile update(AuthenticatedUser actor, UUID targetUserId, UserUpdateRequest request) {
    requireSelfOrAdmin(actor, targetUserId);
    validateUpdateRequest(request);

    UserProfile existing =
        userRepository
            .findById(targetUserId)
            .orElseThrow(() -> new NoSuchElementException("User not found"));
    String existingPasswordHash =
        userRepository
            .findPasswordHashById(targetUserId)
            .orElseThrow(() -> new NoSuchElementException("User not found"));
    boolean selfUpdate = actor.id().equals(targetUserId);
    boolean emailChanged =
        !java.util.Objects.equals(normalizeOptionalText(request.getEmail()), existing.email());
    boolean passwordChanged = request.getPassword() != null && !request.getPassword().isBlank();

    if (selfUpdate && (emailChanged || passwordChanged)) {
      if (isBlank(request.getOldPassword())) {
        throw new BadRequestException("Old password is required");
      }
      if (!passwordService.matches(request.getOldPassword(), existingPasswordHash)) {
        throw new BadRequestException("Old password is incorrect");
      }
    }

    try {
      UserProfile updated =
          userRepository.update(
              targetUserId,
              new UserUpsertCommand(
                  normalizeUsername(request.getUsername()),
                  request.getPassword() == null || request.getPassword().isBlank()
                      ? existingPasswordHash
                      : passwordService.hash(request.getPassword().trim()),
                  normalizeOptionalText(request.getDisplayName()),
                  normalizeOptionalText(request.getEmail()),
                  request.getLanguageId() == null
                      ? existing.languageId()
                      : normalizeLanguageId(request.getLanguageId()),
                  existing.personEntityId(),
                  request.getEscapeWebsite() == null
                      ? existing.escapeWebsite()
                      : normalizeEscapeWebsite(request.getEscapeWebsite()),
                  request.getStylesheet() == null
                      ? existing.stylesheet()
                      : normalizeStylesheet(request.getStylesheet()),
                  existing.active()));
      if (updated == null) {
        throw new NoSuchElementException("User not found");
      }
      return updated;
    } catch (DataAccessException exception) {
      throw new BadRequestException("Invalid or duplicate user data");
    }
  }

  public void delete(AuthenticatedUser actor, UUID targetUserId) {
    requireSelfOrAdmin(actor, targetUserId);
    if (userRepository.countAdminUsersExcluding(targetUserId, authConfig.adminRole()) == 0) {
      throw new BadRequestException("Cannot delete the last remaining admin user");
    }
    if (!userRepository.delete(targetUserId)) {
      throw new NoSuchElementException("User not found");
    }
  }

  public AdminUserAccess getAdminAccess(UUID targetUserId) {
    UserProfile user =
        userRepository
            .findById(targetUserId)
            .orElseThrow(() -> new NoSuchElementException("User not found"));
    return new AdminUserAccess(
        user,
        userRepository.findPermissionNamesByUserId(targetUserId),
        userRepository.findDataSecurityIdsByUserId(targetUserId));
  }

  public AdminUserAccess updateAdminAccess(
      AuthenticatedUser actor, UUID targetUserId, AdminUserAccessRequest request) {
    if (request == null) {
      throw new BadRequestException("Admin access payload is required");
    }

    UserProfile existing =
        userRepository
            .findById(targetUserId)
            .orElseThrow(() -> new NoSuchElementException("User not found"));
    String existingPasswordHash =
        userRepository
            .findPasswordHashById(targetUserId)
            .orElseThrow(() -> new NoSuchElementException("User not found"));

    Set<String> permissions =
        request.getPermissions() == null ? Set.of() : Set.copyOf(request.getPermissions());
    Set<UUID> dataSecurityIds =
        request.getDataSecurityIds() == null ? Set.of() : Set.copyOf(request.getDataSecurityIds());
    UUID personEntityId = request.getPersonEntityId();

    if (personEntityId != null && !personRepository.existsCurrentByEntityId(dsl, personEntityId)) {
      throw new NoSuchElementException("Person not found");
    }

    if (userRepository.countPermissionsByName(permissions) != permissions.size()) {
      throw new BadRequestException("One or more permissions do not exist");
    }

    if (userRepository.countDataSecurityIds(dataSecurityIds) != dataSecurityIds.size()) {
      throw new BadRequestException("One or more data security ids do not exist");
    }

    Set<String> currentPermissions = userRepository.findPermissionNamesByUserId(targetUserId);
    boolean targetCurrentlyOwner = currentPermissions.contains(OWNER_PERMISSION);
    boolean targetRequestedOwner = permissions.contains(OWNER_PERMISSION);

    if (targetRequestedOwner && !targetCurrentlyOwner) {
      requireOwnerTransferActor(actor, targetUserId);
    }
    if (!targetRequestedOwner && targetCurrentlyOwner) {
      throw new BadRequestException("Owner role must be transferred to another user");
    }

    try {
      dsl.transaction(
          configuration -> {
            DSLContext tx = DSL.using(configuration);
            UserProfile updated =
                userRepository.update(
                    tx,
                    targetUserId,
                    new UserUpsertCommand(
                        existing.username(),
                        existingPasswordHash,
                        existing.displayName(),
                        existing.email(),
                        existing.languageId(),
                        personEntityId,
                        existing.escapeWebsite(),
                        existing.stylesheet(),
                        Boolean.TRUE.equals(request.getActive())));
            if (updated == null) {
              throw new NoSuchElementException("User not found");
            }

            if (targetRequestedOwner && !targetCurrentlyOwner) {
              for (UUID ownerUserId :
                  userRepository.findUserIdsByPermissionName(OWNER_PERMISSION)) {
                if (Objects.equals(ownerUserId, targetUserId)) {
                  continue;
                }
                Set<String> ownerPermissions =
                    userRepository.findPermissionNamesByUserId(tx, ownerUserId);
                if (!ownerPermissions.remove(OWNER_PERMISSION)) {
                  continue;
                }
                userRepository.replacePermissions(tx, ownerUserId, ownerPermissions);
              }
            }

            userRepository.replacePermissions(tx, targetUserId, permissions);
            userRepository.replaceDataSecurityIds(tx, targetUserId, dataSecurityIds);
          });
      return getAdminAccess(targetUserId);
    } catch (DataAccessException exception) {
      throw new BadRequestException("Invalid admin access payload");
    }
  }

  public PasswordResetResult resetPassword(
      AuthenticatedUser actor, UUID targetUserId, AdminPasswordResetRequest request) {
    requireActiveAdmin(actor);

    String temporaryPassword = selectPassword(request);
    if (!isStrongPassword(temporaryPassword)) {
      throw new BadRequestException(
          "Password must be at least 8 characters and include a letter, a number, and a special character");
    }

    UserProfile updated =
        userRepository.updatePasswordHash(
            targetUserId, passwordService.hash(temporaryPassword.trim()));
    if (updated == null) {
      throw new NoSuchElementException("User not found");
    }

    boolean revokeSessions =
        request == null || request.revokeSessions() == null || request.revokeSessions();
    int revokedRefreshTokenCount =
        revokeSessions ? authRepository.revokeActiveRefreshTokensForUser(targetUserId) : 0;

    return new PasswordResetResult(updated, temporaryPassword.trim(), revokedRefreshTokenCount);
  }

  private void requireOwnerTransferActor(AuthenticatedUser actor, UUID targetUserId) {
    if (!actor.permissions().contains(OWNER_PERMISSION)) {
      throw new ForbiddenException("Owner role can only be reassigned by the current owner");
    }
    if (actor.id().equals(targetUserId)) {
      throw new BadRequestException("Owner role can only be reassigned while editing another user");
    }
  }

  private void requireActiveAdmin(AuthenticatedUser actor) {
    if (!actor.active() || !actor.permissions().contains(authConfig.adminRole())) {
      throw new ForbiddenException("User cannot reset passwords");
    }
  }

  private String selectPassword(AdminPasswordResetRequest request) {
    boolean generatePassword =
        request == null || request.generatePassword() == null || request.generatePassword();
    if (generatePassword || request.password() == null || request.password().isBlank()) {
      return generatePassword();
    }
    return request.password().trim();
  }

  private String generatePassword() {
    while (true) {
      StringBuilder password = new StringBuilder(GENERATED_PASSWORD_LENGTH);
      for (int index = 0; index < GENERATED_PASSWORD_LENGTH; index++) {
        password.append(
            GENERATED_PASSWORD_CHARS.charAt(
                secureRandom.nextInt(GENERATED_PASSWORD_CHARS.length())));
      }
      String value = password.toString();
      if (isStrongPassword(value)) {
        return value;
      }
    }
  }

  public java.util.List<UserProfile> listAll() {
    return userRepository.findAll();
  }

  public java.util.List<String> listPermissionNames() {
    return userRepository.findAllPermissionNames();
  }

  private void requireSelfOrAdmin(AuthenticatedUser actor, UUID targetUserId) {
    if (actor.id().equals(targetUserId)) {
      return;
    }

    if (actor.active() && actor.permissions().contains(authConfig.adminRole())) {
      return;
    }

    throw new SecurityException("User cannot manage this account");
  }

  private void validateCreateRequest(UserCreateRequest request) {
    if (request == null) {
      throw new BadRequestException("User payload is required");
    }
    if (isBlank(request.getUsername())) {
      throw new BadRequestException("Username is required");
    }
    if (isBlank(request.getPassword())) {
      throw new BadRequestException("Password is required");
    }
    if (!isStrongPassword(request.getPassword())) {
      throw new BadRequestException(
          "Password must be at least 8 characters and include a letter, a number, and a special character");
    }
    if (!isValidEmail(request.getEmail())) {
      throw new BadRequestException("Email address is invalid");
    }
    if (userRepository.existsByUsername(request.getUsername())) {
      throw new BadRequestException("Username is already taken");
    }
  }

  private void validateUpdateRequest(UserUpdateRequest request) {
    if (request == null) {
      throw new BadRequestException("User payload is required");
    }
    if (isBlank(request.getUsername())) {
      throw new BadRequestException("Username is required");
    }
  }

  private String normalizeUsername(String username) {
    return username.trim();
  }

  private String normalizeOptionalText(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private String normalizeLanguageId(String languageId) {
    if (languageId == null || languageId.isBlank()) {
      return DEFAULT_LANGUAGE_ID;
    }
    return languageId.trim().toUpperCase();
  }

  private String normalizeEscapeWebsite(String escapeWebsite) {
    if (escapeWebsite == null || escapeWebsite.isBlank()) {
      return DEFAULT_ESCAPE_WEBSITE;
    }
    return escapeWebsite.trim();
  }

  private String normalizeStylesheet(String stylesheet) {
    if (stylesheet == null || stylesheet.isBlank()) {
      return DEFAULT_STYLESHEET;
    }
    return "warm".equalsIgnoreCase(stylesheet.trim()) ? "warm" : DEFAULT_STYLESHEET;
  }

  private boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private boolean isValidEmail(String value) {
    if (value == null || value.isBlank()) {
      return true;
    }
    return EMAIL_PATTERN.matcher(value.trim()).matches();
  }

  private boolean isStrongPassword(String value) {
    if (value == null) {
      return false;
    }
    String trimmed = value.trim();
    return trimmed.length() >= 8
        && PASSWORD_LETTER_PATTERN.matcher(trimmed).find()
        && PASSWORD_NUMBER_PATTERN.matcher(trimmed).find()
        && PASSWORD_SPECIAL_PATTERN.matcher(trimmed).find();
  }

  public record PasswordResetResult(
      UserProfile user, String temporaryPassword, int revokedRefreshTokenCount) {}
}
