package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.api.mapper.ApiModelMapper;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.auth.service.UserService;
import nl.sol.vampiredatabase.generated.api.UsersApi;
import nl.sol.vampiredatabase.generated.model.UserCreateRequest;
import nl.sol.vampiredatabase.generated.model.UserUpdateRequest;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@ApplicationScoped
public class UserResource implements UsersApi {

  private final AuthService authService;
  private final UserService userService;
  private final ApiModelMapper apiModelMapper;
  private final JsonWebToken jsonWebToken;

  public UserResource(
      AuthService authService,
      UserService userService,
      ApiModelMapper apiModelMapper,
      JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.userService = userService;
    this.apiModelMapper = apiModelMapper;
    this.jsonWebToken = jsonWebToken;
  }

  @Tag(name = "Users")
  @Override
  public Response createUser(UserCreateRequest userCreateRequest) {
    return Response.status(Response.Status.CREATED)
        .entity(apiModelMapper.toUserResponse(userService.create(userCreateRequest)))
        .build();
  }

  @Authenticated
  @Tag(name = "Users")
  @Override
  public Response getUserById(UUID id) {
    try {
      return Response.ok(
              apiModelMapper.toUserResponse(
                  userService.getById(authService.authenticatedUser(jsonWebToken), id)))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @Authenticated
  @Tag(name = "Users")
  @Override
  public Response replaceUser(UUID id, UserUpdateRequest userUpdateRequest) {
    try {
      return Response.ok(
              apiModelMapper.toUserResponse(
                  userService.update(
                      authService.authenticatedUser(jsonWebToken), id, userUpdateRequest)))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @Authenticated
  @Tag(name = "Users")
  @Override
  public Response deleteUser(UUID id) {
    try {
      userService.delete(authService.authenticatedUser(jsonWebToken), id);
      return Response.noContent().build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }
}
