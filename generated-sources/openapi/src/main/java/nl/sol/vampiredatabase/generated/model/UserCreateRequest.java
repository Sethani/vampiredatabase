package nl.sol.vampiredatabase.generated.model;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("UserCreateRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-26T11:03:00.011010600+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class UserCreateRequest   {
  private String username;
  private String password;
  private String displayName;
  private String email;
  private String languageId;
  private String escapeWebsite;
  private String stylesheet;

  public UserCreateRequest() {
  }

  @JsonCreator
  public UserCreateRequest(
    @JsonProperty(required = true, value = "username") String username,
    @JsonProperty(required = true, value = "password") String password
  ) {
    this.username = username;
    this.password = password;
  }

  /**
   **/
  public UserCreateRequest username(String username) {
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
  public UserCreateRequest password(String password) {
    this.password = password;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "password")
  @NotNull public String getPassword() {
    return password;
  }

  @JsonProperty(required = true, value = "password")
  public void setPassword(String password) {
    this.password = password;
  }

  /**
   **/
  public UserCreateRequest displayName(String displayName) {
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
  public UserCreateRequest email(String email) {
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
  public UserCreateRequest languageId(String languageId) {
    this.languageId = languageId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("languageId")
  public String getLanguageId() {
    return languageId;
  }

  @JsonProperty("languageId")
  public void setLanguageId(String languageId) {
    this.languageId = languageId;
  }

  /**
   **/
  public UserCreateRequest escapeWebsite(String escapeWebsite) {
    this.escapeWebsite = escapeWebsite;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("escapeWebsite")
  public String getEscapeWebsite() {
    return escapeWebsite;
  }

  @JsonProperty("escapeWebsite")
  public void setEscapeWebsite(String escapeWebsite) {
    this.escapeWebsite = escapeWebsite;
  }

  /**
   **/
  public UserCreateRequest stylesheet(String stylesheet) {
    this.stylesheet = stylesheet;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("stylesheet")
  public String getStylesheet() {
    return stylesheet;
  }

  @JsonProperty("stylesheet")
  public void setStylesheet(String stylesheet) {
    this.stylesheet = stylesheet;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    UserCreateRequest userCreateRequest = (UserCreateRequest) o;
    return Objects.equals(this.username, userCreateRequest.username) &&
        Objects.equals(this.password, userCreateRequest.password) &&
        Objects.equals(this.displayName, userCreateRequest.displayName) &&
        Objects.equals(this.email, userCreateRequest.email) &&
        Objects.equals(this.languageId, userCreateRequest.languageId) &&
        Objects.equals(this.escapeWebsite, userCreateRequest.escapeWebsite) &&
        Objects.equals(this.stylesheet, userCreateRequest.stylesheet);
  }

  @Override
  public int hashCode() {
    return Objects.hash(username, password, displayName, email, languageId, escapeWebsite, stylesheet);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class UserCreateRequest {\n");
    
    sb.append("    username: ").append(toIndentedString(username)).append("\n");
    sb.append("    password: ").append("*").append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    email: ").append(toIndentedString(email)).append("\n");
    sb.append("    languageId: ").append(toIndentedString(languageId)).append("\n");
    sb.append("    escapeWebsite: ").append(toIndentedString(escapeWebsite)).append("\n");
    sb.append("    stylesheet: ").append(toIndentedString(stylesheet)).append("\n");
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

