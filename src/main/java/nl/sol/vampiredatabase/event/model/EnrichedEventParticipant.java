package nl.sol.vampiredatabase.event.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion;
import nl.sol.vampiredatabase.person.model.PersonView;

public record EnrichedEventParticipant(
    EventParticipantVersion participant,
    Optional<PersonView> person,
    boolean wasEditedInLastRevision)
    implements VersionedEntity {

  @Override
  public UUID id() {
    return participant.id();
  }

  @Override
  public UUID entityId() {
    return participant.entityId();
  }

  @Override
  public Edit lastEdit() {
    return participant.lastEdit();
  }

  @Override
  public Optional<Edit> nextEdit() {
    return participant.nextEdit();
  }

  @Override
  public boolean isFirst() {
    return participant.isFirst();
  }

  @Override
  public UUID indexDataSecurityId() {
    return participant.indexDataSecurityId();
  }

  @Override
  public boolean privacyInd() {
    return participant.privacyInd();
  }
}
