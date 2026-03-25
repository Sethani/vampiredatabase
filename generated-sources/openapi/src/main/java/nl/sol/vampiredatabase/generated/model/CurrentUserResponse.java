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
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-25T23:23:33.485114500+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class CurrentUserResponse   {
  private UUID id;
  private String username;
  private String displayName;
  private String languageId;
  private UUID personEntityId;
  private String stylesheet;
  private Boolean active;
  private @Valid List<String> permissions = new ArrayList<>();

  public CurrentUserResponse() {
  }

  @JsonCreator
  public CurrentUserResponse(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "username") String username,
    @JsonProperty(required = true, value = "languageId") String languageId,
    @JsonProperty(required = true, value = "stylesheet") String stylesheet,
    @JsonProperty(required = true, value = "active") Boolean active,
    @JsonProperty(required = true, value = "permissions") List<String> permissions
  ) {
    this.id = id;
    this.username = username;
    this.languageId = languageId;
    this.stylesheet = stylesheet;
    this.active = active;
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
  public CurrentUserResponse languageId(String languageId) {
    this.languageId = languageId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "languageId")
  @NotNull public String getLanguageId() {
    return languageId;
  }

  @JsonProperty(required = true, value = "languageId")
  public void setLanguageId(String languageId) {
    this.languageId = languageId;
  }

  /**
   **/
  public CurrentUserResponse personEntityId(UUID personEntityId) {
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
  public CurrentUserResponse stylesheet(String stylesheet) {
    this.stylesheet = stylesheet;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "stylesheet")
  @NotNull public String getStylesheet() {
    return stylesheet;
  }

  @JsonProperty(required = true, value = "stylesheet")
  public void setStylesheet(String stylesheet) {
    this.stylesheet = stylesheet;
  }

  /**
   **/
  public CurrentUserResponse active(Boolean active) {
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
        Objects.equals(this.languageId, currentUserResponse.languageId) &&
        Objects.equals(this.personEntityId, currentUserResponse.personEntityId) &&
        Objects.equals(this.stylesheet, currentUserResponse.stylesheet) &&
        Objects.equals(this.active, currentUserResponse.active) &&
        Objects.equals(this.permissions, currentUserResponse.permissions);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, username, displayName, languageId, personEntityId, stylesheet, active, permissions);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class CurrentUserResponse {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    username: ").append(toIndentedString(username)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    languageId: ").append(toIndentedString(languageId)).append("\n");
    sb.append("    personEntityId: ").append(toIndentedString(personEntityId)).append("\n");
    sb.append("    stylesheet: ").append(toIndentedString(stylesheet)).append("\n");
    sb.append("    active: ").append(toIndentedString(active)).append("\n");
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

