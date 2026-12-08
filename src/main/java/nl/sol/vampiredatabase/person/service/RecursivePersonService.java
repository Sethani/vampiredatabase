package nl.sol.vampiredatabase.person.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.person.model.EnrichedPerson;
import nl.sol.vampiredatabase.person.model.PersonView;
import nl.sol.vampiredatabase.person.model.RecursivePerson;
import nl.sol.vampiredatabase.tag.model.RecursiveTag;
import nl.sol.vampiredatabase.tag.model.TagTarget;

@ApplicationScoped
public class RecursivePersonService {

  private final EnrichedPersonService enrichedPersonService;

  public RecursivePersonService(EnrichedPersonService enrichedPersonService) {
    this.enrichedPersonService = enrichedPersonService;
  }

  public PersonView getCurrent(AuthenticatedUser actor, UUID entityId, int level) {
    if (level <= 0) {
      return enrichedPersonService.getCurrent(actor, entityId);
    }

    EnrichedPerson base = enrichedPersonService.getCurrent(actor, entityId);
    return toRecursivePerson(actor, base, level, OffsetDateTime.now());
  }

  public PersonView getVersionAt(
      AuthenticatedUser actor, UUID entityId, OffsetDateTime timestamp, int level) {
    if (level <= 0) {
      return enrichedPersonService.getVersionAt(actor, entityId, timestamp);
    }

    EnrichedPerson base = enrichedPersonService.getVersionAt(actor, entityId, timestamp);
    return toRecursivePerson(actor, base, level, timestamp);
  }

  private RecursivePerson toRecursivePerson(
      AuthenticatedUser actor, EnrichedPerson base, int level, OffsetDateTime timestamp) {
    List<RecursiveTag> recursiveTags = new ArrayList<>();
    for (var tag : base.tags()) {
      recursiveTags.add(toRecursiveTag(actor, tag, level, timestamp, false));
    }

    return new RecursivePerson(
        level,
        base.person(),
        base.infos(),
        recursiveTags,
        base.lastEdit(),
        base.nextEdit(),
        base.isFirst());
  }

  private RecursiveTag toRecursiveTag(
      AuthenticatedUser actor,
      nl.sol.vampiredatabase.tag.model.EnrichedTag baseTag,
      int level,
      OffsetDateTime timestamp,
      boolean nested) {
    int nextLevel = Math.max(level - 1, 0);
    List<RecursiveTag> childTags = new ArrayList<>();
    if (level > 0) {
      List<nl.sol.vampiredatabase.tag.model.EnrichedTag> sourceChildTags =
          baseTag.childTags().isEmpty()
              ? enrichedPersonService.enrichTagAt(actor, timestamp, baseTag.tag(), true).childTags()
              : baseTag.childTags();
      for (var childTag : sourceChildTags) {
        var childBase =
            nextLevel > 0
                ? enrichedPersonService.enrichTagAt(actor, timestamp, childTag.tag(), true)
                : childTag;
        childTags.add(toRecursiveTag(actor, childBase, nextLevel, timestamp, true));
      }
    }

    return new RecursiveTag(
        baseTag.tag(),
        baseTag.name(),
        baseTag.relatedIndexTag(),
        baseTag.relatedPersonId(),
        resolveRelatedPerson(actor, baseTag.relatedPersonId(), nextLevel, timestamp),
        baseTag.ownerPersonId(),
        nested
            ? resolveRelatedPerson(actor, baseTag.ownerPersonId(), level, timestamp)
            : Optional.empty(),
        expandTarget(actor, baseTag.target(), nextLevel, timestamp),
        childTags,
        baseTag.notes(),
        baseTag.wasEditedInLastRevision());
  }

  private Optional<TagTarget> expandTarget(
      AuthenticatedUser actor,
      Optional<TagTarget> target,
      int nextLevel,
      OffsetDateTime timestamp) {
    if (target.isEmpty()) {
      return Optional.empty();
    }

    TagTarget value = target.orElseThrow();
    if (!"person".equals(value.type())) {
      return target;
    }

    return Optional.of(
        TagTarget.person(
            value.id(), resolveRelatedPerson(actor, value.id(), nextLevel, timestamp)));
  }

  private Optional<PersonView> resolveRelatedPerson(
      AuthenticatedUser actor,
      UUID relatedPersonEntityId,
      int nextLevel,
      OffsetDateTime timestamp) {
    if (relatedPersonEntityId == null) {
      return Optional.empty();
    }

    try {
      return Optional.of(getVersionAt(actor, relatedPersonEntityId, timestamp, nextLevel));
    } catch (RuntimeException ex) {
      return Optional.empty();
    }
  }
}
