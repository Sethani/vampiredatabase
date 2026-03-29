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
 * Historical info value with change highlighting for the latest revision step.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Historical info value with change highlighting for the latest revision step.")
@JsonTypeName("HistoricalInfo")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T12:46:51.992376600+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class HistoricalInfo   {
  private UUID id;
  private UUID indexId;
  private String value;
  private Boolean currentInd;
  private Boolean wasEditedInLastRevision;

  public HistoricalInfo() {
  }

  @JsonCreator
  public HistoricalInfo(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "indexId") UUID indexId,
    @JsonProperty(required = true, value = "value") String value,
    @JsonProperty(required = true, value = "currentInd") Boolean currentInd,
    @JsonProperty(required = true, value = "wasEditedInLastRevision") Boolean wasEditedInLastRevision
  ) {
    this.id = id;
    this.indexId = indexId;
    this.value = value;
    this.currentInd = currentInd;
    this.wasEditedInLastRevision = wasEditedInLastRevision;
  }

  /**
   **/
  public HistoricalInfo id(UUID id) {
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
  public HistoricalInfo indexId(UUID indexId) {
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
  public HistoricalInfo value(String value) {
    this.value = value;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "value")
  @NotNull public String getValue() {
    return value;
  }

  @JsonProperty(required = true, value = "value")
  public void setValue(String value) {
    this.value = value;
  }

  /**
   **/
  public HistoricalInfo currentInd(Boolean currentInd) {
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

  /**
   **/
  public HistoricalInfo wasEditedInLastRevision(Boolean wasEditedInLastRevision) {
    this.wasEditedInLastRevision = wasEditedInLastRevision;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "wasEditedInLastRevision")
  @NotNull public Boolean getWasEditedInLastRevision() {
    return wasEditedInLastRevision;
  }

  @JsonProperty(required = true, value = "wasEditedInLastRevision")
  public void setWasEditedInLastRevision(Boolean wasEditedInLastRevision) {
    this.wasEditedInLastRevision = wasEditedInLastRevision;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    HistoricalInfo historicalInfo = (HistoricalInfo) o;
    return Objects.equals(this.id, historicalInfo.id) &&
        Objects.equals(this.indexId, historicalInfo.indexId) &&
        Objects.equals(this.value, historicalInfo.value) &&
        Objects.equals(this.currentInd, historicalInfo.currentInd) &&
        Objects.equals(this.wasEditedInLastRevision, historicalInfo.wasEditedInLastRevision);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, indexId, value, currentInd, wasEditedInLastRevision);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class HistoricalInfo {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    value: ").append(toIndentedString(value)).append("\n");
    sb.append("    currentInd: ").append(toIndentedString(currentInd)).append("\n");
    sb.append("    wasEditedInLastRevision: ").append(toIndentedString(wasEditedInLastRevision)).append("\n");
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

