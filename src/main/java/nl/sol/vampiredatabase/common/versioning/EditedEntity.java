package nl.sol.vampiredatabase.common.versioning;

import java.util.Optional;
import nl.sol.vampiredatabase.common.metadata.Edit;

public interface EditedEntity {
  Edit lastEdit();

  Optional<Edit> nextEdit();

  boolean isFirst();
}
