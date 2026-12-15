package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.AnnualAttendanceEvent;
import nl.sol.vampiredatabase.generated.model.AnnualAttendancePeoplePage;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("AnnualAttendanceOverview")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", comments = "Generator version: 7.28.0")
public class AnnualAttendanceOverview   {
  private UUID domainId;
  private Integer year;
  private List<@Valid AnnualAttendanceEvent> events = new ArrayList<>();
  private AnnualAttendancePeoplePage people;

  public AnnualAttendanceOverview() {
  }

  @JsonCreator
  public AnnualAttendanceOverview(
    @JsonProperty(required = true, value = "domainId") UUID domainId,
    @JsonProperty(required = true, value = "year") Integer year,
    @JsonProperty(required = true, value = "events") List<@Valid AnnualAttendanceEvent> events,
    @JsonProperty(required = true, value = "people") AnnualAttendancePeoplePage people
  ) {
    this.domainId = domainId;
    this.year = year;
    this.events = events;
    this.people = people;
  }

  /**
   **/
  public AnnualAttendanceOverview domainId(UUID domainId) {
    this.domainId = domainId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "domainId")
  @NotNull public UUID getDomainId() {
    return domainId;
  }

  @JsonProperty(required = true, value = "domainId")
  public void setDomainId(UUID domainId) {
    this.domainId = domainId;
  }

  /**
   **/
  public AnnualAttendanceOverview year(Integer year) {
    this.year = year;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "year")
  @NotNull public Integer getYear() {
    return year;
  }

  @JsonProperty(required = true, value = "year")
  public void setYear(Integer year) {
    this.year = year;
  }

  /**
   **/
  public AnnualAttendanceOverview events(List<@Valid AnnualAttendanceEvent> events) {
    this.events = events;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "events")
  @NotNull public List<@Valid AnnualAttendanceEvent> getEvents() {
    return events;
  }

  @JsonProperty(required = true, value = "events")
  public void setEvents(List<@Valid AnnualAttendanceEvent> events) {
    this.events = events;
  }

  public AnnualAttendanceOverview addEventsItem(AnnualAttendanceEvent eventsItem) {
    if (this.events == null) {
      this.events = new ArrayList<>();
    }

    this.events.add(eventsItem);
    return this;
  }

  public AnnualAttendanceOverview removeEventsItem(AnnualAttendanceEvent eventsItem) {
    if (eventsItem != null && this.events != null) {
      this.events.remove(eventsItem);
    }

    return this;
  }
  /**
   **/
  public AnnualAttendanceOverview people(AnnualAttendancePeoplePage people) {
    this.people = people;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "people")
  @NotNull @Valid public AnnualAttendancePeoplePage getPeople() {
    return people;
  }

  @JsonProperty(required = true, value = "people")
  public void setPeople(AnnualAttendancePeoplePage people) {
    this.people = people;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    AnnualAttendanceOverview annualAttendanceOverview = (AnnualAttendanceOverview) o;
    return Objects.equals(this.domainId, annualAttendanceOverview.domainId) &&
        Objects.equals(this.year, annualAttendanceOverview.year) &&
        Objects.equals(this.events, annualAttendanceOverview.events) &&
        Objects.equals(this.people, annualAttendanceOverview.people);
  }

  @Override
  public int hashCode() {
    return Objects.hash(domainId, year, events, people);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AnnualAttendanceOverview {\n");
    
    sb.append("    domainId: ").append(toIndentedString(domainId)).append("\n");
    sb.append("    year: ").append(toIndentedString(year)).append("\n");
    sb.append("    events: ").append(toIndentedString(events)).append("\n");
    sb.append("    people: ").append(toIndentedString(people)).append("\n");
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
