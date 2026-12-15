package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import nl.sol.vampiredatabase.generated.model.AnnualAttendancePerson;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("AnnualAttendancePeoplePage")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", comments = "Generator version: 7.28.0")
public class AnnualAttendancePeoplePage   {
  private List<@Valid AnnualAttendancePerson> content = new ArrayList<>();
  private Integer page;
  private Integer size;
  private Long totalElements;
  private Integer totalPages;

  public AnnualAttendancePeoplePage() {
  }

  @JsonCreator
  public AnnualAttendancePeoplePage(
    @JsonProperty(required = true, value = "content") List<@Valid AnnualAttendancePerson> content,
    @JsonProperty(required = true, value = "page") Integer page,
    @JsonProperty(required = true, value = "size") Integer size,
    @JsonProperty(required = true, value = "totalElements") Long totalElements,
    @JsonProperty(required = true, value = "totalPages") Integer totalPages
  ) {
    this.content = content;
    this.page = page;
    this.size = size;
    this.totalElements = totalElements;
    this.totalPages = totalPages;
  }

  /**
   **/
  public AnnualAttendancePeoplePage content(List<@Valid AnnualAttendancePerson> content) {
    this.content = content;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "content")
  @NotNull public List<@Valid AnnualAttendancePerson> getContent() {
    return content;
  }

  @JsonProperty(required = true, value = "content")
  public void setContent(List<@Valid AnnualAttendancePerson> content) {
    this.content = content;
  }

  public AnnualAttendancePeoplePage addContentItem(AnnualAttendancePerson contentItem) {
    if (this.content == null) {
      this.content = new ArrayList<>();
    }

    this.content.add(contentItem);
    return this;
  }

  public AnnualAttendancePeoplePage removeContentItem(AnnualAttendancePerson contentItem) {
    if (contentItem != null && this.content != null) {
      this.content.remove(contentItem);
    }

    return this;
  }
  /**
   * minimum: 0
   **/
  public AnnualAttendancePeoplePage page(Integer page) {
    this.page = page;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "page")
  @NotNull  @Min(0)public Integer getPage() {
    return page;
  }

  @JsonProperty(required = true, value = "page")
  public void setPage(Integer page) {
    this.page = page;
  }

  /**
   * minimum: 1
   * maximum: 100
   **/
  public AnnualAttendancePeoplePage size(Integer size) {
    this.size = size;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "size")
  @NotNull  @Min(1) @Max(100)public Integer getSize() {
    return size;
  }

  @JsonProperty(required = true, value = "size")
  public void setSize(Integer size) {
    this.size = size;
  }

  /**
   * minimum: 0
   **/
  public AnnualAttendancePeoplePage totalElements(Long totalElements) {
    this.totalElements = totalElements;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "totalElements")
  @NotNull  @Min(0L)public Long getTotalElements() {
    return totalElements;
  }

  @JsonProperty(required = true, value = "totalElements")
  public void setTotalElements(Long totalElements) {
    this.totalElements = totalElements;
  }

  /**
   * minimum: 0
   **/
  public AnnualAttendancePeoplePage totalPages(Integer totalPages) {
    this.totalPages = totalPages;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "totalPages")
  @NotNull  @Min(0)public Integer getTotalPages() {
    return totalPages;
  }

  @JsonProperty(required = true, value = "totalPages")
  public void setTotalPages(Integer totalPages) {
    this.totalPages = totalPages;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    AnnualAttendancePeoplePage annualAttendancePeoplePage = (AnnualAttendancePeoplePage) o;
    return Objects.equals(this.content, annualAttendancePeoplePage.content) &&
        Objects.equals(this.page, annualAttendancePeoplePage.page) &&
        Objects.equals(this.size, annualAttendancePeoplePage.size) &&
        Objects.equals(this.totalElements, annualAttendancePeoplePage.totalElements) &&
        Objects.equals(this.totalPages, annualAttendancePeoplePage.totalPages);
  }

  @Override
  public int hashCode() {
    return Objects.hash(content, page, size, totalElements, totalPages);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class AnnualAttendancePeoplePage {\n");
    
    sb.append("    content: ").append(toIndentedString(content)).append("\n");
    sb.append("    page: ").append(toIndentedString(page)).append("\n");
    sb.append("    size: ").append(toIndentedString(size)).append("\n");
    sb.append("    totalElements: ").append(toIndentedString(totalElements)).append("\n");
    sb.append("    totalPages: ").append(toIndentedString(totalPages)).append("\n");
    sb.append("}");
    return sb.toString();
  }

  /**
   * Convert the given object to string with each line indented by 4 spaces
   * (except the first line).
   */
  private String toIndentedString(Object o) {
    return o == null ? "null" : o.toString().replace("\n", "\n    ");
  }


}
