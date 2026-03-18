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
@JsonTypeName("SireCandidateQuery")
@jakarta.annotation.Generated(value = "org.openapitools.codegen.languages.JavaJAXRSSpecServerCodegen", date = "2026-03-18T21:45:19.536326300+01:00[Europe/Amsterdam]", comments = "Generator version: 7.14.0")
public class SireCandidateQuery   {
  private UUID clanId;
  private String searchText;

  public SireCandidateQuery() {
  }

  /**
   **/
  public SireCandidateQuery clanId(UUID clanId) {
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
  public SireCandidateQuery searchText(String searchText) {
    this.searchText = searchText;
    return this;
  }

  
  @org.eclipse.microprofile.openapi.annotations.media.Schema(description = "")
  @JsonProperty("searchText")
  public String getSearchText() {
    return searchText;
  }

  @JsonProperty("searchText")
  public void setSearchText(String searchText) {
    this.searchText = searchText;
  }


  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    SireCandidateQuery sireCandidateQuery = (SireCandidateQuery) o;
    return Objects.equals(this.clanId, sireCandidateQuery.clanId) &&
        Objects.equals(this.searchText, sireCandidateQuery.searchText);
  }

  @Override
  public int hashCode() {
    return Objects.hash(clanId, searchText);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append("class SireCandidateQuery {\n");
    
    sb.append("    clanId: ").append(toIndentedString(clanId)).append("\n");
    sb.append("    searchText: ").append(toIndentedString(searchText)).append("\n");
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

