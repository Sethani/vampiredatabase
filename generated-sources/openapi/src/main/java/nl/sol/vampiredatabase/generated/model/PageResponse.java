package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("PageResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T17:21:37.771709200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PageResponse   {
  private @Valid List<Object> content = new ArrayList<>();
  private Integer page;
  private Integer size;
  private Integer totalElements;
  private Integer totalPages;

  public PageResponse() {
  }

  @JsonCreator
  public PageResponse(
    @JsonProperty(required = true, value = "content") List<Object> content,
    @JsonProperty(required = true, value = "page") Integer page,
    @JsonProperty(required = true, value = "size") Integer size,
    @JsonProperty(required = true, value = "totalElements") Integer totalElements,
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
  public PageResponse content(List<Object> content) {
    this.content = content;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "content")
  @NotNull public List<Object> getContent() {
    return content;
  }

  @JsonProperty(required = true, value = "content")
  public void setContent(List<Object> content) {
    this.content = content;
  }

  public PageResponse addContentItem(Object contentItem) {
    if (this.content == null) {
      this.content = new ArrayList<>();
    }

    this.content.add(contentItem);
    return this;
  }

  public PageResponse removeContentItem(Object contentItem) {
    if (contentItem != null && this.content != null) {
      this.content.remove(contentItem);
    }

    return this;
  }
  /**
   * minimum: 0
   **/
  public PageResponse page(Integer page) {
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
   **/
  public PageResponse size(Integer size) {
    this.size = size;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "size")
  @NotNull  @Min(1)public Integer getSize() {
    return size;
  }

  @JsonProperty(required = true, value = "size")
  public void setSize(Integer size) {
    this.size = size;
  }

  /**
   * minimum: 0
   **/
  public PageResponse totalElements(Integer totalElements) {
    this.totalElements = totalElements;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "totalElements")
  @NotNull  @Min(0)public Integer getTotalElements() {
    return totalElements;
  }

  @JsonProperty(required = true, value = "totalElements")
  public void setTotalElements(Integer totalElements) {
    this.totalElements = totalElements;
  }

  /**
   * minimum: 0
   **/
  public PageResponse totalPages(Integer totalPages) {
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
    PageResponse pageResponse = (PageResponse) o;
    return Objects.equals(this.content, pageResponse.content) &&
        Objects.equals(this.page, pageResponse.page) &&
        Objects.equals(this.size, pageResponse.size) &&
        Objects.equals(this.totalElements, pageResponse.totalElements) &&
        Objects.equals(this.totalPages, pageResponse.totalPages);
  }

  @Override
  public int hashCode() {
    return Objects.hash(content, page, size, totalElements, totalPages);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PageResponse {\n");
    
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
    if (o == null) {
      return "null";
    }
    return o.toString().replace("\n", "\n    ");
  }


}

