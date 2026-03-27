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
@JsonTypeName("AdminUserAccessRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T16:26:17.543884300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminUserAccessRequest   {
  private UUID personEntityId;
  private Boolean active;
  private @Valid List<String> permissions = new ArrayList<>();
  private @Valid List<UUID> dataSecurityIds = new ArrayList<>();

  public AdminUserAccessRequest() {
  }

  @JsonCreator
  public AdminUserAccessRequest(
    @JsonProperty(required = true, value = "active") Boolean active
  ) {
    this.active = active;
  }

  /**
   **/
  public AdminUserAccessRequest personEntityId(UUID personEntityId) {
    this.personEntityId = personEntityId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("personEntityId")
  public UUID getPersonEntityId() {
    return personEntityId;
  }

  @JsonProperty("personEntityId")
  public void setPersonEntityId(UUID personEntityId) {
    this.personEntityId = personEntityId;
  }

  /**
   **/
  public AdminUserAccessRequest active(Boolean active) {
    this.active = active;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "active")
  @NotNull public Boolean getActive() {
    return active;
  }

  @JsonProperty(required = true, value = "active")
  public void setActive(Boolean active) {
    this.active = active;
  }

  /**
   **/
  public AdminUserAccessRequest permissions(List<String> permissions) {
    this.permissions = permissions;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("permissions")
  public List<String> getPermissions() {
    return permissions;
  }

  @JsonProperty("permissions")
  public void setPermissions(List<String> permissions) {
    this.permissions = permissions;
  }

  public AdminUserAccessRequest addPermissionsItem(String permissionsItem) {
    if (this.permissions == null) {
      this.permissions = new ArrayList<>();
    }

    this.permissions.add(permissionsItem);
    return this;
  }

  public AdminUserAccessRequest removePermissionsItem(String permissionsItem) {
    if (permissionsItem != null && this.permissions != null) {
      this.permissions.remove(permissionsItem);
    }

    return this;
  }
  /**
   **/
  public AdminUserAccessRequest dataSecurityIds(List<UUID> dataSecurityIds) {
    this.dataSecurityIds = dataSecurityIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("dataSecurityIds")
  public List<UUID> getDataSecurityIds() {
    return dataSecurityIds;
  }

  @JsonProperty("dataSecurityIds")
  public void setDataSecurityIds(List<UUID> dataSecurityIds) {
    this.dataSecurityIds = dataSecurityIds;
  }

  public AdminUserAccessRequest addDataSecurityIdsItem(UUID dataSecurityIdsItem) {
    if (this.dataSecurityIds == null) {
      this.dataSecurityIds = new ArrayList<>();
    }

    this.dataSecurityIds.add(dataSecurityIdsItem);
    return this;
  }

  public AdminUserAccessRequest removeDataSecurityIdsItem(UUID dataSecurityIdsItem) {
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
    AdminUserAccessRequest adminUserAccessRequest = (AdminUserAccessRequest) o;
    return Objects.equals(this.personEntityId, adminUserAccessRequest.personEntityId) &&
        Objects.equals(this.active, adminUserAccessRequest.active) &&
        Objects.equals(this.permissions, adminUserAccessRequest.permissions) &&
        Objects.equals(this.dataSecurityIds, adminUserAccessRequest.dataSecurityIds);
  }

  @Override
  public int hashCode() {
    return Objects.hash(personEntityId, active, permissions, dataSecurityIds);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminUserAccessRequest {\n");
    
    sb.append("    personEntityId: ").append(toIndentedString(personEntityId)).append("\n");
    sb.append("    active: ").append(toIndentedString(active)).append("\n");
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

