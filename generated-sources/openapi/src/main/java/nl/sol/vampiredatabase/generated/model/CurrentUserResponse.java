package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("CurrentUserResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T18:38:57.170663200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class CurrentUserResponse   {
  private UUID id;
  private String username;
  private String displayName;
  private Integer clearanceLevel;
  private @Valid List<String> roles = new ArrayList<>();
  private @Valid List<String> permissions = new ArrayList<>();

  public CurrentUserResponse() {
  }

  @JsonCreator
  public CurrentUserResponse(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "username") String username,
    @JsonProperty(required = true, value = "clearanceLevel") Integer clearanceLevel,
    @JsonProperty(required = true, value = "roles") List<String> roles,
    @JsonProperty(required = true, value = "permissions") List<String> permissions
  ) {
    this.id = id;
    this.username = username;
    this.clearanceLevel = clearanceLevel;
    this.roles = roles;
    this.permissions = permissions;
  }

  /**
   **/
  public CurrentUserResponse id(UUID id) {
    this.id = id;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "id")
  @NotNull public UUID getId() {
    return id;
  }

  @JsonProperty(required = true, value = "id")
  public void setId(UUID id) {
    this.id = id;
  }

  /**
   **/
  public CurrentUserResponse username(String username) {
    this.username = username;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "username")
  @NotNull public String getUsername() {
    return username;
  }

  @JsonProperty(required = true, value = "username")
  public void setUsername(String username) {
    this.username = username;
  }

  /**
   **/
  public CurrentUserResponse displayName(String displayName) {
    this.displayName = displayName;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("displayName")
  public String getDisplayName() {
    return displayName;
  }

  @JsonProperty("displayName")
  public void setDisplayName(String displayName) {
    this.displayName = displayName;
  }

  /**
   **/
  public CurrentUserResponse clearanceLevel(Integer clearanceLevel) {
    this.clearanceLevel = clearanceLevel;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "clearanceLevel")
  @NotNull public Integer getClearanceLevel() {
    return clearanceLevel;
  }

  @JsonProperty(required = true, value = "clearanceLevel")
  public void setClearanceLevel(Integer clearanceLevel) {
    this.clearanceLevel = clearanceLevel;
  }

  /**
   **/
  public CurrentUserResponse roles(List<String> roles) {
    this.roles = roles;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "roles")
  @NotNull public List<String> getRoles() {
    return roles;
  }

  @JsonProperty(required = true, value = "roles")
  public void setRoles(List<String> roles) {
    this.roles = roles;
  }

  public CurrentUserResponse addRolesItem(String rolesItem) {
    if (this.roles == null) {
      this.roles = new ArrayList<>();
    }

    this.roles.add(rolesItem);
    return this;
  }

  public CurrentUserResponse removeRolesItem(String rolesItem) {
    if (rolesItem != null && this.roles != null) {
      this.roles.remove(rolesItem);
    }

    return this;
  }
  /**
   **/
  public CurrentUserResponse permissions(List<String> permissions) {
    this.permissions = permissions;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "permissions")
  @NotNull public List<String> getPermissions() {
    return permissions;
  }

  @JsonProperty(required = true, value = "permissions")
  public void setPermissions(List<String> permissions) {
    this.permissions = permissions;
  }

  public CurrentUserResponse addPermissionsItem(String permissionsItem) {
    if (this.permissions == null) {
      this.permissions = new ArrayList<>();
    }

    this.permissions.add(permissionsItem);
    return this;
  }

  public CurrentUserResponse removePermissionsItem(String permissionsItem) {
    if (permissionsItem != null && this.permissions != null) {
      this.permissions.remove(permissionsItem);
    }

    return this;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    CurrentUserResponse currentUserResponse = (CurrentUserResponse) o;
    return Objects.equals(this.id, currentUserResponse.id) &&
        Objects.equals(this.username, currentUserResponse.username) &&
        Objects.equals(this.displayName, currentUserResponse.displayName) &&
        Objects.equals(this.clearanceLevel, currentUserResponse.clearanceLevel) &&
        Objects.equals(this.roles, currentUserResponse.roles) &&
        Objects.equals(this.permissions, currentUserResponse.permissions);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, username, displayName, clearanceLevel, roles, permissions);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class CurrentUserResponse {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    username: ").append(toIndentedString(username)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    clearanceLevel: ").append(toIndentedString(clearanceLevel)).append("\n");
    sb.append("    roles: ").append(toIndentedString(roles)).append("\n");
    sb.append("    permissions: ").append(toIndentedString(permissions)).append("\n");
    sb.append("}");
    return sb.toString();
  }

  /**
   * Convert the given object to string with each line indented by 4 spaces
   * (except the first line).
   */
  private String toIndentedString(Object o) {
    if (o == null) {
      return "null";
    }
    return o.toString().replace("\n", "\n    ");
  }


}

