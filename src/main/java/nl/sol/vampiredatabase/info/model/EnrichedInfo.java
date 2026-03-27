package nl.sol.vampiredatabase.info.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;

public record EnrichedInfo(InfoVersion info, IndexInfo indexInfo, boolean wasEditedInLastRevision)
    implements InfoView {

  @Override
  public UUID id() {
    return info.id();
  }

  @Override
  public UUID entityId() {
    return info.entityId();
  }

  @Override
  public Edit lastEdit() {
    return info.lastEdit();
  }

  @Override
  public Optional<Edit> nextEdit() {
    return info.nextEdit();
  }

  @Override
  public boolean isFirst() {
    return info.isFirst();
  }

  @Override
  public UUID indexDataSecurityId() {
    return info.indexDataSecurityId();
  }

  @Override
  public boolean privacyInd() {
    return info.privacyInd();
  }

  public UUID indexId() {
    return info.indexId();
  }

  public String value() {
    return info.value();
  }

  public UUID personId() {
    return info.personId();
  }

  public boolean currentInd() {
    return info.statusCurrentInd();
  }
}
