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
@JsonTypeName("AdminIndexCategoryRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T17:21:37.771709200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminIndexCategoryRequest   {
  private String name;
  private UUID indexDataSecurityId;
  private Boolean menu = true;
  private Integer viewOrder;

  public AdminIndexCategoryRequest() {
  }

  @JsonCreator
  public AdminIndexCategoryRequest(
    @JsonProperty(required = true, value = "name") String name
  ) {
    this.name = name;
  }

  /**
   **/
  public AdminIndexCategoryRequest name(String name) {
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
  public AdminIndexCategoryRequest indexDataSecurityId(UUID indexDataSecurityId) {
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
  public AdminIndexCategoryRequest menu(Boolean menu) {
    this.menu = menu;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("menu")
  public Boolean getMenu() {
    return menu;
  }

  @JsonProperty("menu")
  public void setMenu(Boolean menu) {
    this.menu = menu;
  }

  /**
   **/
  public AdminIndexCategoryRequest viewOrder(Integer viewOrder) {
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
    AdminIndexCategoryRequest adminIndexCategoryRequest = (AdminIndexCategoryRequest) o;
    return Objects.equals(this.name, adminIndexCategoryRequest.name) &&
        Objects.equals(this.indexDataSecurityId, adminIndexCategoryRequest.indexDataSecurityId) &&
        Objects.equals(this.menu, adminIndexCategoryRequest.menu) &&
        Objects.equals(this.viewOrder, adminIndexCategoryRequest.viewOrder);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, indexDataSecurityId, menu, viewOrder);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminIndexCategoryRequest {\n");
    
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    indexDataSecurityId: ").append(toIndentedString(indexDataSecurityId)).append("\n");
    sb.append("    menu: ").append(toIndentedString(menu)).append("\n");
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

