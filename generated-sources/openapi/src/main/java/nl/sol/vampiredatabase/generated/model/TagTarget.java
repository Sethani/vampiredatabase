package nl.sol.vampiredatabase.generated.model;

import java.util.UUID;
import nl.sol.vampiredatabase.generated.model.PersonRelation;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;

/**
 * Typed target of a title/tag. For person targets, &#x60;person&#x60; may be a lightweight reference or a recursively expanded person depending on requested depth. For tag targets, &#x60;name&#x60; may contain the referenced index-tag display value. 
 **/

@org.eclipse.microprofile.openapi.annotations.media.Schema(description="Typed target of a title/tag. For person targets, `person` may be a lightweight reference or a recursively expanded person depending on requested depth. For tag targets, `name` may contain the referenced index-tag display value. ")
@JsonTypeName("TagTarget")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-27T16:26:17.543884300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class TagTarget   {
  private UUID id;
  public enum TypeEnum {

    PERSON(String.valueOf("person")), TAG(String.valueOf("tag"));


    private String value;

    TypeEnum (String v) {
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
    public static TypeEnum fromString(String s) {
        for (TypeEnum b : TypeEnum.values()) {
            // using Objects.toString() to be safe if value type non-object type
            // because types like 'int' etc. will be auto-boxed
            if (java.util.Objects.toString(b.value).equals(s)) {
                return b;
            }
        }
        throw new IllegalArgumentException("Unexpected string value '" + s + "'");
    }

    @JsonCreator
    public static TypeEnum fromValue(String value) {
        for (TypeEnum b : TypeEnum.values()) {
            if (b.value.equals(value)) {
                return b;
            }
        }
        throw new IllegalArgumentException("Unexpected value '" + value + "'");
    }
}

  private TypeEnum type;
  private String name;
  private PersonRelation person;

  public TagTarget() {
  }

  @JsonCreator
  public TagTarget(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "type") TypeEnum type
  ) {
    this.id = id;
    this.type = type;
  }

  /**
   **/
  public TagTarget id(UUID id) {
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
  public TagTarget type(TypeEnum type) {
    this.type = type;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "type")
  @NotNull public TypeEnum getType() {
    return type;
  }

  @JsonProperty(required = true, value = "type")
  public void setType(TypeEnum type) {
    this.type = type;
  }

  /**
   **/
  public TagTarget name(String name) {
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
  public TagTarget person(PersonRelation person) {
    this.person = person;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("person")
  @Valid public PersonRelation getPerson() {
    return person;
  }

  @JsonProperty("person")
  public void setPerson(PersonRelation person) {
    this.person = person;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    TagTarget tagTarget = (TagTarget) o;
    return Objects.equals(this.id, tagTarget.id) &&
        Objects.equals(this.type, tagTarget.type) &&
        Objects.equals(this.name, tagTarget.name) &&
        Objects.equals(this.person, tagTarget.person);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, type, name, person);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class TagTarget {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    type: ").append(toIndentedString(type)).append("\n");
    sb.append("    name: ").append(toIndentedString(name)).append("\n");
    sb.append("    person: ").append(toIndentedString(person)).append("\n");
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

