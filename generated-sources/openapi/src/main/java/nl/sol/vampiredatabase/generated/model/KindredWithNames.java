package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("KindredWithNames")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T18:38:57.170663200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class KindredWithNames   {
  private UUID id;
  private String name;
  private String email;
  private String phoneNumber;
  private String city;
  private ReferenceOption clan;
  private String sireName;
  private @Valid List<String> parentNames = new ArrayList<>();

  public KindredWithNames() {
  }

  @JsonCreator
  public KindredWithNames(
    @JsonProperty(required = true, value = "id") UUID id
  ) {
    this.id = id;
  }

  /**
   **/
  public KindredWithNames id(UUID id) {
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
  public KindredWithNames name(String name) {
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
  public KindredWithNames email(String email) {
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
  public KindredWithNames phoneNumber(String phoneNumber) {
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
  public KindredWithNames city(String city) {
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
  public KindredWithNames clan(ReferenceOption clan) {
    this.clan = clan;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("clan")
  @Valid public ReferenceOption getClan() {
    return clan;
  }

  @JsonProperty("clan")
  public void setClan(ReferenceOption clan) {
    this.clan = clan;
  }

  /**
   **/
  public KindredWithNames sireName(String sireName) {
    this.sireName = sireName;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("sireName")
  public String getSireName() {
    return sireName;
  }

  @JsonProperty("sireName")
  public void setSireName(String sireName) {
    this.sireName = sireName;
  }

  /**
   **/
  public KindredWithNames parentNames(List<String> parentNames) {
    this.parentNames = parentNames;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("parentNames")
  public List<String> getParentNames() {
    return parentNames;
  }

  @JsonProperty("parentNames")
  public void setParentNames(List<String> parentNames) {
    this.parentNames = parentNames;
  }

  public KindredWithNames addParentNamesItem(String parentNamesItem) {
    if (this.parentNames == null) {
      this.parentNames = new ArrayList<>();
    }

    this.parentNames.add(parentNamesItem);
    return this;
  }

  public KindredWithNames removeParentNamesItem(String parentNamesItem) {
    if (parentNamesItem != null && this.parentNames != null) {
      this.parentNames.remove(parentNamesItem);
    }

    return this;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    KindredWithNames kindredWithNames = (KindredWithNames) o;
    return Objects.equals(this.id, kindredWithNames.id) &&
        Objects.equals(this.name, kindredWithNames.name) &&
        Objects.equals(this.email, kindredWithNames.email) &&
        Objects.equals(this.phoneNumber, kindredWithNames.phoneNumber) &&
        Objects.equals(this.city, kindredWithNames.city) &&
        Objects.equals(this.clan, kindredWithNames.clan) &&
        Objects.equals(this.sireName, kindredWithNames.sireName) &&
        Objects.equals(this.parentNames, kindredWithNames.parentNames);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, name, email, phoneNumber, city, clan, sireName, parentNames);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class KindredWithNames {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    email: ").append(toIndentedString(email)).append("\n");
    sb.append("    phoneNumber: ").append(toIndentedString(phoneNumber)).append("\n");
    sb.append("    city: ").append(toIndentedString(city)).append("\n");
    sb.append("    clan: ").append(toIndentedString(clan)).append("\n");
    sb.append("    sireName: ").append(toIndentedString(sireName)).append("\n");
    sb.append("    parentNames: ").append(toIndentedString(parentNames)).append("\n");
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

