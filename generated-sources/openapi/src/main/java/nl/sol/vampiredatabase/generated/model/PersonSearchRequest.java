package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import nl.sol.vampiredatabase.generated.model.PersonSearchFilters;
import nl.sol.vampiredatabase.generated.model.PersonSearchProjection;
import nl.sol.vampiredatabase.generated.model.PersonSort;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Person search request with explicit filtering, sorting, and projection control. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Person search request with explicit filtering, sorting, and projection control. ")
@JsonTypeName("PersonSearchRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T17:21:37.771709200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonSearchRequest   {
  private Integer page = 0;
  private Integer size = 20;
  private PersonSearchFilters filters;
  private @Valid List<@Valid PersonSort> sort = new ArrayList<>();
  private PersonSearchProjection projection;

  public PersonSearchRequest() {
  }

  /**
   * minimum: 0
   **/
  public PersonSearchRequest page(Integer page) {
    this.page = page;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("page")
   @Min(0)public Integer getPage() {
    return page;
  }

  @JsonProperty("page")
  public void setPage(Integer page) {
    this.page = page;
  }

  /**
   * minimum: 1
   * maximum: 100
   **/
  public PersonSearchRequest size(Integer size) {
    this.size = size;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("size")
   @Min(1) @Max(100)public Integer getSize() {
    return size;
  }

  @JsonProperty("size")
  public void setSize(Integer size) {
    this.size = size;
  }

  /**
   **/
  public PersonSearchRequest filters(PersonSearchFilters filters) {
    this.filters = filters;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("filters")
  @Valid public PersonSearchFilters getFilters() {
    return filters;
  }

  @JsonProperty("filters")
  public void setFilters(PersonSearchFilters filters) {
    this.filters = filters;
  }

  /**
   **/
  public PersonSearchRequest sort(List<@Valid PersonSort> sort) {
    this.sort = sort;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("sort")
  @Valid public List<@Valid PersonSort> getSort() {
    return sort;
  }

  @JsonProperty("sort")
  public void setSort(List<@Valid PersonSort> sort) {
    this.sort = sort;
  }

  public PersonSearchRequest addSortItem(PersonSort sortItem) {
    if (this.sort == null) {
      this.sort = new ArrayList<>();
    }

    this.sort.add(sortItem);
    return this;
  }

  public PersonSearchRequest removeSortItem(PersonSort sortItem) {
    if (sortItem != null && this.sort != null) {
      this.sort.remove(sortItem);
    }

    return this;
  }
  /**
   **/
  public PersonSearchRequest projection(PersonSearchProjection projection) {
    this.projection = projection;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("projection")
  @Valid public PersonSearchProjection getProjection() {
    return projection;
  }

  @JsonProperty("projection")
  public void setProjection(PersonSearchProjection projection) {
    this.projection = projection;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PersonSearchRequest personSearchRequest = (PersonSearchRequest) o;
    return Objects.equals(this.page, personSearchRequest.page) &&
        Objects.equals(this.size, personSearchRequest.size) &&
        Objects.equals(this.filters, personSearchRequest.filters) &&
        Objects.equals(this.sort, personSearchRequest.sort) &&
        Objects.equals(this.projection, personSearchRequest.projection);
  }

  @Override
  public int hashCode() {
    return Objects.hash(page, size, filters, sort, projection);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonSearchRequest {\n");
    
    sb.append("    page: ").append(toIndentedString(page)).append("\n");
    sb.append("    size: ").append(toIndentedString(size)).append("\n");
    sb.append("    filters: ").append(toIndentedString(filters)).append("\n");
    sb.append("    sort: ").append(toIndentedString(sort)).append("\n");
    sb.append("    projection: ").append(toIndentedString(projection)).append("\n");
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

