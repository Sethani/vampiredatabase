package nl.sol.vampiredatabase.generated.model;

import nl.sol.vampiredatabase.generated.model.CurrentUserResponse;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("AuthResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T17:21:37.771709200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AuthResponse   {
  private String accessToken;
  private String tokenType;
  private Integer expiresInSeconds;
  private CurrentUserResponse user;

  public AuthResponse() {
  }

  @JsonCreator
  public AuthResponse(
    @JsonProperty(required = true, value = "accessToken") String accessToken,
    @JsonProperty(required = true, value = "expiresInSeconds") Integer expiresInSeconds,
    @JsonProperty(required = true, value = "user") CurrentUserResponse user
  ) {
    this.accessToken = accessToken;
    this.expiresInSeconds = expiresInSeconds;
    this.user = user;
  }

  /**
   **/
  public AuthResponse accessToken(String accessToken) {
    this.accessToken = accessToken;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "accessToken")
  @NotNull public String getAccessToken() {
    return accessToken;
  }

  @JsonProperty(required = true, value = "accessToken")
  public void setAccessToken(String accessToken) {
    this.accessToken = accessToken;
  }

  /**
   **/
  public AuthResponse tokenType(String tokenType) {
    this.tokenType = tokenType;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(example = "Bearer", description = "")
  @JsonProperty("tokenType")
  public String getTokenType() {
    return tokenType;
  }

  @JsonProperty("tokenType")
  public void setTokenType(String tokenType) {
    this.tokenType = tokenType;
  }

  /**
   **/
  public AuthResponse expiresInSeconds(Integer expiresInSeconds) {
    this.expiresInSeconds = expiresInSeconds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "expiresInSeconds")
  @NotNull public Integer getExpiresInSeconds() {
    return expiresInSeconds;
  }

  @JsonProperty(required = true, value = "expiresInSeconds")
  public void setExpiresInSeconds(Integer expiresInSeconds) {
    this.expiresInSeconds = expiresInSeconds;
  }

  /**
   **/
  public AuthResponse user(CurrentUserResponse user) {
    this.user = user;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "user")
  @NotNull @Valid public CurrentUserResponse getUser() {
    return user;
  }

  @JsonProperty(required = true, value = "user")
  public void setUser(CurrentUserResponse user) {
    this.user = user;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    AuthResponse authResponse = (AuthResponse) o;
    return Objects.equals(this.accessToken, authResponse.accessToken) &&
        Objects.equals(this.tokenType, authResponse.tokenType) &&
        Objects.equals(this.expiresInSeconds, authResponse.expiresInSeconds) &&
        Objects.equals(this.user, authResponse.user);
  }

  @Override
  public int hashCode() {
    return Objects.hash(accessToken, tokenType, expiresInSeconds, user);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AuthResponse {\n");
    
    sb.append("    accessToken: ").append(toIndentedString(accessToken)).append("\n");
    sb.append("    tokenType: ").append(toIndentedString(tokenType)).append("\n");
    sb.append("    expiresInSeconds: ").append(toIndentedString(expiresInSeconds)).append("\n");
    sb.append("    user: ").append(toIndentedString(user)).append("\n");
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

