package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.ReferenceTagNote;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("ReferenceTagDetails")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T16:26:17.543884300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class ReferenceTagDetails   {
  private UUID id;
  private String displayName;
  private @Valid List<@Valid ReferenceTagNote> notes = new ArrayList<>();

  public ReferenceTagDetails() {
  }

  @JsonCreator
  public ReferenceTagDetails(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "displayName") String displayName,
    @JsonProperty(required = true, value = "notes") List<@Valid ReferenceTagNote> notes
  ) {
    this.id = id;
    this.displayName = displayName;
    this.notes = notes;
  }

  /**
   **/
  public ReferenceTagDetails id(UUID id) {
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
  public ReferenceTagDetails displayName(String displayName) {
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
   **/
  public ReferenceTagDetails notes(List<@Valid ReferenceTagNote> notes) {
    this.notes = notes;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "notes")
  @NotNull @Valid public List<@Valid ReferenceTagNote> getNotes() {
    return notes;
  }

  @JsonProperty(required = true, value = "notes")
  public void setNotes(List<@Valid ReferenceTagNote> notes) {
    this.notes = notes;
  }

  public ReferenceTagDetails addNotesItem(ReferenceTagNote notesItem) {
    if (this.notes == null) {
      this.notes = new ArrayList<>();
    }

    this.notes.add(notesItem);
    return this;
  }

  public ReferenceTagDetails removeNotesItem(ReferenceTagNote notesItem) {
    if (notesItem != null && this.notes != null) {
      this.notes.remove(notesItem);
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
    ReferenceTagDetails referenceTagDetails = (ReferenceTagDetails) o;
    return Objects.equals(this.id, referenceTagDetails.id) &&
        Objects.equals(this.displayName, referenceTagDetails.displayName) &&
        Objects.equals(this.notes, referenceTagDetails.notes);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, displayName, notes);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class ReferenceTagDetails {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    notes: ").append(toIndentedString(notes)).append("\n");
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

