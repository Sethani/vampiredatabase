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
@JsonTypeName("MissingTranslationResponse")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-29T12:46:51.992376600+02:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class MissingTranslationResponse   {
  private UUID id;
  private String translationKey;
  private String page;
  private @Valid List<String> languages = new ArrayList<>();

  public MissingTranslationResponse() {
  }

  @JsonCreator
  public MissingTranslationResponse(
    @JsonProperty(required = true, value = "id") UUID id,
    @JsonProperty(required = true, value = "translationKey") String translationKey,
    @JsonProperty(required = true, value = "page") String page,
    @JsonProperty(required = true, value = "languages") List<String> languages
  ) {
    this.id = id;
    this.translationKey = translationKey;
    this.page = page;
    this.languages = languages;
  }

  /**
   **/
  public MissingTranslationResponse id(UUID id) {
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
  public MissingTranslationResponse translationKey(String translationKey) {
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
  public MissingTranslationResponse page(String page) {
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
  public MissingTranslationResponse languages(List<String> languages) {
    this.languages = languages;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(required = true, description = "")
  @JsonProperty(required = true, value = "languages")
  @NotNull public List<String> getLanguages() {
    return languages;
  }

  @JsonProperty(required = true, value = "languages")
  public void setLanguages(List<String> languages) {
    this.languages = languages;
  }

  public MissingTranslationResponse addLanguagesItem(String languagesItem) {
    if (this.languages == null) {
      this.languages = new ArrayList<>();
    }

    this.languages.add(languagesItem);
    return this;
  }

  public MissingTranslationResponse removeLanguagesItem(String languagesItem) {
    if (languagesItem != null && this.languages != null) {
      this.languages.remove(languagesItem);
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
    MissingTranslationResponse missingTranslationResponse = (MissingTranslationResponse) o;
    return Objects.equals(this.id, missingTranslationResponse.id) &&
        Objects.equals(this.translationKey, missingTranslationResponse.translationKey) &&
        Objects.equals(this.page, missingTranslationResponse.page) &&
        Objects.equals(this.languages, missingTranslationResponse.languages);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, translationKey, page, languages);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class MissingTranslationResponse {\n");
    
    sb.append("    id: ").append(toIndentedString(id)).append("\n");
    sb.append("    translationKey: ").append(toIndentedString(translationKey)).append("\n");
    sb.append("    page: ").append(toIndentedString(page)).append("\n");
    sb.append("    languages: ").append(toIndentedString(languages)).append("\n");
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

