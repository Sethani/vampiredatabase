package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.SortDirection;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * One sort rule. Set exactly one target: either a core person field, an info index, or a tag category. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="One sort rule. Set exactly one target: either a core person field, an info index, or a tag category. ")
@JsonTypeName("PersonSort")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T17:21:37.771709200+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class PersonSort   {
  private SortDirection direction;
  public enum PersonFieldEnum {

    ID(String.valueOf("id"));


    private String value;

    PersonFieldEnum (String v) {
        value = v;
    }

    public String value() {
        return value;
    }

    @Override
    @JsonValue
    public String toString() {
        return String.valueOf(value);
    }

    /**
     * Convert a String into String, as specified in the
     * <a href="https://download.oracle.com/otndocs/jcp/jaxrs-2_0-fr-eval-spec/index.html">See JAX RS 2.0 Specification, section 3.2, p. 12</a>
     */
    public static PersonFieldEnum fromString(String s) {
        for (PersonFieldEnum b : PersonFieldEnum.values()) {
            // using Objects.toString() to be safe if value type non-object type
            // because types like 'int' etc. will be auto-boxed
            if (java.util.Objects.toString(b.value).equals(s)) {
                return b;
            }
        }
        throw new IllegalArgumentException("Unexpected string value '" + s + "'");
    }

    @JsonCreator
    public static PersonFieldEnum fromValue(String value) {
        for (PersonFieldEnum b : PersonFieldEnum.values()) {
            if (b.value.equals(value)) {
                return b;
            }
        }
        throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
}

  private PersonFieldEnum personField;
  private UUID infoIndexId;
  private UUID tagCategoryId;

  public PersonSort() {
  }

  /**
   **/
  public PersonSort direction(SortDirection direction) {
    this.direction = direction;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("direction")
  public SortDirection getDirection() {
    return direction;
  }

  @JsonProperty("direction")
  public void setDirection(SortDirection direction) {
    this.direction = direction;
  }

  /**
   **/
  public PersonSort personField(PersonFieldEnum personField) {
    this.personField = personField;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("personField")
  public PersonFieldEnum getPersonField() {
    return personField;
  }

  @JsonProperty("personField")
  public void setPersonField(PersonFieldEnum personField) {
    this.personField = personField;
  }

  /**
   **/
  public PersonSort infoIndexId(UUID infoIndexId) {
    this.infoIndexId = infoIndexId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("infoIndexId")
  public UUID getInfoIndexId() {
    return infoIndexId;
  }

  @JsonProperty("infoIndexId")
  public void setInfoIndexId(UUID infoIndexId) {
    this.infoIndexId = infoIndexId;
  }

  /**
   **/
  public PersonSort tagCategoryId(UUID tagCategoryId) {
    this.tagCategoryId = tagCategoryId;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("tagCategoryId")
  public UUID getTagCategoryId() {
    return tagCategoryId;
  }

  @JsonProperty("tagCategoryId")
  public void setTagCategoryId(UUID tagCategoryId) {
    this.tagCategoryId = tagCategoryId;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PersonSort personSort = (PersonSort) o;
    return Objects.equals(this.direction, personSort.direction) &&
        Objects.equals(this.personField, personSort.personField) &&
        Objects.equals(this.infoIndexId, personSort.infoIndexId) &&
        Objects.equals(this.tagCategoryId, personSort.tagCategoryId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(direction, personField, infoIndexId, tagCategoryId);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class PersonSort {\n");
    
    sb.append("    direction: ").append(toIndentedString(direction)).append("\n");
    sb.append("    personField: ").append(toIndentedString(personField)).append("\n");
    sb.append("    infoIndexId: ").append(toIndentedString(infoIndexId)).append("\n");
    sb.append("    tagCategoryId: ").append(toIndentedString(tagCategoryId)).append("\n");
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

