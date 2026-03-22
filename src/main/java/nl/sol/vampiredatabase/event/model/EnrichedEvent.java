package nl.sol.vampiredatabase.event.model;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;
import nl.sol.vampiredatabase.indextag.model.IndexTagReference;
import nl.sol.vampiredatabase.person.model.PersonView;

public record EnrichedEvent(
    EventVersion event,
    Optional<IndexTagReference> domain,
    Optional<PersonView> host,
    List<EnrichedEventParticipant> participants,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst)
    implements VersionedEntity {

  @Override
  public UUID id() {
    return event.id();
  }

  @Override
  public UUID entityId() {
    return event.entityId();
  }

  @Override
  public UUID indexDataSecurityId() {
    return event.indexDataSecurityId();
  }

  @Override
  public boolean privacyInd() {
    return event.privacyInd();
  }
}
