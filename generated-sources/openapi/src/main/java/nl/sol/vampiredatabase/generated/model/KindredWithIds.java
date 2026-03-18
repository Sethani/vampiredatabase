package nl.sol.vampiredatabase.generated.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("KindredWithIds")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T21:45:19.536326300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class KindredWithIds   {
  private String name;
  private String email;
  private String phoneNumber;
  private String city;
  private UUID clanId;
  private UUID sireId;
  private @Valid List<UUID> parentIds = new ArrayList<>();

  public KindredWithIds() {
  }

  /**
   **/
  public KindredWithIds name(String name) {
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
  public KindredWithIds email(String email) {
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
  public KindredWithIds phoneNumber(String phoneNumber) {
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
  public KindredWithIds city(String city) {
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
  public KindredWithIds clanId(UUID clanId) {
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
  public KindredWithIds sireId(UUID sireId) {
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
  public KindredWithIds parentIds(List<UUID> parentIds) {
    this.parentIds = parentIds;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("parentIds")
  public List<UUID> getParentIds() {
    return parentIds;
  }

  @JsonProperty("parentIds")
  public void setParentIds(List<UUID> parentIds) {
    this.parentIds = parentIds;
  }

  public KindredWithIds addParentIdsItem(UUID parentIdsItem) {
    if (this.parentIds == null) {
      this.parentIds = new ArrayList<>();
    }

    this.parentIds.add(parentIdsItem);
    return this;
  }

  public KindredWithIds removeParentIdsItem(UUID parentIdsItem) {
    if (parentIdsItem != null && this.parentIds != null) {
      this.parentIds.remove(parentIdsItem);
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
    KindredWithIds kindredWithIds = (KindredWithIds) o;
    return Objects.equals(this.name, kindredWithIds.name) &&
        Objects.equals(this.email, kindredWithIds.email) &&
        Objects.equals(this.phoneNumber, kindredWithIds.phoneNumber) &&
        Objects.equals(this.city, kindredWithIds.city) &&
        Objects.equals(this.clanId, kindredWithIds.clanId) &&
        Objects.equals(this.sireId, kindredWithIds.sireId) &&
        Objects.equals(this.parentIds, kindredWithIds.parentIds);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, email, phoneNumber, city, clanId, sireId, parentIds);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class KindredWithIds {\n");
    
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    email: ").append(toIndentedString(email)).append("\n");
    sb.append("    phoneNumber: ").append(toIndentedString(phoneNumber)).append("\n");
    sb.append("    city: ").append(toIndentedString(city)).append("\n");
    sb.append("    clanId: ").append(toIndentedString(clanId)).append("\n");
    sb.append("    sireId: ").append(toIndentedString(sireId)).append("\n");
    sb.append("    parentIds: ").append(toIndentedString(parentIds)).append("\n");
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

