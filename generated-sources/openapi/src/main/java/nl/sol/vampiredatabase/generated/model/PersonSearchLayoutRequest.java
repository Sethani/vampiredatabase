package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.PersonSort;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("PersonSearchLayoutRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T16:05:34.450893300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonSearchLayoutRequest   {
  private String name;
  private Boolean sharedLayout = false;
  private Boolean defaultLayout = false;
  private Boolean globalDefaultLayout = false;
  private Boolean showBadges = false;
  private @Valid List<UUID> infoIndexIds = new ArrayList<>();
  private @Valid List<UUID> tagCategoryIds = new ArrayList<>();
  private PersonSort sort;

  public PersonSearchLayoutRequest() {
  }

  @JsonCreator
  public PersonSearchLayoutRequest(
    @JsonProperty(required = true, value = "name") String name
  ) {
    this.name = name;
  }

  /**
   **/
  public PersonSearchLayoutRequest name(String name) {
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
  public PersonSearchLayoutRequest sharedLayout(Boolean sharedLayout) {
    this.sharedLayout = sharedLayout;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("sharedLayout")
  public Boolean getSharedLayout() {
    return sharedLayout;
  }

  @JsonProperty("sharedLayout")
  public void setSharedLayout(Boolean sharedLayout) {
    this.sharedLayout = sharedLayout;
  }

  /**
   **/
  public PersonSearchLayoutRequest defaultLayout(Boolean defaultLayout) {
    this.defaultLayout = defaultLayout;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("defaultLayout")
  public Boolean getDefaultLayout() {
    return defaultLayout;
  }

  @JsonProperty("defaultLayout")
  public void setDefaultLayout(Boolean defaultLayout) {
    this.defaultLayout = defaultLayout;
  }

  /**
   **/
  public PersonSearchLayoutRequest globalDefaultLayout(Boolean globalDefaultLayout) {
    this.globalDefaultLayout = globalDefaultLayout;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("globalDefaultLayout")
  public Boolean getGlobalDefaultLayout() {
    return globalDefaultLayout;
  }

  @JsonProperty("globalDefaultLayout")
  public void setGlobalDefaultLayout(Boolean globalDefaultLayout) {
    this.globalDefaultLayout = globalDefaultLayout;
  }

  /**
   **/
  public PersonSearchLayoutRequest showBadges(Boolean showBadges) {
    this.showBadges = showBadges;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("showBadges")
  public Boolean getShowBadges() {
    return showBadges;
  }

  @JsonProperty("showBadges")
  public void setShowBadges(Boolean showBadges) {
    this.showBadges = showBadges;
  }

  /**
   **/
  public PersonSearchLayoutRequest infoIndexIds(List<UUID> infoIndexIds) {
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

  public PersonSearchLayoutRequest addInfoIndexIdsItem(UUID infoIndexIdsItem) {
    if (this.infoIndexIds == null) {
      this.infoIndexIds = new ArrayList<>();
    }

    this.infoIndexIds.add(infoIndexIdsItem);
    return this;
  }

  public PersonSearchLayoutRequest removeInfoIndexIdsItem(UUID infoIndexIdsItem) {
    if (infoIndexIdsItem != null && this.infoIndexIds != null) {
      this.infoIndexIds.remove(infoIndexIdsItem);
    }

    return this;
  }
  /**
   **/
  public PersonSearchLayoutRequest tagCategoryIds(List<UUID> tagCategoryIds) {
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

  public PersonSearchLayoutRequest addTagCategoryIdsItem(UUID tagCategoryIdsItem) {
    if (this.tagCategoryIds == null) {
      this.tagCategoryIds = new ArrayList<>();
    }

    this.tagCategoryIds.add(tagCategoryIdsItem);
    return this;
  }

  public PersonSearchLayoutRequest removeTagCategoryIdsItem(UUID tagCategoryIdsItem) {
    if (tagCategoryIdsItem != null && this.tagCategoryIds != null) {
      this.tagCategoryIds.remove(tagCategoryIdsItem);
    }

    return this;
  }
  /**
   **/
  public PersonSearchLayoutRequest sort(PersonSort sort) {
    this.sort = sort;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("sort")
  @Valid public PersonSort getSort() {
    return sort;
  }

  @JsonProperty("sort")
  public void setSort(PersonSort sort) {
    this.sort = sort;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PersonSearchLayoutRequest personSearchLayoutRequest = (PersonSearchLayoutRequest) o;
    return Objects.equals(this.name, personSearchLayoutRequest.name) &&
        Objects.equals(this.sharedLayout, personSearchLayoutRequest.sharedLayout) &&
        Objects.equals(this.defaultLayout, personSearchLayoutRequest.defaultLayout) &&
        Objects.equals(this.globalDefaultLayout, personSearchLayoutRequest.globalDefaultLayout) &&
        Objects.equals(this.showBadges, personSearchLayoutRequest.showBadges) &&
        Objects.equals(this.infoIndexIds, personSearchLayoutRequest.infoIndexIds) &&
        Objects.equals(this.tagCategoryIds, personSearchLayoutRequest.tagCategoryIds) &&
        Objects.equals(this.sort, personSearchLayoutRequest.sort);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, sharedLayout, defaultLayout, globalDefaultLayout, showBadges, infoIndexIds, tagCategoryIds, sort);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonSearchLayoutRequest {\n");
    
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    sharedLayout: ").append(toIndentedString(sharedLayout)).append("\n");
    sb.append("    defaultLayout: ").append(toIndentedString(defaultLayout)).append("\n");
    sb.append("    globalDefaultLayout: ").append(toIndentedString(globalDefaultLayout)).append("\n");
    sb.append("    showBadges: ").append(toIndentedString(showBadges)).append("\n");
    sb.append("    infoIndexIds: ").append(toIndentedString(infoIndexIds)).append("\n");
    sb.append("    tagCategoryIds: ").append(toIndentedString(tagCategoryIds)).append("\n");
    sb.append("    sort: ").append(toIndentedString(sort)).append("\n");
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

