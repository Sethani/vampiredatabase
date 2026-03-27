package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.InfoFilter;
import nl.sol.vampiredatabase.generated.model.TagFilter;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Filters that decide which people are included in the result set.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Filters that decide which people are included in the result set.")
@JsonTypeName("PersonSearchFilters")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T21:23:08.679104400+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonSearchFilters   {
  private UUID id;
  private String anyData;
  private @Valid List<@Valid InfoFilter> infos = new ArrayList<>();
  private @Valid List<@Valid TagFilter> tags = new ArrayList<>();

  public PersonSearchFilters() {
  }

  /**
   **/
  public PersonSearchFilters id(UUID id) {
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
   * Broad text search across the person&#39;s own info values and the info values of people connected through tag relations. 
   **/
  public PersonSearchFilters anyData(String anyData) {
    this.anyData = anyData;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "Broad text search across the person's own info values and the info values of people connected through tag relations. ")
  @JsonProperty("anyData")
  public String getAnyData() {
    return anyData;
  }

  @JsonProperty("anyData")
  public void setAnyData(String anyData) {
    this.anyData = anyData;
  }

  /**
   **/
  public PersonSearchFilters infos(List<@Valid InfoFilter> infos) {
    this.infos = infos;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("infos")
  @Valid public List<@Valid InfoFilter> getInfos() {
    return infos;
  }

  @JsonProperty("infos")
  public void setInfos(List<@Valid InfoFilter> infos) {
    this.infos = infos;
  }

  public PersonSearchFilters addInfosItem(InfoFilter infosItem) {
    if (this.infos == null) {
      this.infos = new ArrayList<>();
    }

    this.infos.add(infosItem);
    return this;
  }

  public PersonSearchFilters removeInfosItem(InfoFilter infosItem) {
    if (infosItem != null && this.infos != null) {
      this.infos.remove(infosItem);
    }

    return this;
  }
  /**
   **/
  public PersonSearchFilters tags(List<@Valid TagFilter> tags) {
    this.tags = tags;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("tags")
  @Valid public List<@Valid TagFilter> getTags() {
    return tags;
  }

  @JsonProperty("tags")
  public void setTags(List<@Valid TagFilter> tags) {
    this.tags = tags;
  }

  public PersonSearchFilters addTagsItem(TagFilter tagsItem) {
    if (this.tags == null) {
      this.tags = new ArrayList<>();
    }

    this.tags.add(tagsItem);
    return this;
  }

  public PersonSearchFilters removeTagsItem(TagFilter tagsItem) {
    if (tagsItem != null && this.tags != null) {
      this.tags.remove(tagsItem);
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
    PersonSearchFilters personSearchFilters = (PersonSearchFilters) o;
    return Objects.equals(this.id, personSearchFilters.id) &&
        Objects.equals(this.anyData, personSearchFilters.anyData) &&
        Objects.equals(this.infos, personSearchFilters.infos) &&
        Objects.equals(this.tags, personSearchFilters.tags);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, anyData, infos, tags);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonSearchFilters {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    anyData: ").append(toIndentedString(anyData)).append("\n");
    sb.append("    infos: ").append(toIndentedString(infos)).append("\n");
    sb.append("    tags: ").append(toIndentedString(tags)).append("\n");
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

