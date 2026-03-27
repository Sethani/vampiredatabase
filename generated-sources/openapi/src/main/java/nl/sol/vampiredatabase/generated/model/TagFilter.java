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
 * Filter on a person tag entry by exact tag or by tag category.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Filter on a person tag entry by exact tag or by tag category.")
@JsonTypeName("TagFilter")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T17:21:37.771709200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class TagFilter   {
  private UUID indexId;
  private UUID categoryId;
  private UUID relatedTagId;
  private UUID relatedIndexTagId;
  private UUID relatedPersonId;
  private Boolean negated = false;

  public TagFilter() {
  }

  /**
   **/
  public TagFilter indexId(UUID indexId) {
    this.indexId = indexId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("indexId")
  public UUID getIndexId() {
    return indexId;
  }

  @JsonProperty("indexId")
  public void setIndexId(UUID indexId) {
    this.indexId = indexId;
  }

  /**
   **/
  public TagFilter categoryId(UUID categoryId) {
    this.categoryId = categoryId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("categoryId")
  public UUID getCategoryId() {
    return categoryId;
  }

  @JsonProperty("categoryId")
  public void setCategoryId(UUID categoryId) {
    this.categoryId = categoryId;
  }

  /**
   **/
  public TagFilter relatedTagId(UUID relatedTagId) {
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
  public TagFilter relatedIndexTagId(UUID relatedIndexTagId) {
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
  public TagFilter relatedPersonId(UUID relatedPersonId) {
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
  public TagFilter negated(Boolean negated) {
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
    TagFilter tagFilter = (TagFilter) o;
    return Objects.equals(this.indexId, tagFilter.indexId) &&
        Objects.equals(this.categoryId, tagFilter.categoryId) &&
        Objects.equals(this.relatedTagId, tagFilter.relatedTagId) &&
        Objects.equals(this.relatedIndexTagId, tagFilter.relatedIndexTagId) &&
        Objects.equals(this.relatedPersonId, tagFilter.relatedPersonId) &&
        Objects.equals(this.negated, tagFilter.negated);
  }

  @Override
  public int hashCode() {
    return Objects.hash(indexId, categoryId, relatedTagId, relatedIndexTagId, relatedPersonId, negated);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class TagFilter {\n");
    
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    categoryId: ").append(toIndentedString(categoryId)).append("\n");
    sb.append("    relatedTagId: ").append(toIndentedString(relatedTagId)).append("\n");
    sb.append("    relatedIndexTagId: ").append(toIndentedString(relatedIndexTagId)).append("\n");
    sb.append("    relatedPersonId: ").append(toIndentedString(relatedPersonId)).append("\n");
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

