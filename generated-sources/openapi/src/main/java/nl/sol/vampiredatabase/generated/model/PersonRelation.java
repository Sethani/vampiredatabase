package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.Info;
import nl.sol.vampiredatabase.generated.model.Person;
import nl.sol.vampiredatabase.generated.model.PersonReference;
import nl.sol.vampiredatabase.generated.model.Tag;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Either a lightweight person reference or a recursively expanded person object.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Either a lightweight person reference or a recursively expanded person object.")
@JsonTypeName("PersonRelation")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-25T23:23:33.485114500+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonRelation   {
  private UUID id;
  private String displayName;
  private Integer level;
  private UUID indexDataSecurityId;
  private Boolean privacyInd;
  private @Valid List<@Valid Info> infos = new ArrayList<>();
  private @Valid List<@Valid Tag> tags = new ArrayList<>();

  public PersonRelation() {
  }

  @JsonCreator
  public PersonRelation(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "displayName") String displayName,
    @JsonProperty(required = true, value = "level") Integer level,
    @JsonProperty(required = true, value = "privacyInd") Boolean privacyInd,
    @JsonProperty(required = true, value = "infos") List<@Valid Info> infos,
    @JsonProperty(required = true, value = "tags") List<@Valid Tag> tags
  ) {
    this.id = id;
    this.displayName = displayName;
    this.level = level;
    this.privacyInd = privacyInd;
    this.infos = infos;
    this.tags = tags;
  }

  /**
   **/
  public PersonRelation id(UUID id) {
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
  public PersonRelation displayName(String displayName) {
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
  public PersonRelation level(Integer level) {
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
  public PersonRelation indexDataSecurityId(UUID indexDataSecurityId) {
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
  public PersonRelation privacyInd(Boolean privacyInd) {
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
  public PersonRelation infos(List<@Valid Info> infos) {
    this.infos = infos;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "infos")
  @NotNull @Valid public List<@Valid Info> getInfos() {
    return infos;
  }

  @JsonProperty(required = true, value = "infos")
  public void setInfos(List<@Valid Info> infos) {
    this.infos = infos;
  }

  public PersonRelation addInfosItem(Info infosItem) {
    if (this.infos == null) {
      this.infos = new ArrayList<>();
    }

    this.infos.add(infosItem);
    return this;
  }

  public PersonRelation removeInfosItem(Info infosItem) {
    if (infosItem != null && this.infos != null) {
      this.infos.remove(infosItem);
    }

    return this;
  }
  /**
   **/
  public PersonRelation tags(List<@Valid Tag> tags) {
    this.tags = tags;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "tags")
  @NotNull @Valid public List<@Valid Tag> getTags() {
    return tags;
  }

  @JsonProperty(required = true, value = "tags")
  public void setTags(List<@Valid Tag> tags) {
    this.tags = tags;
  }

  public PersonRelation addTagsItem(Tag tagsItem) {
    if (this.tags == null) {
      this.tags = new ArrayList<>();
    }

    this.tags.add(tagsItem);
    return this;
  }

  public PersonRelation removeTagsItem(Tag tagsItem) {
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
    PersonRelation personRelation = (PersonRelation) o;
    return Objects.equals(this.id, personRelation.id) &&
        Objects.equals(this.displayName, personRelation.displayName) &&
        Objects.equals(this.level, personRelation.level) &&
        Objects.equals(this.indexDataSecurityId, personRelation.indexDataSecurityId) &&
        Objects.equals(this.privacyInd, personRelation.privacyInd) &&
        Objects.equals(this.infos, personRelation.infos) &&
        Objects.equals(this.tags, personRelation.tags);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, displayName, level, indexDataSecurityId, privacyInd, infos, tags);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonRelation {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    level: ").append(toIndentedString(level)).append("\n");
    sb.append("    indexDataSecurityId: ").append(toIndentedString(indexDataSecurityId)).append("\n");
    sb.append("    privacyInd: ").append(toIndentedString(privacyInd)).append("\n");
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

