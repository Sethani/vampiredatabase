package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("AdminReorderRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T21:23:08.679104400+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminReorderRequest   {
  private @Valid List<UUID> ids = new ArrayList<>();

  public AdminReorderRequest() {
  }

  @JsonCreator
  public AdminReorderRequest(
    @JsonProperty(required = true, value = "ids") List<UUID> ids
  ) {
    this.ids = ids;
  }

  /**
   **/
  public AdminReorderRequest ids(List<UUID> ids) {
    this.ids = ids;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "ids")
  @NotNull public List<UUID> getIds() {
    return ids;
  }

  @JsonProperty(required = true, value = "ids")
  public void setIds(List<UUID> ids) {
    this.ids = ids;
  }

  public AdminReorderRequest addIdsItem(UUID idsItem) {
    if (this.ids == null) {
      this.ids = new ArrayList<>();
    }

    this.ids.add(idsItem);
    return this;
  }

  public AdminReorderRequest removeIdsItem(UUID idsItem) {
    if (idsItem != null && this.ids != null) {
      this.ids.remove(idsItem);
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
    AdminReorderRequest adminReorderRequest = (AdminReorderRequest) o;
    return Objects.equals(this.ids, adminReorderRequest.ids);
  }

  @Override
  public int hashCode() {
    return Objects.hash(ids);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminReorderRequest {\n");
    
    sb.append("    ids: ").append(toIndentedString(ids)).append("\n");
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

