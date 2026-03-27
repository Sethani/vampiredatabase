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
@JsonTypeName("AdminIndexCategoryResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T16:05:34.450893300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class AdminIndexCategoryResponse   {
  private UUID id;
  private String name;
  private UUID indexDataSecurityId;
  private Boolean menu;
  private Integer viewOrder;

  public AdminIndexCategoryResponse() {
  }

  @JsonCreator
  public AdminIndexCategoryResponse(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "name") String name
  ) {
    this.id = id;
    this.name = name;
  }

  /**
   **/
  public AdminIndexCategoryResponse id(UUID id) {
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
  public AdminIndexCategoryResponse name(String name) {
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
  public AdminIndexCategoryResponse indexDataSecurityId(UUID indexDataSecurityId) {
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
  public AdminIndexCategoryResponse menu(Boolean menu) {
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
  public AdminIndexCategoryResponse viewOrder(Integer viewOrder) {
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
    AdminIndexCategoryResponse adminIndexCategoryResponse = (AdminIndexCategoryResponse) o;
    return Objects.equals(this.id, adminIndexCategoryResponse.id) &&
        Objects.equals(this.name, adminIndexCategoryResponse.name) &&
        Objects.equals(this.indexDataSecurityId, adminIndexCategoryResponse.indexDataSecurityId) &&
        Objects.equals(this.menu, adminIndexCategoryResponse.menu) &&
        Objects.equals(this.viewOrder, adminIndexCategoryResponse.viewOrder);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, name, indexDataSecurityId, menu, viewOrder);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AdminIndexCategoryResponse {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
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

