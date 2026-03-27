package nl.sol.vampiredatabase.generated.model;

import java.time.OffsetDateTime;
import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("Edit")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T16:26:17.543884300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class Edit   {
  private OffsetDateTime editedAt;
  private UUID userId;
  private String username;
  private String displayName;

  public Edit() {
  }

  @JsonCreator
  public Edit(
    @JsonProperty(required = true, value = "editedAt") OffsetDateTime editedAt
  ) {
    this.editedAt = editedAt;
  }

  /**
   **/
  public Edit editedAt(OffsetDateTime editedAt) {
    this.editedAt = editedAt;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "editedAt")
  @NotNull public OffsetDateTime getEditedAt() {
    return editedAt;
  }

  @JsonProperty(required = true, value = "editedAt")
  public void setEditedAt(OffsetDateTime editedAt) {
    this.editedAt = editedAt;
  }

  /**
   **/
  public Edit userId(UUID userId) {
    this.userId = userId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("userId")
  public UUID getUserId() {
    return userId;
  }

  @JsonProperty("userId")
  public void setUserId(UUID userId) {
    this.userId = userId;
  }

  /**
   **/
  public Edit username(String username) {
    this.username = username;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("username")
  public String getUsername() {
    return username;
  }

  @JsonProperty("username")
  public void setUsername(String username) {
    this.username = username;
  }

  /**
   **/
  public Edit displayName(String displayName) {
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


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    Edit edit = (Edit) o;
    return Objects.equals(this.editedAt, edit.editedAt) &&
        Objects.equals(this.userId, edit.userId) &&
        Objects.equals(this.username, edit.username) &&
        Objects.equals(this.displayName, edit.displayName);
  }

  @Override
  public int hashCode() {
    return Objects.hash(editedAt, userId, username, displayName);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class Edit {\n");
    
    sb.append("    editedAt: ").append(toIndentedString(editedAt)).append("\n");
    sb.append("    userId: ").append(toIndentedString(userId)).append("\n");
    sb.append("    username: ").append(toIndentedString(username)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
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

