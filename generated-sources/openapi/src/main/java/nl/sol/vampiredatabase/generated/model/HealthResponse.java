package nl.sol.vampiredatabase.generated.model;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("HealthResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T18:38:57.170663200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class HealthResponse   {
  private String status;
  private String service;

  public HealthResponse() {
  }

  @JsonCreator
  public HealthResponse(
    @JsonProperty(required = true, value = "status") String status,
    @JsonProperty(required = true, value = "service") String service
  ) {
    this.status = status;
    this.service = service;
  }

  /**
   **/
  public HealthResponse status(String status) {
    this.status = status;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(example = "UP", required = true, description = "")
  @JsonProperty(required = true, value = "status")
  @NotNull public String getStatus() {
    return status;
  }

  @JsonProperty(required = true, value = "status")
  public void setStatus(String status) {
    this.status = status;
  }

  /**
   **/
  public HealthResponse service(String service) {
    this.service = service;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(example = "api", required = true, description = "")
  @JsonProperty(required = true, value = "service")
  @NotNull public String getService() {
    return service;
  }

  @JsonProperty(required = true, value = "service")
  public void setService(String service) {
    this.service = service;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    HealthResponse healthResponse = (HealthResponse) o;
    return Objects.equals(this.status, healthResponse.status) &&
        Objects.equals(this.service, healthResponse.service);
  }

  @Override
  public int hashCode() {
    return Objects.hash(status, service);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class HealthResponse {\n");
    
    sb.append("    status: ").append(toIndentedString(status)).append("\n");
    sb.append("    service: ").append(toIndentedString(service)).append("\n");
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

