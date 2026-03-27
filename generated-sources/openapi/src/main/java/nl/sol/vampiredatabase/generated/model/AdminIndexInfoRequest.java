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
@JsonTypeName("AdminIndexInfoRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T17:21:37.771709200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminIndexInfoRequest   {
  private String name;
  private UUID indexDataSecurityId;
  private Boolean baseInfo;
  private Integer viewOrder;

  public AdminIndexInfoRequest() {
  }

  @JsonCreator
  public AdminIndexInfoRequest(
    @JsonProperty(required = true, value = "name") String name
  ) {
    this.name = name;
  }

  /**
   **/
  public AdminIndexInfoRequest name(String name) {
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
  public AdminIndexInfoRequest indexDataSecurityId(UUID indexDataSecurityId) {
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
  public AdminIndexInfoRequest baseInfo(Boolean baseInfo) {
    this.baseInfo = baseInfo;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("baseInfo")
  public Boolean getBaseInfo() {
    return baseInfo;
  }

  @JsonProperty("baseInfo")
  public void setBaseInfo(Boolean baseInfo) {
    this.baseInfo = baseInfo;
  }

  /**
   **/
  public AdminIndexInfoRequest viewOrder(Integer viewOrder) {
    this.viewOrder = viewOrder;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("viewOrder")
  public Integer getViewOrder() {
    return viewOrder;
  }

  @JsonProperty("viewOrder")
  public void setViewOrder(Integer viewOrder) {
    this.viewOrder = viewOrder;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    AdminIndexInfoRequest adminIndexInfoRequest = (AdminIndexInfoRequest) o;
    return Objects.equals(this.name, adminIndexInfoRequest.name) &&
        Objects.equals(this.indexDataSecurityId, adminIndexInfoRequest.indexDataSecurityId) &&
        Objects.equals(this.baseInfo, adminIndexInfoRequest.baseInfo) &&
        Objects.equals(this.viewOrder, adminIndexInfoRequest.viewOrder);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, indexDataSecurityId, baseInfo, viewOrder);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminIndexInfoRequest {\n");
    
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    indexDataSecurityId: ").append(toIndentedString(indexDataSecurityId)).append("\n");
    sb.append("    baseInfo: ").append(toIndentedString(baseInfo)).append("\n");
    sb.append("    viewOrder: ").append(toIndentedString(viewOrder)).append("\n");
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

