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
 * Defines which slices of each matching person should be returned in the search result. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Defines which slices of each matching person should be returned in the search result. ")
@JsonTypeName("PersonSearchProjection")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-28T09:55:45.628446600+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonSearchProjection   {
  private Integer recursionDepth;
  private @Valid List<UUID> infoIndexIds = new ArrayList<>();
  private @Valid List<UUID> tagCategoryIds = new ArrayList<>();

  public PersonSearchProjection() {
  }

  /**
   * minimum: 0
   **/
  public PersonSearchProjection recursionDepth(Integer recursionDepth) {
    this.recursionDepth = recursionDepth;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("recursionDepth")
   @Min(0)public Integer getRecursionDepth() {
    return recursionDepth;
  }

  @JsonProperty("recursionDepth")
  public void setRecursionDepth(Integer recursionDepth) {
    this.recursionDepth = recursionDepth;
  }

  /**
   **/
  public PersonSearchProjection infoIndexIds(List<UUID> infoIndexIds) {
    this.infoIndexIds = infoIndexIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("infoIndexIds")
  public List<UUID> getInfoIndexIds() {
    return infoIndexIds;
  }

  @JsonProperty("infoIndexIds")
  public void setInfoIndexIds(List<UUID> infoIndexIds) {
    this.infoIndexIds = infoIndexIds;
  }

  public PersonSearchProjection addInfoIndexIdsItem(UUID infoIndexIdsItem) {
    if (this.infoIndexIds == null) {
      this.infoIndexIds = new ArrayList<>();
    }

    this.infoIndexIds.add(infoIndexIdsItem);
    return this;
  }

  public PersonSearchProjection removeInfoIndexIdsItem(UUID infoIndexIdsItem) {
    if (infoIndexIdsItem != null && this.infoIndexIds != null) {
      this.infoIndexIds.remove(infoIndexIdsItem);
    }

    return this;
  }
  /**
   **/
  public PersonSearchProjection tagCategoryIds(List<UUID> tagCategoryIds) {
    this.tagCategoryIds = tagCategoryIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("tagCategoryIds")
  public List<UUID> getTagCategoryIds() {
    return tagCategoryIds;
  }

  @JsonProperty("tagCategoryIds")
  public void setTagCategoryIds(List<UUID> tagCategoryIds) {
    this.tagCategoryIds = tagCategoryIds;
  }

  public PersonSearchProjection addTagCategoryIdsItem(UUID tagCategoryIdsItem) {
    if (this.tagCategoryIds == null) {
      this.tagCategoryIds = new ArrayList<>();
    }

    this.tagCategoryIds.add(tagCategoryIdsItem);
    return this;
  }

  public PersonSearchProjection removeTagCategoryIdsItem(UUID tagCategoryIdsItem) {
    if (tagCategoryIdsItem != null && this.tagCategoryIds != null) {
      this.tagCategoryIds.remove(tagCategoryIdsItem);
    }

    return this;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PersonSearchProjection personSearchProjection = (PersonSearchProjection) o;
    return Objects.equals(this.recursionDepth, personSearchProjection.recursionDepth) &&
        Objects.equals(this.infoIndexIds, personSearchProjection.infoIndexIds) &&
        Objects.equals(this.tagCategoryIds, personSearchProjection.tagCategoryIds);
  }

  @Override
  public int hashCode() {
    return Objects.hash(recursionDepth, infoIndexIds, tagCategoryIds);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonSearchProjection {\n");
    
    sb.append("    recursionDepth: ").append(toIndentedString(recursionDepth)).append("\n");
    sb.append("    infoIndexIds: ").append(toIndentedString(infoIndexIds)).append("\n");
    sb.append("    tagCategoryIds: ").append(toIndentedString(tagCategoryIds)).append("\n");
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

