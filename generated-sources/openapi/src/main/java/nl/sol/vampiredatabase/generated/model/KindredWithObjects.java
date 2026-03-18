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
@JsonTypeName("KindredWithObjects")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T18:38:57.170663200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class KindredWithObjects   {
  private UUID id;
  private String name;
  private String email;
  private String phoneNumber;
  private String city;
  private ReferenceOption clan;
  private KindredWithObjects sire;
  private @Valid List<@Valid KindredWithObjects> parents = new ArrayList<>();

  public KindredWithObjects() {
  }

  @JsonCreator
  public KindredWithObjects(
    @JsonProperty(required = true, value = "id") UUID id
  ) {
    this.id = id;
  }

  /**
   **/
  public KindredWithObjects id(UUID id) {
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
  public KindredWithObjects name(String name) {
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
  public KindredWithObjects email(String email) {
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
  public KindredWithObjects phoneNumber(String phoneNumber) {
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
  public KindredWithObjects city(String city) {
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
  public KindredWithObjects clan(ReferenceOption clan) {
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
  public KindredWithObjects sire(KindredWithObjects sire) {
    this.sire = sire;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("sire")
  @Valid public KindredWithObjects getSire() {
    return sire;
  }

  @JsonProperty("sire")
  public void setSire(KindredWithObjects sire) {
    this.sire = sire;
  }

  /**
   **/
  public KindredWithObjects parents(List<@Valid KindredWithObjects> parents) {
    this.parents = parents;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("parents")
  @Valid public List<@Valid KindredWithObjects> getParents() {
    return parents;
  }

  @JsonProperty("parents")
  public void setParents(List<@Valid KindredWithObjects> parents) {
    this.parents = parents;
  }

  public KindredWithObjects addParentsItem(KindredWithObjects parentsItem) {
    if (this.parents == null) {
      this.parents = new ArrayList<>();
    }

    this.parents.add(parentsItem);
    return this;
  }

  public KindredWithObjects removeParentsItem(KindredWithObjects parentsItem) {
    if (parentsItem != null && this.parents != null) {
      this.parents.remove(parentsItem);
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
    KindredWithObjects kindredWithObjects = (KindredWithObjects) o;
    return Objects.equals(this.id, kindredWithObjects.id) &&
        Objects.equals(this.name, kindredWithObjects.name) &&
        Objects.equals(this.email, kindredWithObjects.email) &&
        Objects.equals(this.phoneNumber, kindredWithObjects.phoneNumber) &&
        Objects.equals(this.city, kindredWithObjects.city) &&
        Objects.equals(this.clan, kindredWithObjects.clan) &&
        Objects.equals(this.sire, kindredWithObjects.sire) &&
        Objects.equals(this.parents, kindredWithObjects.parents);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, name, email, phoneNumber, city, clan, sire, parents);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class KindredWithObjects {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    email: ").append(toIndentedString(email)).append("\n");
    sb.append("    phoneNumber: ").append(toIndentedString(phoneNumber)).append("\n");
    sb.append("    city: ").append(toIndentedString(city)).append("\n");
    sb.append("    clan: ").append(toIndentedString(clan)).append("\n");
    sb.append("    sire: ").append(toIndentedString(sire)).append("\n");
    sb.append("    parents: ").append(toIndentedString(parents)).append("\n");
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

