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
 * A projected info value included in a person search result row.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="A projected info value included in a person search result row.")
@JsonTypeName("SearchInfo")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T21:23:08.679104400+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class SearchInfo   {
  private UUID id;
  private UUID indexId;
  private String value;
  private Boolean currentInd;

  public SearchInfo() {
  }

  @JsonCreator
  public SearchInfo(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "indexId") UUID indexId,
    @JsonProperty(required = true, value = "currentInd") Boolean currentInd
  ) {
    this.id = id;
    this.indexId = indexId;
    this.currentInd = currentInd;
  }

  /**
   **/
  public SearchInfo id(UUID id) {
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
  public SearchInfo indexId(UUID indexId) {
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
  public SearchInfo value(String value) {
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
  public SearchInfo currentInd(Boolean currentInd) {
    this.currentInd = currentInd;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "currentInd")
  @NotNull public Boolean getCurrentInd() {
    return currentInd;
  }

  @JsonProperty(required = true, value = "currentInd")
  public void setCurrentInd(Boolean currentInd) {
    this.currentInd = currentInd;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    SearchInfo searchInfo = (SearchInfo) o;
    return Objects.equals(this.id, searchInfo.id) &&
        Objects.equals(this.indexId, searchInfo.indexId) &&
        Objects.equals(this.value, searchInfo.value) &&
        Objects.equals(this.currentInd, searchInfo.currentInd);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, indexId, value, currentInd);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class SearchInfo {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    value: ").append(toIndentedString(value)).append("\n");
    sb.append("    currentInd: ").append(toIndentedString(currentInd)).append("\n");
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

