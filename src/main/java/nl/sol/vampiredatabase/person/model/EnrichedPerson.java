package nl.sol.vampiredatabase.person.model;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.info.model.InfoView;
import nl.sol.vampiredatabase.tag.model.EnrichedTag;

public record EnrichedPerson(
    PersonVersion person,
    List<? extends InfoView> infos,
    List<EnrichedTag> tags,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst)
    implements PersonView {

  @Override
  public int level() {
    return 0;
  }

  @Override
  public UUID id() {
    return person.id();
  }

  @Override
  public UUID entityId() {
    return person.entityId();
  }

  @Override
  public UUID indexDataSecurityId() {
    return person.indexDataSecurityId();
  }

  @Override
  public boolean privacyInd() {
    return person.privacyInd();
  }

  public String displayName() {
    return PersonView.super.displayName();
  }
}
