package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.UserResponse;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("AdminUserAccessResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T12:46:51.992376600+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminUserAccessResponse   {
  private UserResponse user;
  private @Valid List<String> permissions = new ArrayList<>();
  private @Valid List<UUID> dataSecurityIds = new ArrayList<>();

  public AdminUserAccessResponse() {
  }

  @JsonCreator
  public AdminUserAccessResponse(
    @JsonProperty(required = true, value = "user") UserResponse user,
    @JsonProperty(required = true, value = "permissions") List<String> permissions,
    @JsonProperty(required = true, value = "dataSecurityIds") List<UUID> dataSecurityIds
  ) {
    this.user = user;
    this.permissions = permissions;
    this.dataSecurityIds = dataSecurityIds;
  }

  /**
   **/
  public AdminUserAccessResponse user(UserResponse user) {
    this.user = user;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "user")
  @NotNull @Valid public UserResponse getUser() {
    return user;
  }

  @JsonProperty(required = true, value = "user")
  public void setUser(UserResponse user) {
    this.user = user;
  }

  /**
   **/
  public AdminUserAccessResponse permissions(List<String> permissions) {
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

  public AdminUserAccessResponse addPermissionsItem(String permissionsItem) {
    if (this.permissions == null) {
      this.permissions = new ArrayList<>();
    }

    this.permissions.add(permissionsItem);
    return this;
  }

  public AdminUserAccessResponse removePermissionsItem(String permissionsItem) {
    if (permissionsItem != null && this.permissions != null) {
      this.permissions.remove(permissionsItem);
    }

    return this;
  }
  /**
   **/
  public AdminUserAccessResponse dataSecurityIds(List<UUID> dataSecurityIds) {
    this.dataSecurityIds = dataSecurityIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "dataSecurityIds")
  @NotNull public List<UUID> getDataSecurityIds() {
    return dataSecurityIds;
  }

  @JsonProperty(required = true, value = "dataSecurityIds")
  public void setDataSecurityIds(List<UUID> dataSecurityIds) {
    this.dataSecurityIds = dataSecurityIds;
  }

  public AdminUserAccessResponse addDataSecurityIdsItem(UUID dataSecurityIdsItem) {
    if (this.dataSecurityIds == null) {
      this.dataSecurityIds = new ArrayList<>();
    }

    this.dataSecurityIds.add(dataSecurityIdsItem);
    return this;
  }

  public AdminUserAccessResponse removeDataSecurityIdsItem(UUID dataSecurityIdsItem) {
    if (dataSecurityIdsItem != null && this.dataSecurityIds != null) {
      this.dataSecurityIds.remove(dataSecurityIdsItem);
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
    AdminUserAccessResponse adminUserAccessResponse = (AdminUserAccessResponse) o;
    return Objects.equals(this.user, adminUserAccessResponse.user) &&
        Objects.equals(this.permissions, adminUserAccessResponse.permissions) &&
        Objects.equals(this.dataSecurityIds, adminUserAccessResponse.dataSecurityIds);
  }

  @Override
  public int hashCode() {
    return Objects.hash(user, permissions, dataSecurityIds);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminUserAccessResponse {\n");
    
    sb.append("    user: ").append(toIndentedString(user)).append("\n");
    sb.append("    permissions: ").append(toIndentedString(permissions)).append("\n");
    sb.append("    dataSecurityIds: ").append(toIndentedString(dataSecurityIds)).append("\n");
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

