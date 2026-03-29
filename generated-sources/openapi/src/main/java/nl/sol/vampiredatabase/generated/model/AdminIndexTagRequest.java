package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("AdminIndexTagRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T12:46:51.992376600+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminIndexTagRequest   {
  private String name;
  private String badgeFilename;
  private UUID parentTagId;
  private UUID relatedIndexTagId;
  private UUID relatedCategoryId;
  private UUID categoryId;
  private UUID indexDataSecurityId;
  private Integer rankPoints;

  public AdminIndexTagRequest() {
  }

  @JsonCreator
  public AdminIndexTagRequest(
    @JsonProperty(required = true, value = "name") String name,
    @JsonProperty(required = true, value = "categoryId") UUID categoryId,
    @JsonProperty(required = true, value = "rankPoints") Integer rankPoints
  ) {
    this.name = name;
    this.categoryId = categoryId;
    this.rankPoints = rankPoints;
  }

  /**
   **/
  public AdminIndexTagRequest name(String name) {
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
  public AdminIndexTagRequest badgeFilename(String badgeFilename) {
    this.badgeFilename = badgeFilename;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("badgeFilename")
  public String getBadgeFilename() {
    return badgeFilename;
  }

  @JsonProperty("badgeFilename")
  public void setBadgeFilename(String badgeFilename) {
    this.badgeFilename = badgeFilename;
  }

  /**
   **/
  public AdminIndexTagRequest parentTagId(UUID parentTagId) {
    this.parentTagId = parentTagId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("parentTagId")
  public UUID getParentTagId() {
    return parentTagId;
  }

  @JsonProperty("parentTagId")
  public void setParentTagId(UUID parentTagId) {
    this.parentTagId = parentTagId;
  }

  /**
   **/
  public AdminIndexTagRequest relatedIndexTagId(UUID relatedIndexTagId) {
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
  public AdminIndexTagRequest relatedCategoryId(UUID relatedCategoryId) {
    this.relatedCategoryId = relatedCategoryId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("relatedCategoryId")
  public UUID getRelatedCategoryId() {
    return relatedCategoryId;
  }

  @JsonProperty("relatedCategoryId")
  public void setRelatedCategoryId(UUID relatedCategoryId) {
    this.relatedCategoryId = relatedCategoryId;
  }

  /**
   **/
  public AdminIndexTagRequest categoryId(UUID categoryId) {
    this.categoryId = categoryId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "categoryId")
  @NotNull public UUID getCategoryId() {
    return categoryId;
  }

  @JsonProperty(required = true, value = "categoryId")
  public void setCategoryId(UUID categoryId) {
    this.categoryId = categoryId;
  }

  /**
   **/
  public AdminIndexTagRequest indexDataSecurityId(UUID indexDataSecurityId) {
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
  public AdminIndexTagRequest rankPoints(Integer rankPoints) {
    this.rankPoints = rankPoints;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "rankPoints")
  @NotNull public Integer getRankPoints() {
    return rankPoints;
  }

  @JsonProperty(required = true, value = "rankPoints")
  public void setRankPoints(Integer rankPoints) {
    this.rankPoints = rankPoints;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    AdminIndexTagRequest adminIndexTagRequest = (AdminIndexTagRequest) o;
    return Objects.equals(this.name, adminIndexTagRequest.name) &&
        Objects.equals(this.badgeFilename, adminIndexTagRequest.badgeFilename) &&
        Objects.equals(this.parentTagId, adminIndexTagRequest.parentTagId) &&
        Objects.equals(this.relatedIndexTagId, adminIndexTagRequest.relatedIndexTagId) &&
        Objects.equals(this.relatedCategoryId, adminIndexTagRequest.relatedCategoryId) &&
        Objects.equals(this.categoryId, adminIndexTagRequest.categoryId) &&
        Objects.equals(this.indexDataSecurityId, adminIndexTagRequest.indexDataSecurityId) &&
        Objects.equals(this.rankPoints, adminIndexTagRequest.rankPoints);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, badgeFilename, parentTagId, relatedIndexTagId, relatedCategoryId, categoryId, indexDataSecurityId, rankPoints);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminIndexTagRequest {\n");
    
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    badgeFilename: ").append(toIndentedString(badgeFilename)).append("\n");
    sb.append("    parentTagId: ").append(toIndentedString(parentTagId)).append("\n");
    sb.append("    relatedIndexTagId: ").append(toIndentedString(relatedIndexTagId)).append("\n");
    sb.append("    relatedCategoryId: ").append(toIndentedString(relatedCategoryId)).append("\n");
    sb.append("    categoryId: ").append(toIndentedString(categoryId)).append("\n");
    sb.append("    indexDataSecurityId: ").append(toIndentedString(indexDataSecurityId)).append("\n");
    sb.append("    rankPoints: ").append(toIndentedString(rankPoints)).append("\n");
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

