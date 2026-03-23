package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Reference to a person when recursive expansion is not requested or not available.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Reference to a person when recursive expansion is not requested or not available.")
@JsonTypeName("PersonReference")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-23T15:49:13.038847400+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonReference   {
  private UUID id;
  private String displayName;

  public PersonReference() {
  }

  @JsonCreator
  public PersonReference(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "displayName") String displayName
  ) {
    this.id = id;
    this.displayName = displayName;
  }

  /**
   **/
  public PersonReference id(UUID id) {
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
  public PersonReference displayName(String displayName) {
    this.displayName = displayName;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "displayName")
  @NotNull public String getDisplayName() {
    return displayName;
  }

  @JsonProperty(required = true, value = "displayName")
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
    PersonReference personReference = (PersonReference) o;
    return Objects.equals(this.id, personReference.id) &&
        Objects.equals(this.displayName, personReference.displayName);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, displayName);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonReference {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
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

