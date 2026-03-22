package nl.sol.vampiredatabase.info.model;

import java.util.UUID;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;

public interface InfoView extends VersionedEntity {
  InfoVersion info();

  boolean wasEditedInLastRevision();

  IndexInfo indexInfo();

  UUID indexId();

  String value();

  UUID personId();

  boolean currentInd();
}
