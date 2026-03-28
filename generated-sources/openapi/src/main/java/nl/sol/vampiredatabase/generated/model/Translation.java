package nl.sol.vampiredatabase.generated.model;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

import java.util.Objects;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.annotation.JsonTypeName;



@org.eclipse.microprofile.openapi.annotations.media.Schema(description="")
@JsonTypeName("Translation")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-28T09:55:45.628446600+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class Translation   {
  private String translationKey;
  private String page;
  private String language;
  private String translation;

  public Translation() {
  }

  @JsonCreator
  public Translation(
    @JsonProperty(required = true, value = "translationKey") String translationKey,
    @JsonProperty(required = true, value = "page") String page,
    @JsonProperty(required = true, value = "language") String language,
    @JsonProperty(required = true, value = "translation") String translation
  ) {
    this.translationKey = translationKey;
    this.page = page;
    this.language = language;
    this.translation = translation;
  }

  /**
   **/
  public Translation translationKey(String translationKey) {
    this.translationKey = translationKey;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "translationKey")
  @NotNull public String getTranslationKey() {
    return translationKey;
  }

  @JsonProperty(required = true, value = "translationKey")
  public void setTranslationKey(String translationKey) {
    this.translationKey = translationKey;
  }

  /**
   **/
  public Translation page(String page) {
    this.page = page;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "page")
  @NotNull public String getPage() {
    return page;
  }

  @JsonProperty(required = true, value = "page")
  public void setPage(String page) {
    this.page = page;
  }

  /**
   **/
  public Translation language(String language) {
    this.language = language;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "language")
  @NotNull public String getLanguage() {
    return language;
  }

  @JsonProperty(required = true, value = "language")
  public void setLanguage(String language) {
    this.language = language;
  }

  /**
   **/
  public Translation translation(String translation) {
    this.translation = translation;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "translation")
  @NotNull public String getTranslation() {
    return translation;
  }

  @JsonProperty(required = true, value = "translation")
  public void setTranslation(String translation) {
    this.translation = translation;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    Translation translation = (Translation) o;
    return Objects.equals(this.translationKey, translation.translationKey) &&
        Objects.equals(this.page, translation.page) &&
        Objects.equals(this.language, translation.language) &&
        Objects.equals(this.translation, translation.translation);
  }

  @Override
  public int hashCode() {
    return Objects.hash(translationKey, page, language, translation);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class Translation {\n");
    
    sb.append("    translationKey: ").append(toIndentedString(translationKey)).append("\n");
    sb.append("    page: ").append(toIndentedString(page)).append("\n");
    sb.append("    language: ").append(toIndentedString(language)).append("\n");
    sb.append("    translation: ").append(toIndentedString(translation)).append("\n");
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

