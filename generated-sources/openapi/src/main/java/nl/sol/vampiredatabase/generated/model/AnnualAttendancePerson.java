package nl.sol.vampiredatabase.generated.model;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("AnnualAttendancePerson")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", comments = "Generator version: 7.28.0")
public class AnnualAttendancePerson   {
  private UUID entityId;
  private String displayName;
  private Integer total;
  private Set<UUID> attendedEventIds = new LinkedHashSet<>();

  public AnnualAttendancePerson() {
  }

  @JsonCreator
  public AnnualAttendancePerson(
    @JsonProperty(required = true, value = "entityId") UUID entityId,
    @JsonProperty(required = true, value = "displayName") String displayName,
    @JsonProperty(required = true, value = "total") Integer total,
    @JsonProperty(required = true, value = "attendedEventIds") Set<UUID> attendedEventIds
  ) {
    this.entityId = entityId;
    this.displayName = displayName;
    this.total = total;
    this.attendedEventIds = attendedEventIds;
  }

  /**
   **/
  public AnnualAttendancePerson entityId(UUID entityId) {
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
  public AnnualAttendancePerson displayName(String displayName) {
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
  public AnnualAttendancePerson total(Integer total) {
    this.total = total;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "total")
  @NotNull  @Min(0)public Integer getTotal() {
    return total;
  }

  @JsonProperty(required = true, value = "total")
  public void setTotal(Integer total) {
    this.total = total;
  }

  /**
   **/
  public AnnualAttendancePerson attendedEventIds(Set<UUID> attendedEventIds) {
    this.attendedEventIds = attendedEventIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "attendedEventIds")
  @NotNull public Set<UUID> getAttendedEventIds() {
    return attendedEventIds;
  }

  @JsonProperty(required = true, value = "attendedEventIds")
  @JsonDeserialize(as = LinkedHashSet.class)
  public void setAttendedEventIds(Set<UUID> attendedEventIds) {
    this.attendedEventIds = attendedEventIds;
  }

  public AnnualAttendancePerson addAttendedEventIdsItem(UUID attendedEventIdsItem) {
    if (this.attendedEventIds == null) {
      this.attendedEventIds = new LinkedHashSet<>();
    }

    this.attendedEventIds.add(attendedEventIdsItem);
    return this;
  }

  public AnnualAttendancePerson removeAttendedEventIdsItem(UUID attendedEventIdsItem) {
    if (attendedEventIdsItem != null && this.attendedEventIds != null) {
      this.attendedEventIds.remove(attendedEventIdsItem);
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
    AnnualAttendancePerson annualAttendancePerson = (AnnualAttendancePerson) o;
    return Objects.equals(this.entityId, annualAttendancePerson.entityId) &&
        Objects.equals(this.displayName, annualAttendancePerson.displayName) &&
        Objects.equals(this.total, annualAttendancePerson.total) &&
        Objects.equals(this.attendedEventIds, annualAttendancePerson.attendedEventIds);
  }

  @Override
  public int hashCode() {
    return Objects.hash(entityId, displayName, total, attendedEventIds);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AnnualAttendancePerson {\n");
    
    sb.append("    entityId: ").append(toIndentedString(entityId)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    total: ").append(toIndentedString(total)).append("\n");
    sb.append("    attendedEventIds: ").append(toIndentedString(attendedEventIds)).append("\n");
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
