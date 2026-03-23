package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("Info")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-23T15:49:13.038847400+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class Info   {
  private UUID id;
  private UUID indexId;
  private String value;

  public Info() {
  }

  @JsonCreator
  public Info(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "indexId") UUID indexId,
    @JsonProperty(required = true, value = "value") String value
  ) {
    this.id = id;
    this.indexId = indexId;
    this.value = value;
  }

  /**
   **/
  public Info id(UUID id) {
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
  public Info indexId(UUID indexId) {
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
  public Info value(String value) {
    this.value = value;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "value")
  @NotNull public String getValue() {
    return value;
  }

  @JsonProperty(required = true, value = "value")
  public void setValue(String value) {
    this.value = value;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    Info info = (Info) o;
    return Objects.equals(this.id, info.id) &&
        Objects.equals(this.indexId, info.indexId) &&
        Objects.equals(this.value, info.value);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, indexId, value);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class Info {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    indexId: ").append(toIndentedString(indexId)).append("\n");
    sb.append("    value: ").append(toIndentedString(value)).append("\n");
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

