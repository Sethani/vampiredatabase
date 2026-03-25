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
 * Filter on a person info entry by index and value.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Filter on a person info entry by index and value.")
@JsonTypeName("InfoFilter")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-25T22:39:07.460313500+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class InfoFilter   {
  private UUID indexId;
  private String value;
  private Boolean negated = false;

  public InfoFilter() {
  }

  @JsonCreator
  public InfoFilter(
    @JsonProperty(required = true, value = "indexId") UUID indexId
  ) {
    this.indexId = indexId;
  }

  /**
   **/
  public InfoFilter indexId(UUID indexId) {
    this.indexId = indexId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "indexId")
  @NotNull public UUID getIndexId() {
    return indexId;
  }

  @JsonProperty(required = true, value = "indexId")
  public void setIndexId(UUID indexId) {
    this.indexId = indexId;
  }

  /**
   **/
  public InfoFilter value(String value) {
    this.value = value;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("value")
  public String getValue() {
    return value;
  }

  @JsonProperty("value")
  public void setValue(String value) {
    this.value = value;
  }

  /**
   **/
  public InfoFilter negated(Boolean negated) {
    this.negated = negated;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("negated")
  public Boolean getNegated() {
    return negated;
  }

  @JsonProperty("negated")
  public void setNegated(Boolean negated) {
    this.negated = negated;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    InfoFilter infoFilter = (InfoFilter) o;
    return Objects.equals(this.indexId, infoFilter.indexId) &&
        Objects.equals(this.value, infoFilter.value) &&
        Objects.equals(this.negated, infoFilter.negated);
  }

  @Override
  public int hashCode() {
    return Objects.hash(indexId, value, negated);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class InfoFilter {\n");
    
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    value: ").append(toIndentedString(value)).append("\n");
    sb.append("    negated: ").append(toIndentedString(negated)).append("\n");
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

