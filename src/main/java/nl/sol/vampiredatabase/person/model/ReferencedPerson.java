package nl.sol.vampiredatabase.person.model;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.info.model.InfoView;
import nl.sol.vampiredatabase.tag.model.TagView;

public record ReferencedPerson(PersonVersion person, String displayName) implements PersonView {

  @Override
  public List<? extends InfoView> infos() {
    return List.of();
  }

  @Override
  public List<? extends TagView> tags() {
    return List.of();
  }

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

  @Override
  public Edit lastEdit() {
    return person.lastEdit();
  }

  @Override
  public Optional<Edit> nextEdit() {
    return person.nextEdit();
  }

  @Override
  public boolean isFirst() {
    return person.isFirst();
  }
}
