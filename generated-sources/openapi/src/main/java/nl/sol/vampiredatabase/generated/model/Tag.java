package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.Edit;
import nl.sol.vampiredatabase.generated.model.TagTarget;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * A current title/tag on a person. &#x60;id&#x60; is the tag aggregate id that can be used for delete operations. &#x60;target&#x60; describes the direct thing this title points at when known. &#x60;children&#x60; contains reverse-linked titles such as an Elder&#39;s Ancilla or a Sire&#39;s Childer. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="A current title/tag on a person. `id` is the tag aggregate id that can be used for delete operations. `target` describes the direct thing this title points at when known. `children` contains reverse-linked titles such as an Elder's Ancilla or a Sire's Childer. ")
@JsonTypeName("Tag")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-04-07T12:30:05.329091+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class Tag   {
  private UUID id;
  private UUID indexId;
  private String name;
  private TagTarget target;
  private UUID indexDataSecurityId;
  private Boolean currentInd;
  private Boolean privacyInd;
  private Edit lastEdit;
  private @Valid List<@Valid Tag> children = new ArrayList<>();

  public Tag() {
  }

  @JsonCreator
  public Tag(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "indexId") UUID indexId,
    @JsonProperty(required = true, value = "name") String name,
    @JsonProperty(required = true, value = "currentInd") Boolean currentInd,
    @JsonProperty(required = true, value = "privacyInd") Boolean privacyInd
  ) {
    this.id = id;
    this.indexId = indexId;
    this.name = name;
    this.currentInd = currentInd;
    this.privacyInd = privacyInd;
  }

  /**
   **/
  public Tag id(UUID id) {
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
  public Tag indexId(UUID indexId) {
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
  public Tag name(String name) {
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
  public Tag target(TagTarget target) {
    this.target = target;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("target")
  @Valid public TagTarget getTarget() {
    return target;
  }

  @JsonProperty("target")
  public void setTarget(TagTarget target) {
    this.target = target;
  }

  /**
   **/
  public Tag indexDataSecurityId(UUID indexDataSecurityId) {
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
  public Tag currentInd(Boolean currentInd) {
    this.currentInd = currentInd;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "currentInd")
  @NotNull public Boolean getCurrentInd() {
    return currentInd;
  }

  @JsonProperty(required = true, value = "currentInd")
  public void setCurrentInd(Boolean currentInd) {
    this.currentInd = currentInd;
  }

  /**
   **/
  public Tag privacyInd(Boolean privacyInd) {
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
  public Tag lastEdit(Edit lastEdit) {
    this.lastEdit = lastEdit;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("lastEdit")
  @Valid public Edit getLastEdit() {
    return lastEdit;
  }

  @JsonProperty("lastEdit")
  public void setLastEdit(Edit lastEdit) {
    this.lastEdit = lastEdit;
  }

  /**
   **/
  public Tag children(List<@Valid Tag> children) {
    this.children = children;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("children")
  @Valid public List<@Valid Tag> getChildren() {
    return children;
  }

  @JsonProperty("children")
  public void setChildren(List<@Valid Tag> children) {
    this.children = children;
  }

  public Tag addChildrenItem(Tag childrenItem) {
    if (this.children == null) {
      this.children = new ArrayList<>();
    }

    this.children.add(childrenItem);
    return this;
  }

  public Tag removeChildrenItem(Tag childrenItem) {
    if (childrenItem != null && this.children != null) {
      this.children.remove(childrenItem);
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
    Tag tag = (Tag) o;
    return Objects.equals(this.id, tag.id) &&
        Objects.equals(this.indexId, tag.indexId) &&
        Objects.equals(this.name, tag.name) &&
        Objects.equals(this.target, tag.target) &&
        Objects.equals(this.indexDataSecurityId, tag.indexDataSecurityId) &&
        Objects.equals(this.currentInd, tag.currentInd) &&
        Objects.equals(this.privacyInd, tag.privacyInd) &&
        Objects.equals(this.lastEdit, tag.lastEdit) &&
        Objects.equals(this.children, tag.children);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, indexId, name, target, indexDataSecurityId, currentInd, privacyInd, lastEdit, children);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class Tag {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    target: ").append(toIndentedString(target)).append("\n");
    sb.append("    indexDataSecurityId: ").append(toIndentedString(indexDataSecurityId)).append("\n");
    sb.append("    currentInd: ").append(toIndentedString(currentInd)).append("\n");
    sb.append("    privacyInd: ").append(toIndentedString(privacyInd)).append("\n");
    sb.append("    lastEdit: ").append(toIndentedString(lastEdit)).append("\n");
    sb.append("    children: ").append(toIndentedString(children)).append("\n");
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

