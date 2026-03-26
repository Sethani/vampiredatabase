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
@JsonTypeName("PersonSearchLayoutResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-26T20:56:48.159672700+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonSearchLayoutResponse   {
  private UUID id;
  private String name;
  private Boolean defaultLayout;
  private @Valid List<UUID> infoIndexIds = new ArrayList<>();
  private @Valid List<UUID> tagCategoryIds = new ArrayList<>();
  private PersonSort sort;

  public PersonSearchLayoutResponse() {
  }

  @JsonCreator
  public PersonSearchLayoutResponse(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "name") String name,
    @JsonProperty(required = true, value = "defaultLayout") Boolean defaultLayout,
    @JsonProperty(required = true, value = "infoIndexIds") List<UUID> infoIndexIds,
    @JsonProperty(required = true, value = "tagCategoryIds") List<UUID> tagCategoryIds
  ) {
    this.id = id;
    this.name = name;
    this.defaultLayout = defaultLayout;
    this.infoIndexIds = infoIndexIds;
    this.tagCategoryIds = tagCategoryIds;
  }

  /**
   **/
  public PersonSearchLayoutResponse id(UUID id) {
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
  public PersonSearchLayoutResponse name(String name) {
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
  public PersonSearchLayoutResponse defaultLayout(Boolean defaultLayout) {
    this.defaultLayout = defaultLayout;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "defaultLayout")
  @NotNull public Boolean getDefaultLayout() {
    return defaultLayout;
  }

  @JsonProperty(required = true, value = "defaultLayout")
  public void setDefaultLayout(Boolean defaultLayout) {
    this.defaultLayout = defaultLayout;
  }

  /**
   **/
  public PersonSearchLayoutResponse infoIndexIds(List<UUID> infoIndexIds) {
    this.infoIndexIds = infoIndexIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "infoIndexIds")
  @NotNull public List<UUID> getInfoIndexIds() {
    return infoIndexIds;
  }

  @JsonProperty(required = true, value = "infoIndexIds")
  public void setInfoIndexIds(List<UUID> infoIndexIds) {
    this.infoIndexIds = infoIndexIds;
  }

  public PersonSearchLayoutResponse addInfoIndexIdsItem(UUID infoIndexIdsItem) {
    if (this.infoIndexIds == null) {
      this.infoIndexIds = new ArrayList<>();
    }

    this.infoIndexIds.add(infoIndexIdsItem);
    return this;
  }

  public PersonSearchLayoutResponse removeInfoIndexIdsItem(UUID infoIndexIdsItem) {
    if (infoIndexIdsItem != null && this.infoIndexIds != null) {
      this.infoIndexIds.remove(infoIndexIdsItem);
    }

    return this;
  }
  /**
   **/
  public PersonSearchLayoutResponse tagCategoryIds(List<UUID> tagCategoryIds) {
    this.tagCategoryIds = tagCategoryIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "tagCategoryIds")
  @NotNull public List<UUID> getTagCategoryIds() {
    return tagCategoryIds;
  }

  @JsonProperty(required = true, value = "tagCategoryIds")
  public void setTagCategoryIds(List<UUID> tagCategoryIds) {
    this.tagCategoryIds = tagCategoryIds;
  }

  public PersonSearchLayoutResponse addTagCategoryIdsItem(UUID tagCategoryIdsItem) {
    if (this.tagCategoryIds == null) {
      this.tagCategoryIds = new ArrayList<>();
    }

    this.tagCategoryIds.add(tagCategoryIdsItem);
    return this;
  }

  public PersonSearchLayoutResponse removeTagCategoryIdsItem(UUID tagCategoryIdsItem) {
    if (tagCategoryIdsItem != null && this.tagCategoryIds != null) {
      this.tagCategoryIds.remove(tagCategoryIdsItem);
    }

    return this;
  }
  /**
   **/
  public PersonSearchLayoutResponse sort(PersonSort sort) {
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
    PersonSearchLayoutResponse personSearchLayoutResponse = (PersonSearchLayoutResponse) o;
    return Objects.equals(this.id, personSearchLayoutResponse.id) &&
        Objects.equals(this.name, personSearchLayoutResponse.name) &&
        Objects.equals(this.defaultLayout, personSearchLayoutResponse.defaultLayout) &&
        Objects.equals(this.infoIndexIds, personSearchLayoutResponse.infoIndexIds) &&
        Objects.equals(this.tagCategoryIds, personSearchLayoutResponse.tagCategoryIds) &&
        Objects.equals(this.sort, personSearchLayoutResponse.sort);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, name, defaultLayout, infoIndexIds, tagCategoryIds, sort);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonSearchLayoutResponse {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    defaultLayout: ").append(toIndentedString(defaultLayout)).append("\n");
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

