package nl.sol.vampiredatabase.generated.model;

import java.time.LocalDate;
import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("AnnualAttendanceEvent")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", comments = "Generator version: 7.28.0")
public class AnnualAttendanceEvent   {
  private UUID entityId;
  private String name;
  private LocalDate eventDate;

  public AnnualAttendanceEvent() {
  }

  @JsonCreator
  public AnnualAttendanceEvent(
    @JsonProperty(required = true, value = "entityId") UUID entityId,
    @JsonProperty(required = true, value = "eventDate") LocalDate eventDate
  ) {
    this.entityId = entityId;
    this.eventDate = eventDate;
  }

  /**
   **/
  public AnnualAttendanceEvent entityId(UUID entityId) {
    this.entityId = entityId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "entityId")
  @NotNull public UUID getEntityId() {
    return entityId;
  }

  @JsonProperty(required = true, value = "entityId")
  public void setEntityId(UUID entityId) {
    this.entityId = entityId;
  }

  /**
   **/
  public AnnualAttendanceEvent name(String name) {
    this.name = name;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("name")
  public String getName() {
    return name;
  }

  @JsonProperty("name")
  public void setName(String name) {
    this.name = name;
  }

  /**
   **/
  public AnnualAttendanceEvent eventDate(LocalDate eventDate) {
    this.eventDate = eventDate;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "eventDate")
  @NotNull public LocalDate getEventDate() {
    return eventDate;
  }

  @JsonProperty(required = true, value = "eventDate")
  public void setEventDate(LocalDate eventDate) {
    this.eventDate = eventDate;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    AnnualAttendanceEvent annualAttendanceEvent = (AnnualAttendanceEvent) o;
    return Objects.equals(this.entityId, annualAttendanceEvent.entityId) &&
        Objects.equals(this.name, annualAttendanceEvent.name) &&
        Objects.equals(this.eventDate, annualAttendanceEvent.eventDate);
  }

  @Override
  public int hashCode() {
    return Objects.hash(entityId, name, eventDate);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AnnualAttendanceEvent {\n");
    
    sb.append("    entityId: ").append(toIndentedString(entityId)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    eventDate: ").append(toIndentedString(eventDate)).append("\n");
    sb.append("}");
    return sb.toString();
  }

  /**
   * Convert the given object to string with each line indented by 4 spaces
   * (except the first line).
   */
  private String toIndentedString(Object o) {
    return o == null ? "null" : o.toString().replace("\n", "\n    ");
  }


}
