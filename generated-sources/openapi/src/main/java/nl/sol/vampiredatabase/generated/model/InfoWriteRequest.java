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
 * Write model for a single info row. Existing rows may include an id; new rows omit it. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Write model for a single info row. Existing rows may include an id; new rows omit it. ")
@JsonTypeName("InfoWriteRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T22:44:16.666996200+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class InfoWriteRequest   {
  private UUID id;
  private UUID indexId;
  private String value;
  private UUID indexDataSecurityId;
  private Boolean currentInd = true;
  private Boolean privacyInd = false;

  public InfoWriteRequest() {
  }

  @JsonCreator
  public InfoWriteRequest(
    @JsonProperty(required = true, value = "indexId") UUID indexId
  ) {
    this.indexId = indexId;
  }

  /**
   **/
  public InfoWriteRequest id(UUID id) {
    this.id = id;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("id")
  public UUID getId() {
    return id;
  }

  @JsonProperty("id")
  public void setId(UUID id) {
    this.id = id;
  }

  /**
   **/
  public InfoWriteRequest indexId(UUID indexId) {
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
  public InfoWriteRequest value(String value) {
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
  public InfoWriteRequest indexDataSecurityId(UUID indexDataSecurityId) {
    this.indexDataSecurityId = indexDataSecurityId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("indexDataSecurityId")
  public UUID getIndexDataSecurityId() {
    return indexDataSecurityId;
  }

  @JsonProperty("indexDataSecurityId")
  public void setIndexDataSecurityId(UUID indexDataSecurityId) {
    this.indexDataSecurityId = indexDataSecurityId;
  }

  /**
   **/
  public InfoWriteRequest currentInd(Boolean currentInd) {
    this.currentInd = currentInd;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("currentInd")
  public Boolean getCurrentInd() {
    return currentInd;
  }

  @JsonProperty("currentInd")
  public void setCurrentInd(Boolean currentInd) {
    this.currentInd = currentInd;
  }

  /**
   **/
  public InfoWriteRequest privacyInd(Boolean privacyInd) {
    this.privacyInd = privacyInd;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("privacyInd")
  public Boolean getPrivacyInd() {
    return privacyInd;
  }

  @JsonProperty("privacyInd")
  public void setPrivacyInd(Boolean privacyInd) {
    this.privacyInd = privacyInd;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    InfoWriteRequest infoWriteRequest = (InfoWriteRequest) o;
    return Objects.equals(this.id, infoWriteRequest.id) &&
        Objects.equals(this.indexId, infoWriteRequest.indexId) &&
        Objects.equals(this.value, infoWriteRequest.value) &&
        Objects.equals(this.indexDataSecurityId, infoWriteRequest.indexDataSecurityId) &&
        Objects.equals(this.currentInd, infoWriteRequest.currentInd) &&
        Objects.equals(this.privacyInd, infoWriteRequest.privacyInd);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, indexId, value, indexDataSecurityId, currentInd, privacyInd);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class InfoWriteRequest {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    value: ").append(toIndentedString(value)).append("\n");
    sb.append("    indexDataSecurityId: ").append(toIndentedString(indexDataSecurityId)).append("\n");
    sb.append("    currentInd: ").append(toIndentedString(currentInd)).append("\n");
    sb.append("    privacyInd: ").append(toIndentedString(privacyInd)).append("\n");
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

