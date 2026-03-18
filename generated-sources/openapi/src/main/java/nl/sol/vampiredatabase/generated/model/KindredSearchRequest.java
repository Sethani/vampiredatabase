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
@JsonTypeName("KindredSearchRequest")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T18:38:57.170663200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class KindredSearchRequest   {
  private Integer page = 0;
  private Integer size = 20;
  private String sort;
  private Integer recursionDepth;
  private UUID id;
  private String name;
  private String email;
  private String phoneNumber;
  private String city;
  private UUID clanId;
  private UUID sireId;
  private UUID parentId;

  public KindredSearchRequest() {
  }

  /**
   * minimum: 0
   **/
  public KindredSearchRequest page(Integer page) {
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
  public KindredSearchRequest size(Integer size) {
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
  public KindredSearchRequest sort(String sort) {
    this.sort = sort;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("sort")
  public String getSort() {
    return sort;
  }

  @JsonProperty("sort")
  public void setSort(String sort) {
    this.sort = sort;
  }

  /**
   * minimum: 0
   **/
  public KindredSearchRequest recursionDepth(Integer recursionDepth) {
    this.recursionDepth = recursionDepth;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("recursionDepth")
   @Min(0)public Integer getRecursionDepth() {
    return recursionDepth;
  }

  @JsonProperty("recursionDepth")
  public void setRecursionDepth(Integer recursionDepth) {
    this.recursionDepth = recursionDepth;
  }

  /**
   **/
  public KindredSearchRequest id(UUID id) {
    this.id = id;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("id")
  public UUID getId() {
    return id;
  }

  @JsonProperty("id")
  public void setId(UUID id) {
    this.id = id;
  }

  /**
   **/
  public KindredSearchRequest name(String name) {
    this.name = name;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("name")
  public String getName() {
    return name;
  }

  @JsonProperty("name")
  public void setName(String name) {
    this.name = name;
  }

  /**
   **/
  public KindredSearchRequest email(String email) {
    this.email = email;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("email")
  public String getEmail() {
    return email;
  }

  @JsonProperty("email")
  public void setEmail(String email) {
    this.email = email;
  }

  /**
   **/
  public KindredSearchRequest phoneNumber(String phoneNumber) {
    this.phoneNumber = phoneNumber;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("phoneNumber")
  public String getPhoneNumber() {
    return phoneNumber;
  }

  @JsonProperty("phoneNumber")
  public void setPhoneNumber(String phoneNumber) {
    this.phoneNumber = phoneNumber;
  }

  /**
   **/
  public KindredSearchRequest city(String city) {
    this.city = city;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("city")
  public String getCity() {
    return city;
  }

  @JsonProperty("city")
  public void setCity(String city) {
    this.city = city;
  }

  /**
   **/
  public KindredSearchRequest clanId(UUID clanId) {
    this.clanId = clanId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("clanId")
  public UUID getClanId() {
    return clanId;
  }

  @JsonProperty("clanId")
  public void setClanId(UUID clanId) {
    this.clanId = clanId;
  }

  /**
   **/
  public KindredSearchRequest sireId(UUID sireId) {
    this.sireId = sireId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("sireId")
  public UUID getSireId() {
    return sireId;
  }

  @JsonProperty("sireId")
  public void setSireId(UUID sireId) {
    this.sireId = sireId;
  }

  /**
   **/
  public KindredSearchRequest parentId(UUID parentId) {
    this.parentId = parentId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("parentId")
  public UUID getParentId() {
    return parentId;
  }

  @JsonProperty("parentId")
  public void setParentId(UUID parentId) {
    this.parentId = parentId;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    KindredSearchRequest kindredSearchRequest = (KindredSearchRequest) o;
    return Objects.equals(this.page, kindredSearchRequest.page) &&
        Objects.equals(this.size, kindredSearchRequest.size) &&
        Objects.equals(this.sort, kindredSearchRequest.sort) &&
        Objects.equals(this.recursionDepth, kindredSearchRequest.recursionDepth) &&
        Objects.equals(this.id, kindredSearchRequest.id) &&
        Objects.equals(this.name, kindredSearchRequest.name) &&
        Objects.equals(this.email, kindredSearchRequest.email) &&
        Objects.equals(this.phoneNumber, kindredSearchRequest.phoneNumber) &&
        Objects.equals(this.city, kindredSearchRequest.city) &&
        Objects.equals(this.clanId, kindredSearchRequest.clanId) &&
        Objects.equals(this.sireId, kindredSearchRequest.sireId) &&
        Objects.equals(this.parentId, kindredSearchRequest.parentId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(page, size, sort, recursionDepth, id, name, email, phoneNumber, city, clanId, sireId, parentId);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class KindredSearchRequest {\n");
    
    sb.append("    page: ").append(toIndentedString(page)).append("\n");
    sb.append("    size: ").append(toIndentedString(size)).append("\n");
    sb.append("    sort: ").append(toIndentedString(sort)).append("\n");
    sb.append("    recursionDepth: ").append(toIndentedString(recursionDepth)).append("\n");
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    email: ").append(toIndentedString(email)).append("\n");
    sb.append("    phoneNumber: ").append(toIndentedString(phoneNumber)).append("\n");
    sb.append("    city: ").append(toIndentedString(city)).append("\n");
    sb.append("    clanId: ").append(toIndentedString(clanId)).append("\n");
    sb.append("    sireId: ").append(toIndentedString(sireId)).append("\n");
    sb.append("    parentId: ").append(toIndentedString(parentId)).append("\n");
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

