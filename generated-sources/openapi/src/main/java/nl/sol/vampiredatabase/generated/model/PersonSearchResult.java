package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.SearchInfo;
import nl.sol.vampiredatabase.generated.model.SearchTag;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * A compact person row shaped according to the requested search projection. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="A compact person row shaped according to the requested search projection. ")
@JsonTypeName("PersonSearchResult")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T12:46:51.992376600+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonSearchResult   {
  private UUID id;
  private @Valid List<@Valid SearchInfo> infos = new ArrayList<>();
  private @Valid List<@Valid SearchTag> tags = new ArrayList<>();

  public PersonSearchResult() {
  }

  @JsonCreator
  public PersonSearchResult(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "infos") List<@Valid SearchInfo> infos,
    @JsonProperty(required = true, value = "tags") List<@Valid SearchTag> tags
  ) {
    this.id = id;
    this.infos = infos;
    this.tags = tags;
  }

  /**
   **/
  public PersonSearchResult id(UUID id) {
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
  public PersonSearchResult infos(List<@Valid SearchInfo> infos) {
    this.infos = infos;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "infos")
  @NotNull @Valid public List<@Valid SearchInfo> getInfos() {
    return infos;
  }

  @JsonProperty(required = true, value = "infos")
  public void setInfos(List<@Valid SearchInfo> infos) {
    this.infos = infos;
  }

  public PersonSearchResult addInfosItem(SearchInfo infosItem) {
    if (this.infos == null) {
      this.infos = new ArrayList<>();
    }

    this.infos.add(infosItem);
    return this;
  }

  public PersonSearchResult removeInfosItem(SearchInfo infosItem) {
    if (infosItem != null && this.infos != null) {
      this.infos.remove(infosItem);
    }

    return this;
  }
  /**
   **/
  public PersonSearchResult tags(List<@Valid SearchTag> tags) {
    this.tags = tags;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "tags")
  @NotNull @Valid public List<@Valid SearchTag> getTags() {
    return tags;
  }

  @JsonProperty(required = true, value = "tags")
  public void setTags(List<@Valid SearchTag> tags) {
    this.tags = tags;
  }

  public PersonSearchResult addTagsItem(SearchTag tagsItem) {
    if (this.tags == null) {
      this.tags = new ArrayList<>();
    }

    this.tags.add(tagsItem);
    return this;
  }

  public PersonSearchResult removeTagsItem(SearchTag tagsItem) {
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
    PersonSearchResult personSearchResult = (PersonSearchResult) o;
    return Objects.equals(this.id, personSearchResult.id) &&
        Objects.equals(this.infos, personSearchResult.infos) &&
        Objects.equals(this.tags, personSearchResult.tags);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, infos, tags);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonSearchResult {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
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

