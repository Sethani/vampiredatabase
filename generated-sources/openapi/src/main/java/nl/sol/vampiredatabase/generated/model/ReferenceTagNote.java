package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.Edit;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("ReferenceTagNote")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-04-07T12:30:05.329091+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class ReferenceTagNote   {
  private UUID id;
  private String value;
  private Boolean privacyInd;
  private Edit lastEdit;

  public ReferenceTagNote() {
  }

  @JsonCreator
  public ReferenceTagNote(
    @JsonProperty(required = true, value = "id") UUID id
  ) {
    this.id = id;
  }

  /**
   **/
  public ReferenceTagNote id(UUID id) {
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
  public ReferenceTagNote value(String value) {
    this.value = value;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("value")
  public String getValue() {
    return value;
  }

  @JsonProperty("value")
  public void setValue(String value) {
    this.value = value;
  }

  /**
   **/
  public ReferenceTagNote privacyInd(Boolean privacyInd) {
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
  public ReferenceTagNote lastEdit(Edit lastEdit) {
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


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    ReferenceTagNote referenceTagNote = (ReferenceTagNote) o;
    return Objects.equals(this.id, referenceTagNote.id) &&
        Objects.equals(this.value, referenceTagNote.value) &&
        Objects.equals(this.privacyInd, referenceTagNote.privacyInd) &&
        Objects.equals(this.lastEdit, referenceTagNote.lastEdit);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, value, privacyInd, lastEdit);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class ReferenceTagNote {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    value: ").append(toIndentedString(value)).append("\n");
    sb.append("    privacyInd: ").append(toIndentedString(privacyInd)).append("\n");
    sb.append("    lastEdit: ").append(toIndentedString(lastEdit)).append("\n");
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

