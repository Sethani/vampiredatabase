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
@JsonTypeName("CategoryReferenceOption")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T16:05:34.450893300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class CategoryReferenceOption   {
  private UUID id;
  private String displayName;
  private Boolean menu;

  public CategoryReferenceOption() {
  }

  @JsonCreator
  public CategoryReferenceOption(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "displayName") String displayName,
    @JsonProperty(required = true, value = "menu") Boolean menu
  ) {
    this.id = id;
    this.displayName = displayName;
    this.menu = menu;
  }

  /**
   **/
  public CategoryReferenceOption id(UUID id) {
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
  public CategoryReferenceOption displayName(String displayName) {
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
   **/
  public CategoryReferenceOption menu(Boolean menu) {
    this.menu = menu;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "menu")
  @NotNull public Boolean getMenu() {
    return menu;
  }

  @JsonProperty(required = true, value = "menu")
  public void setMenu(Boolean menu) {
    this.menu = menu;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    CategoryReferenceOption categoryReferenceOption = (CategoryReferenceOption) o;
    return Objects.equals(this.id, categoryReferenceOption.id) &&
        Objects.equals(this.displayName, categoryReferenceOption.displayName) &&
        Objects.equals(this.menu, categoryReferenceOption.menu);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, displayName, menu);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class CategoryReferenceOption {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    displayName: ").append(toIndentedString(displayName)).append("\n");
    sb.append("    menu: ").append(toIndentedString(menu)).append("\n");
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

