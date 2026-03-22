package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.TagTarget;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * A projected tag value included in a person search result row.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="A projected tag value included in a person search result row.")
@JsonTypeName("SearchTag")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-22T18:05:05.285620600+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class SearchTag   {
  private UUID id;
  private String name;
  private TagTarget target;

  public SearchTag() {
  }

  @JsonCreator
  public SearchTag(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "name") String name
  ) {
    this.id = id;
    this.name = name;
  }

  /**
   **/
  public SearchTag id(UUID id) {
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
  public SearchTag name(String name) {
    this.name = name;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "name")
  @NotNull public String getName() {
    return name;
  }

  @JsonProperty(required = true, value = "name")
  public void setName(String name) {
    this.name = name;
  }

  /**
   **/
  public SearchTag target(TagTarget target) {
    this.target = target;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("target")
  @Valid public TagTarget getTarget() {
    return target;
  }

  @JsonProperty("target")
  public void setTarget(TagTarget target) {
    this.target = target;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    SearchTag searchTag = (SearchTag) o;
    return Objects.equals(this.id, searchTag.id) &&
        Objects.equals(this.name, searchTag.name) &&
        Objects.equals(this.target, searchTag.target);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, name, target);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class SearchTag {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    target: ").append(toIndentedString(target)).append("\n");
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

