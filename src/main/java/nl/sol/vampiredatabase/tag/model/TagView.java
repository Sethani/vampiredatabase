package nl.sol.vampiredatabase.tag.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;
import nl.sol.vampiredatabase.indextag.model.IndexTagReference;
import nl.sol.vampiredatabase.note.model.NoteVersion;
import nl.sol.vampiredatabase.person.model.PersonView;

public interface TagView extends VersionedEntity {
  TagVersion tag();

  String name();

  default UUID indexId() {
    return tag().indexId();
  }

  UUID relatedTagId();

  UUID relatedIndexTagId();

  Optional<IndexTagReference> relatedIndexTag();

  UUID relatedPersonId();

  Optional<? extends PersonView> relatedPerson();

  UUID ownerPersonId();

  Optional<? extends PersonView> ownerPerson();

  Optional<TagTarget> target();

  java.util.List<? extends TagView> childTags();

  java.util.List<NoteVersion> notes();

  boolean wasEditedInLastRevision();

  boolean currentInd();
}
