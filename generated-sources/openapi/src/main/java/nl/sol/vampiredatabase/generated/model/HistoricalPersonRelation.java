package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.Edit;
import nl.sol.vampiredatabase.generated.model.HistoricalInfo;
import nl.sol.vampiredatabase.generated.model.HistoricalPerson;
import nl.sol.vampiredatabase.generated.model.HistoricalTag;
import nl.sol.vampiredatabase.generated.model.PersonReference;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Either a lightweight person reference or a recursively expanded historical person object.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Either a lightweight person reference or a recursively expanded historical person object.")
@JsonTypeName("HistoricalPersonRelation")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-28T09:55:45.628446600+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class HistoricalPersonRelation   {
  private UUID id;
  private String displayName;
  private Integer level;
  private @Valid List<@Valid HistoricalInfo> infos = new ArrayList<>();
  private @Valid List<@Valid HistoricalTag> tags = new ArrayList<>();
  private Edit lastEdit;
  private Edit nextEdit;
  private Boolean isFirst;

  public HistoricalPersonRelation() {
  }

  @JsonCreator
  public HistoricalPersonRelation(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "displayName") String displayName,
    @JsonProperty(required = true, value = "level") Integer level,
    @JsonProperty(required = true, value = "infos") List<@Valid HistoricalInfo> infos,
    @JsonProperty(required = true, value = "tags") List<@Valid HistoricalTag> tags,
    @JsonProperty(required = true, value = "lastEdit") Edit lastEdit,
    @JsonProperty(required = true, value = "isFirst") Boolean isFirst
  ) {
    this.id = id;
    this.displayName = displayName;
    this.level = level;
    this.infos = infos;
    this.tags = tags;
    this.lastEdit = lastEdit;
    this.isFirst = isFirst;
  }

  /**
   **/
  public HistoricalPersonRelation id(UUID id) {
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
  public HistoricalPersonRelation displayName(String displayName) {
    this.displayName = displayName;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "displayName")
  @NotNull public String getDisplayName() {
    return displayName;
  }

  @JsonProperty(required = true, value = "displayName")
  public void setDisplayName(String displayName) {
    this.displayName = displayName;
  }

  /**
   * minimum: 0
   **/
  public HistoricalPersonRelation level(Integer level) {
    this.level = level;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "level")
  @NotNull  @Min(0)public Integer getLevel() {
    return level;
  }

  @JsonProperty(required = true, value = "level")
  public void setLevel(Integer level) {
    this.level = level;
  }

  /**
   **/
  public HistoricalPersonRelation infos(List<@Valid HistoricalInfo> infos) {
    this.infos = infos;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "infos")
  @NotNull @Valid public List<@Valid HistoricalInfo> getInfos() {
    return infos;
  }

  @JsonProperty(required = true, value = "infos")
  public void setInfos(List<@Valid HistoricalInfo> infos) {
    this.infos = infos;
  }

  public HistoricalPersonRelation addInfosItem(HistoricalInfo infosItem) {
    if (this.infos == null) {
      this.infos = new ArrayList<>();
    }

    this.infos.add(infosItem);
    return this;
  }

  public HistoricalPersonRelation removeInfosItem(HistoricalInfo infosItem) {
    if (infosItem != null && this.infos != null) {
      this.infos.remove(infosItem);
    }

    return this;
  }
  /**
   **/
  public HistoricalPersonRelation tags(List<@Valid HistoricalTag> tags) {
    this.tags = tags;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "tags")
  @NotNull @Valid public List<@Valid HistoricalTag> getTags() {
    return tags;
  }

  @JsonProperty(required = true, value = "tags")
  public void setTags(List<@Valid HistoricalTag> tags) {
    this.tags = tags;
  }

  public HistoricalPersonRelation addTagsItem(HistoricalTag tagsItem) {
    if (this.tags == null) {
      this.tags = new ArrayList<>();
    }

    this.tags.add(tagsItem);
    return this;
  }

  public HistoricalPersonRelation removeTagsItem(HistoricalTag tagsItem) {
    if (tagsItem != null && this.tags != null) {
      this.tags.remove(tagsItem);
    }

    return this;
  }
  /**
   **/
  public HistoricalPersonRelation lastEdit(Edit lastEdit) {
    this.lastEdit = lastEdit;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "lastEdit")
  @NotNull @Valid public Edit getLastEdit() {
    return lastEdit;
  }

  @JsonProperty(required = true, value = "lastEdit")
  public void setLastEdit(Edit lastEdit) {
    this.lastEdit = lastEdit;
  }

  /**
   **/
  public HistoricalPersonRelation nextEdit(Edit nextEdit) {
    this.nextEdit = nextEdit;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("nextEdit")
  @Valid public Edit getNextEdit() {
    return nextEdit;
  }

  @JsonProperty("nextEdit")
  public void setNextEdit(Edit nextEdit) {
    this.nextEdit = nextEdit;
  }

  /**
   **/
  public HistoricalPersonRelation isFirst(Boolean isFirst) {
    this.isFirst = isFirst;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "isFirst")
  @NotNull public Boolean getIsFirst() {
    return isFirst;
  }

  @JsonProperty(required = true, value = "isFirst")
  public void setIsFirst(Boolean isFirst) {
    this.isFirst = isFirst;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    HistoricalPersonRelation historicalPersonRelation = (HistoricalPersonRelation) o;
    return Objects.equals(this.id, historicalPersonRelation.id) &&
        Objects.equals(this.displayName, historicalPersonRelation.displayName) &&
        Objects.equals(this.level, historicalPersonRelation.level) &&
        Objects.equals(this.infos, historicalPersonRelation.infos) &&
        Objects.equals(this.tags, historicalPersonRelation.tags) &&
        Objects.equals(this.lastEdit, historicalPersonRelation.lastEdit) &&
        Objects.equals(this.nextEdit, historicalPersonRelation.nextEdit) &&
        Objects.equals(this.isFirst, historicalPersonRelation.isFirst);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, displayName, level, infos, tags, lastEdit, nextEdit, isFirst);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class HistoricalPersonRelation {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    level: ").append(toIndentedString(level)).append("\n");
    sb.append("    infos: ").append(toIndentedString(infos)).append("\n");
    sb.append("    tags: ").append(toIndentedString(tags)).append("\n");
    sb.append("    lastEdit: ").append(toIndentedString(lastEdit)).append("\n");
    sb.append("    nextEdit: ").append(toIndentedString(nextEdit)).append("\n");
    sb.append("    isFirst: ").append(toIndentedString(isFirst)).append("\n");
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

