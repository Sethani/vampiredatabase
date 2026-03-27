package nl.sol.vampiredatabase.tag.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.indextag.model.IndexTagReference;
import nl.sol.vampiredatabase.note.model.NoteVersion;
import nl.sol.vampiredatabase.person.model.PersonView;

public record EnrichedTag(
    TagVersion tag,
    String name,
    Optional<IndexTagReference> relatedIndexTag,
    UUID relatedPersonId,
    Optional<PersonView> relatedPerson,
    UUID ownerPersonId,
    Optional<PersonView> ownerPerson,
    Optional<TagTarget> target,
    java.util.List<EnrichedTag> childTags,
    java.util.List<NoteVersion> notes,
    boolean wasEditedInLastRevision)
    implements TagView {

  public EnrichedTag(TagVersion tag, boolean wasEditedInLastRevision) {
    this(
        tag,
        null,
        Optional.empty(),
        null,
        Optional.empty(),
        null,
        Optional.empty(),
        Optional.empty(),
        java.util.List.of(),
        java.util.List.of(),
        wasEditedInLastRevision);
  }

  @Override
  public UUID id() {
    return tag.id();
  }

  @Override
  public UUID entityId() {
    return tag.entityId();
  }

  @Override
  public UUID indexDataSecurityId() {
    return tag.indexDataSecurityId();
  }

  @Override
  public boolean privacyInd() {
    return tag.privacyInd();
  }

  @Override
  public UUID relatedTagId() {
    return tag.relatedTagId();
  }

  @Override
  public UUID relatedIndexTagId() {
    return tag.relatedIndexTagId();
  }

  @Override
  public UUID relatedPersonId() {
    return relatedPersonId;
  }

  @Override
  public UUID ownerPersonId() {
    return ownerPersonId;
  }

  @Override
  public Edit lastEdit() {
    return tag.lastEdit();
  }

  @Override
  public Optional<Edit> nextEdit() {
    return tag.nextEdit();
  }

  @Override
  public boolean isFirst() {
    return tag.isFirst();
  }

  @Override
  public boolean currentInd() {
    return tag.statusCurrentInd();
  }
}
