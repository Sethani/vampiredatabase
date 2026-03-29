package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Write model for a single tag row. Existing rows may include an id; new rows omit it. &#x60;relatedPersonId&#x60; is only a helper input for resolving or creating a required parent tag. &#x60;relatedPersonIds&#x60; is the parent-side helper input for creating counterpart tags on one or more selected people, such as assigning multiple Childer from a Sire tag. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Write model for a single tag row. Existing rows may include an id; new rows omit it. `relatedPersonId` is only a helper input for resolving or creating a required parent tag. `relatedPersonIds` is the parent-side helper input for creating counterpart tags on one or more selected people, such as assigning multiple Childer from a Sire tag. ")
@JsonTypeName("TagWriteRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T22:44:16.666996200+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class TagWriteRequest   {
  private UUID id;
  private UUID indexId;
  private UUID relatedTagId;
  private UUID relatedIndexTagId;
  private UUID relatedPersonId;
  private @Valid List<UUID> relatedPersonIds = new ArrayList<>();
  private UUID indexDataSecurityId;
  private Boolean currentInd = true;
  private Boolean privacyInd = false;

  public TagWriteRequest() {
  }

  @JsonCreator
  public TagWriteRequest(
    @JsonProperty(required = true, value = "indexId") UUID indexId
  ) {
    this.indexId = indexId;
  }

  /**
   **/
  public TagWriteRequest id(UUID id) {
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
  public TagWriteRequest indexId(UUID indexId) {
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
  public TagWriteRequest relatedTagId(UUID relatedTagId) {
    this.relatedTagId = relatedTagId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("relatedTagId")
  public UUID getRelatedTagId() {
    return relatedTagId;
  }

  @JsonProperty("relatedTagId")
  public void setRelatedTagId(UUID relatedTagId) {
    this.relatedTagId = relatedTagId;
  }

  /**
   **/
  public TagWriteRequest relatedIndexTagId(UUID relatedIndexTagId) {
    this.relatedIndexTagId = relatedIndexTagId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("relatedIndexTagId")
  public UUID getRelatedIndexTagId() {
    return relatedIndexTagId;
  }

  @JsonProperty("relatedIndexTagId")
  public void setRelatedIndexTagId(UUID relatedIndexTagId) {
    this.relatedIndexTagId = relatedIndexTagId;
  }

  /**
   **/
  public TagWriteRequest relatedPersonId(UUID relatedPersonId) {
    this.relatedPersonId = relatedPersonId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("relatedPersonId")
  public UUID getRelatedPersonId() {
    return relatedPersonId;
  }

  @JsonProperty("relatedPersonId")
  public void setRelatedPersonId(UUID relatedPersonId) {
    this.relatedPersonId = relatedPersonId;
  }

  /**
   **/
  public TagWriteRequest relatedPersonIds(List<UUID> relatedPersonIds) {
    this.relatedPersonIds = relatedPersonIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("relatedPersonIds")
  public List<UUID> getRelatedPersonIds() {
    return relatedPersonIds;
  }

  @JsonProperty("relatedPersonIds")
  public void setRelatedPersonIds(List<UUID> relatedPersonIds) {
    this.relatedPersonIds = relatedPersonIds;
  }

  public TagWriteRequest addRelatedPersonIdsItem(UUID relatedPersonIdsItem) {
    if (this.relatedPersonIds == null) {
      this.relatedPersonIds = new ArrayList<>();
    }

    this.relatedPersonIds.add(relatedPersonIdsItem);
    return this;
  }

  public TagWriteRequest removeRelatedPersonIdsItem(UUID relatedPersonIdsItem) {
    if (relatedPersonIdsItem != null && this.relatedPersonIds != null) {
      this.relatedPersonIds.remove(relatedPersonIdsItem);
    }

    return this;
  }
  /**
   **/
  public TagWriteRequest indexDataSecurityId(UUID indexDataSecurityId) {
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
  public TagWriteRequest currentInd(Boolean currentInd) {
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
  public TagWriteRequest privacyInd(Boolean privacyInd) {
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
    TagWriteRequest tagWriteRequest = (TagWriteRequest) o;
    return Objects.equals(this.id, tagWriteRequest.id) &&
        Objects.equals(this.indexId, tagWriteRequest.indexId) &&
        Objects.equals(this.relatedTagId, tagWriteRequest.relatedTagId) &&
        Objects.equals(this.relatedIndexTagId, tagWriteRequest.relatedIndexTagId) &&
        Objects.equals(this.relatedPersonId, tagWriteRequest.relatedPersonId) &&
        Objects.equals(this.relatedPersonIds, tagWriteRequest.relatedPersonIds) &&
        Objects.equals(this.indexDataSecurityId, tagWriteRequest.indexDataSecurityId) &&
        Objects.equals(this.currentInd, tagWriteRequest.currentInd) &&
        Objects.equals(this.privacyInd, tagWriteRequest.privacyInd);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, indexId, relatedTagId, relatedIndexTagId, relatedPersonId, relatedPersonIds, indexDataSecurityId, currentInd, privacyInd);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class TagWriteRequest {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    relatedTagId: ").append(toIndentedString(relatedTagId)).append("\n");
    sb.append("    relatedIndexTagId: ").append(toIndentedString(relatedIndexTagId)).append("\n");
    sb.append("    relatedPersonId: ").append(toIndentedString(relatedPersonId)).append("\n");
    sb.append("    relatedPersonIds: ").append(toIndentedString(relatedPersonIds)).append("\n");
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

