package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("UserResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-23T15:49:13.038847400+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class UserResponse   {
  private UUID id;
  private String username;
  private String displayName;
  private String email;
  private String languageId;
  private UUID personEntityId;
  private String escapeWebsite;
  private String stylesheet;
  private Boolean active;

  public UserResponse() {
  }

  @JsonCreator
  public UserResponse(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "username") String username,
    @JsonProperty(required = true, value = "languageId") String languageId,
    @JsonProperty(required = true, value = "escapeWebsite") String escapeWebsite,
    @JsonProperty(required = true, value = "stylesheet") String stylesheet,
    @JsonProperty(required = true, value = "active") Boolean active
  ) {
    this.id = id;
    this.username = username;
    this.languageId = languageId;
    this.escapeWebsite = escapeWebsite;
    this.stylesheet = stylesheet;
    this.active = active;
  }

  /**
   **/
  public UserResponse id(UUID id) {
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
  public UserResponse username(String username) {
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
  public UserResponse displayName(String displayName) {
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
  public UserResponse email(String email) {
    this.email = email;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("email")
  public String getEmail() {
    return email;
  }

  @JsonProperty("email")
  public void setEmail(String email) {
    this.email = email;
  }

  /**
   **/
  public UserResponse languageId(String languageId) {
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
  public UserResponse personEntityId(UUID personEntityId) {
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
  public UserResponse escapeWebsite(String escapeWebsite) {
    this.escapeWebsite = escapeWebsite;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "escapeWebsite")
  @NotNull public String getEscapeWebsite() {
    return escapeWebsite;
  }

  @JsonProperty(required = true, value = "escapeWebsite")
  public void setEscapeWebsite(String escapeWebsite) {
    this.escapeWebsite = escapeWebsite;
  }

  /**
   **/
  public UserResponse stylesheet(String stylesheet) {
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
  public UserResponse active(Boolean active) {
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


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    UserResponse userResponse = (UserResponse) o;
    return Objects.equals(this.id, userResponse.id) &&
        Objects.equals(this.username, userResponse.username) &&
        Objects.equals(this.displayName, userResponse.displayName) &&
        Objects.equals(this.email, userResponse.email) &&
        Objects.equals(this.languageId, userResponse.languageId) &&
        Objects.equals(this.personEntityId, userResponse.personEntityId) &&
        Objects.equals(this.escapeWebsite, userResponse.escapeWebsite) &&
        Objects.equals(this.stylesheet, userResponse.stylesheet) &&
        Objects.equals(this.active, userResponse.active);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, username, displayName, email, languageId, personEntityId, escapeWebsite, stylesheet, active);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class UserResponse {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    username: ").append(toIndentedString(username)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    email: ").append(toIndentedString(email)).append("\n");
    sb.append("    languageId: ").append(toIndentedString(languageId)).append("\n");
    sb.append("    personEntityId: ").append(toIndentedString(personEntityId)).append("\n");
    sb.append("    escapeWebsite: ").append(toIndentedString(escapeWebsite)).append("\n");
    sb.append("    stylesheet: ").append(toIndentedString(stylesheet)).append("\n");
    sb.append("    active: ").append(toIndentedString(active)).append("\n");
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

