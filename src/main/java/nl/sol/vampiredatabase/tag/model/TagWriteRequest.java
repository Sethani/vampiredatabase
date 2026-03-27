package nl.sol.vampiredatabase.tag.model;

import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.common.versioning.VersionedWriteRequest;

public record TagWriteRequest(
    UUID indexId,
    UUID personId,
    UUID relatedTagId,
    UUID relatedIndexTagId,
    UUID relatedPersonId,
    UUID indexDataSecurityId,
    boolean privacyInd,
    boolean currentInd,
    List<UUID> relatedPersonIds)
    implements VersionedWriteRequest {

  public TagWriteRequest {
    relatedPersonIds = relatedPersonIds == null ? List.of() : List.copyOf(relatedPersonIds);
  }

  public TagWriteRequest(
      UUID indexId,
      UUID personId,
      UUID relatedTagId,
      UUID relatedIndexTagId,
      UUID relatedPersonId,
      UUID indexDataSecurityId,
      boolean privacyInd) {
    this(
        indexId,
        personId,
        relatedTagId,
        relatedIndexTagId,
        relatedPersonId,
        indexDataSecurityId,
        privacyInd,
        true,
        List.of());
  }

  public TagWriteRequest(
      UUID indexId,
      UUID personId,
      UUID relatedTagId,
      UUID relatedIndexTagId,
      UUID relatedPersonId,
      UUID indexDataSecurityId,
      boolean privacyInd,
      boolean currentInd) {
    this(
        indexId,
        personId,
        relatedTagId,
        relatedIndexTagId,
        relatedPersonId,
        indexDataSecurityId,
        privacyInd,
        currentInd,
        List.of());
  }
}
