package nl.sol.vampiredatabase.person.model;

import java.util.List;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;
import nl.sol.vampiredatabase.info.model.InfoView;
import nl.sol.vampiredatabase.tag.model.TagView;

public interface PersonView extends VersionedEntity {
  PersonVersion person();

  List<? extends InfoView> infos();

  List<? extends TagView> tags();

  int level();
}
