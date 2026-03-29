package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.HistoricalTagTarget;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Historical tag value with change highlighting for the latest revision step.
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Historical tag value with change highlighting for the latest revision step.")
@JsonTypeName("HistoricalTag")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T22:44:16.666996200+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class HistoricalTag   {
  private UUID id;
  private String name;
  private Boolean currentInd;
  private HistoricalTagTarget target;
  private @Valid List<@Valid HistoricalTag> children = new ArrayList<>();
  private Boolean wasEditedInLastRevision;

  public HistoricalTag() {
  }

  @JsonCreator
  public HistoricalTag(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "name") String name,
    @JsonProperty(required = true, value = "currentInd") Boolean currentInd,
    @JsonProperty(required = true, value = "wasEditedInLastRevision") Boolean wasEditedInLastRevision
  ) {
    this.id = id;
    this.name = name;
    this.currentInd = currentInd;
    this.wasEditedInLastRevision = wasEditedInLastRevision;
  }

  /**
   **/
  public HistoricalTag id(UUID id) {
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
  public HistoricalTag name(String name) {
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
  public HistoricalTag currentInd(Boolean currentInd) {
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
  public HistoricalTag target(HistoricalTagTarget target) {
    this.target = target;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("target")
  @Valid public HistoricalTagTarget getTarget() {
    return target;
  }

  @JsonProperty("target")
  public void setTarget(HistoricalTagTarget target) {
    this.target = target;
  }

  /**
   **/
  public HistoricalTag children(List<@Valid HistoricalTag> children) {
    this.children = children;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("children")
  @Valid public List<@Valid HistoricalTag> getChildren() {
    return children;
  }

  @JsonProperty("children")
  public void setChildren(List<@Valid HistoricalTag> children) {
    this.children = children;
  }

  public HistoricalTag addChildrenItem(HistoricalTag childrenItem) {
    if (this.children == null) {
      this.children = new ArrayList<>();
    }

    this.children.add(childrenItem);
    return this;
  }

  public HistoricalTag removeChildrenItem(HistoricalTag childrenItem) {
    if (childrenItem != null && this.children != null) {
      this.children.remove(childrenItem);
    }

    return this;
  }
  /**
   **/
  public HistoricalTag wasEditedInLastRevision(Boolean wasEditedInLastRevision) {
    this.wasEditedInLastRevision = wasEditedInLastRevision;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "wasEditedInLastRevision")
  @NotNull public Boolean getWasEditedInLastRevision() {
    return wasEditedInLastRevision;
  }

  @JsonProperty(required = true, value = "wasEditedInLastRevision")
  public void setWasEditedInLastRevision(Boolean wasEditedInLastRevision) {
    this.wasEditedInLastRevision = wasEditedInLastRevision;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    HistoricalTag historicalTag = (HistoricalTag) o;
    return Objects.equals(this.id, historicalTag.id) &&
        Objects.equals(this.name, historicalTag.name) &&
        Objects.equals(this.currentInd, historicalTag.currentInd) &&
        Objects.equals(this.target, historicalTag.target) &&
        Objects.equals(this.children, historicalTag.children) &&
        Objects.equals(this.wasEditedInLastRevision, historicalTag.wasEditedInLastRevision);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, name, currentInd, target, children, wasEditedInLastRevision);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class HistoricalTag {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    currentInd: ").append(toIndentedString(currentInd)).append("\n");
    sb.append("    target: ").append(toIndentedString(target)).append("\n");
    sb.append("    children: ").append(toIndentedString(children)).append("\n");
    sb.append("    wasEditedInLastRevision: ").append(toIndentedString(wasEditedInLastRevision)).append("\n");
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

