package nl.sol.vampiredatabase.eventparticipant.model;

import java.util.UUID;
import nl.sol.vampiredatabase.common.versioning.VersionedWriteRequest;

public record EventParticipantWriteRequest(
    UUID eventEntityId,
    UUID participantEntityId,
    String status,
    boolean hospitalityGranted,
    String hospitalityComment)
    implements VersionedWriteRequest {

  @Override
  public UUID indexDataSecurityId() {
    return null;
  }

  @Override
  public boolean privacyInd() {
    return false;
  }
}
