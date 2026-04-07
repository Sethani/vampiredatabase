package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.Edit;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("Info")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-04-07T12:30:05.329091+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class Info   {
  private UUID id;
  private UUID indexId;
  private String value;
  private UUID indexDataSecurityId;
  private Boolean currentInd;
  private Boolean privacyInd;
  private Edit lastEdit;

  public Info() {
  }

  @JsonCreator
  public Info(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "indexId") UUID indexId,
    @JsonProperty(required = true, value = "value") String value,
    @JsonProperty(required = true, value = "currentInd") Boolean currentInd,
    @JsonProperty(required = true, value = "privacyInd") Boolean privacyInd
  ) {
    this.id = id;
    this.indexId = indexId;
    this.value = value;
    this.currentInd = currentInd;
    this.privacyInd = privacyInd;
  }

  /**
   **/
  public Info id(UUID id) {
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
  public Info indexId(UUID indexId) {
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
  public Info value(String value) {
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
  public Info indexDataSecurityId(UUID indexDataSecurityId) {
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
  public Info currentInd(Boolean currentInd) {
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
  public Info privacyInd(Boolean privacyInd) {
    this.privacyInd = privacyInd;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "privacyInd")
  @NotNull public Boolean getPrivacyInd() {
    return privacyInd;
  }

  @JsonProperty(required = true, value = "privacyInd")
  public void setPrivacyInd(Boolean privacyInd) {
    this.privacyInd = privacyInd;
  }

  /**
   **/
  public Info lastEdit(Edit lastEdit) {
    this.lastEdit = lastEdit;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("lastEdit")
  @Valid public Edit getLastEdit() {
    return lastEdit;
  }

  @JsonProperty("lastEdit")
  public void setLastEdit(Edit lastEdit) {
    this.lastEdit = lastEdit;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    Info info = (Info) o;
    return Objects.equals(this.id, info.id) &&
        Objects.equals(this.indexId, info.indexId) &&
        Objects.equals(this.value, info.value) &&
        Objects.equals(this.indexDataSecurityId, info.indexDataSecurityId) &&
        Objects.equals(this.currentInd, info.currentInd) &&
        Objects.equals(this.privacyInd, info.privacyInd) &&
        Objects.equals(this.lastEdit, info.lastEdit);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, indexId, value, indexDataSecurityId, currentInd, privacyInd, lastEdit);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class Info {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    value: ").append(toIndentedString(value)).append("\n");
    sb.append("    indexDataSecurityId: ").append(toIndentedString(indexDataSecurityId)).append("\n");
    sb.append("    currentInd: ").append(toIndentedString(currentInd)).append("\n");
    sb.append("    privacyInd: ").append(toIndentedString(privacyInd)).append("\n");
    sb.append("    lastEdit: ").append(toIndentedString(lastEdit)).append("\n");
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

