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
@JsonTypeName("AdminIndexInfoResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-28T09:55:45.628446600+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminIndexInfoResponse   {
  private UUID id;
  private String name;
  private UUID indexDataSecurityId;
  private Boolean baseInfo;
  private Integer viewOrder;

  public AdminIndexInfoResponse() {
  }

  @JsonCreator
  public AdminIndexInfoResponse(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "name") String name,
    @JsonProperty(required = true, value = "baseInfo") Boolean baseInfo
  ) {
    this.id = id;
    this.name = name;
    this.baseInfo = baseInfo;
  }

  /**
   **/
  public AdminIndexInfoResponse id(UUID id) {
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
  public AdminIndexInfoResponse name(String name) {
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
  public AdminIndexInfoResponse indexDataSecurityId(UUID indexDataSecurityId) {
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
  public AdminIndexInfoResponse baseInfo(Boolean baseInfo) {
    this.baseInfo = baseInfo;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "baseInfo")
  @NotNull public Boolean getBaseInfo() {
    return baseInfo;
  }

  @JsonProperty(required = true, value = "baseInfo")
  public void setBaseInfo(Boolean baseInfo) {
    this.baseInfo = baseInfo;
  }

  /**
   **/
  public AdminIndexInfoResponse viewOrder(Integer viewOrder) {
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
    AdminIndexInfoResponse adminIndexInfoResponse = (AdminIndexInfoResponse) o;
    return Objects.equals(this.id, adminIndexInfoResponse.id) &&
        Objects.equals(this.name, adminIndexInfoResponse.name) &&
        Objects.equals(this.indexDataSecurityId, adminIndexInfoResponse.indexDataSecurityId) &&
        Objects.equals(this.baseInfo, adminIndexInfoResponse.baseInfo) &&
        Objects.equals(this.viewOrder, adminIndexInfoResponse.viewOrder);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, name, indexDataSecurityId, baseInfo, viewOrder);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminIndexInfoResponse {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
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

