package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.InfoWriteRequest;
import nl.sol.vampiredatabase.generated.model.TagWriteRequest;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Write model for a person aggregate. The person identifier is supplied in the URL, not in this object. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Write model for a person aggregate. The person identifier is supplied in the URL, not in this object. ")
@JsonTypeName("PersonWriteRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T17:21:37.771709200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonWriteRequest   {
  private UUID indexDataSecurityId;
  private Boolean privacyInd = false;
  private @Valid List<@Valid InfoWriteRequest> infos = new ArrayList<>();
  private @Valid List<@Valid TagWriteRequest> tags = new ArrayList<>();

  public PersonWriteRequest() {
  }

  /**
   **/
  public PersonWriteRequest indexDataSecurityId(UUID indexDataSecurityId) {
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
  public PersonWriteRequest privacyInd(Boolean privacyInd) {
    this.privacyInd = privacyInd;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("privacyInd")
  public Boolean getPrivacyInd() {
    return privacyInd;
  }

  @JsonProperty("privacyInd")
  public void setPrivacyInd(Boolean privacyInd) {
    this.privacyInd = privacyInd;
  }

  /**
   **/
  public PersonWriteRequest infos(List<@Valid InfoWriteRequest> infos) {
    this.infos = infos;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("infos")
  @Valid public List<@Valid InfoWriteRequest> getInfos() {
    return infos;
  }

  @JsonProperty("infos")
  public void setInfos(List<@Valid InfoWriteRequest> infos) {
    this.infos = infos;
  }

  public PersonWriteRequest addInfosItem(InfoWriteRequest infosItem) {
    if (this.infos == null) {
      this.infos = new ArrayList<>();
    }

    this.infos.add(infosItem);
    return this;
  }

  public PersonWriteRequest removeInfosItem(InfoWriteRequest infosItem) {
    if (infosItem != null && this.infos != null) {
      this.infos.remove(infosItem);
    }

    return this;
  }
  /**
   **/
  public PersonWriteRequest tags(List<@Valid TagWriteRequest> tags) {
    this.tags = tags;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("tags")
  @Valid public List<@Valid TagWriteRequest> getTags() {
    return tags;
  }

  @JsonProperty("tags")
  public void setTags(List<@Valid TagWriteRequest> tags) {
    this.tags = tags;
  }

  public PersonWriteRequest addTagsItem(TagWriteRequest tagsItem) {
    if (this.tags == null) {
      this.tags = new ArrayList<>();
    }

    this.tags.add(tagsItem);
    return this;
  }

  public PersonWriteRequest removeTagsItem(TagWriteRequest tagsItem) {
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
    PersonWriteRequest personWriteRequest = (PersonWriteRequest) o;
    return Objects.equals(this.indexDataSecurityId, personWriteRequest.indexDataSecurityId) &&
        Objects.equals(this.privacyInd, personWriteRequest.privacyInd) &&
        Objects.equals(this.infos, personWriteRequest.infos) &&
        Objects.equals(this.tags, personWriteRequest.tags);
  }

  @Override
  public int hashCode() {
    return Objects.hash(indexDataSecurityId, privacyInd, infos, tags);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonWriteRequest {\n");
    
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

