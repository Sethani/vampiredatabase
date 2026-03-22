package nl.sol.vampiredatabase.eventparticipant.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;

public record EventParticipantVersion(
    UUID id,
    UUID entityId,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst,
    UUID eventEntityId,
    UUID participantEntityId,
    String status,
    boolean currentInd)
    implements VersionedEntity {

  @Override
  public UUID indexDataSecurityId() {
    return null;
  }

  @Override
  public boolean privacyInd() {
    return false;
  }
}
