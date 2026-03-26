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
@JsonTypeName("AdminIndexEventRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-26T11:33:53.463071900+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminIndexEventRequest   {
  private String name;
  private String defaultAddress;
  private UUID defaultDomainId;
  private UUID defaultHostTitleId;
  private Integer xp;

  public AdminIndexEventRequest() {
  }

  @JsonCreator
  public AdminIndexEventRequest(
    @JsonProperty(required = true, value = "name") String name,
    @JsonProperty(required = true, value = "xp") Integer xp
  ) {
    this.name = name;
    this.xp = xp;
  }

  /**
   **/
  public AdminIndexEventRequest name(String name) {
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
  public AdminIndexEventRequest defaultAddress(String defaultAddress) {
    this.defaultAddress = defaultAddress;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("defaultAddress")
  public String getDefaultAddress() {
    return defaultAddress;
  }

  @JsonProperty("defaultAddress")
  public void setDefaultAddress(String defaultAddress) {
    this.defaultAddress = defaultAddress;
  }

  /**
   **/
  public AdminIndexEventRequest defaultDomainId(UUID defaultDomainId) {
    this.defaultDomainId = defaultDomainId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("defaultDomainId")
  public UUID getDefaultDomainId() {
    return defaultDomainId;
  }

  @JsonProperty("defaultDomainId")
  public void setDefaultDomainId(UUID defaultDomainId) {
    this.defaultDomainId = defaultDomainId;
  }

  /**
   **/
  public AdminIndexEventRequest defaultHostTitleId(UUID defaultHostTitleId) {
    this.defaultHostTitleId = defaultHostTitleId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("defaultHostTitleId")
  public UUID getDefaultHostTitleId() {
    return defaultHostTitleId;
  }

  @JsonProperty("defaultHostTitleId")
  public void setDefaultHostTitleId(UUID defaultHostTitleId) {
    this.defaultHostTitleId = defaultHostTitleId;
  }

  /**
   **/
  public AdminIndexEventRequest xp(Integer xp) {
    this.xp = xp;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "xp")
  @NotNull public Integer getXp() {
    return xp;
  }

  @JsonProperty(required = true, value = "xp")
  public void setXp(Integer xp) {
    this.xp = xp;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    AdminIndexEventRequest adminIndexEventRequest = (AdminIndexEventRequest) o;
    return Objects.equals(this.name, adminIndexEventRequest.name) &&
        Objects.equals(this.defaultAddress, adminIndexEventRequest.defaultAddress) &&
        Objects.equals(this.defaultDomainId, adminIndexEventRequest.defaultDomainId) &&
        Objects.equals(this.defaultHostTitleId, adminIndexEventRequest.defaultHostTitleId) &&
        Objects.equals(this.xp, adminIndexEventRequest.xp);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, defaultAddress, defaultDomainId, defaultHostTitleId, xp);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminIndexEventRequest {\n");
    
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    defaultAddress: ").append(toIndentedString(defaultAddress)).append("\n");
    sb.append("    defaultDomainId: ").append(toIndentedString(defaultDomainId)).append("\n");
    sb.append("    defaultHostTitleId: ").append(toIndentedString(defaultHostTitleId)).append("\n");
    sb.append("    xp: ").append(toIndentedString(xp)).append("\n");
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

