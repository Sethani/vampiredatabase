package nl.sol.vampiredatabase.person.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.metadata.HistoryGroupRepository;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import nl.sol.vampiredatabase.indextag.model.IndexTagReference;
import nl.sol.vampiredatabase.indextag.repository.IndexTagRepository;
import nl.sol.vampiredatabase.info.model.EnrichedInfo;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.note.model.NoteVersion;
import nl.sol.vampiredatabase.note.service.NoteService;
import nl.sol.vampiredatabase.person.model.EnrichedPerson;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonView;
import nl.sol.vampiredatabase.person.model.ReferencedPerson;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import nl.sol.vampiredatabase.tag.model.EnrichedTag;
import nl.sol.vampiredatabase.tag.model.TagTarget;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.repository.TagRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class EnrichedPersonService {

  private final DSLContext dsl;
  private final PersonService personService;
  private final PersonRepository personRepository;
  private final InfoRepository infoRepository;
  private final TagRepository tagRepository;
  private final IndexInfoRepository indexInfoRepository;
  private final IndexTagRepository indexTagRepository;
  private final NoteService noteService;
  private final HistoryGroupRepository historyGroupRepository;
  private final SecurityTagAccessService securityTagAccessService;
  private final PersonDisplayNameService personDisplayNameService;

  public EnrichedPersonService(
      DSLContext dsl,
      PersonService personService,
      PersonRepository personRepository,
      InfoRepository infoRepository,
      TagRepository tagRepository,
      IndexInfoRepository indexInfoRepository,
      IndexTagRepository indexTagRepository,
      NoteService noteService,
      HistoryGroupRepository historyGroupRepository,
      SecurityTagAccessService securityTagAccessService,
      PersonDisplayNameService personDisplayNameService) {
    this.dsl = dsl;
    this.personService = personService;
    this.personRepository = personRepository;
    this.infoRepository = infoRepository;
    this.tagRepository = tagRepository;
    this.indexInfoRepository = indexInfoRepository;
    this.indexTagRepository = indexTagRepository;
    this.noteService = noteService;
    this.historyGroupRepository = historyGroupRepository;
    this.securityTagAccessService = securityTagAccessService;
    this.personDisplayNameService = personDisplayNameService;
  }

  public EnrichedPerson getCurrent(AuthenticatedUser actor, UUID entityId) {
    OffsetDateTime snapshotTimestamp = OffsetDateTime.now();
    PersonVersion person = personService.getCurrent(actor, entityId);
    Set<UUID> grantedTags = personRepository.findGrantedSecurityTags(dsl, actor.id());
    List<InfoVersion> visibleInfos =
        filterAccessible(
            infoRepository.findCurrentByPersonId(dsl, entityId, actor.id()), actor, grantedTags);
    List<TagVersion> visibleTags =
        filterAccessible(
            tagRepository.findCurrentByPersonId(dsl, entityId, actor.id()), actor, grantedTags);

    return enrich(
        actor,
        grantedTags,
        snapshotTimestamp,
        person,
        visibleInfos,
        visibleTags,
        filterAccessible(
            personRepository.findAllByEntityId(dsl, entityId, actor.id()), actor, grantedTags),
        filterAccessible(
            infoRepository.findAllByPersonId(dsl, entityId, actor.id()), actor, grantedTags),
        filterAccessible(
            tagRepository.findAllByPersonId(dsl, entityId, actor.id()), actor, grantedTags));
  }

  public EnrichedPerson getVersionAt(
      AuthenticatedUser actor, UUID entityId, OffsetDateTime timestamp) {
    PersonVersion person = personService.getVersionAt(actor, entityId, timestamp);
    Set<UUID> grantedTags = personRepository.findGrantedSecurityTags(dsl, actor.id());
    List<InfoVersion> visibleInfos =
        filterAccessible(
            infoRepository.findByPersonIdAt(dsl, entityId, timestamp, actor.id()),
            actor,
            grantedTags);
    List<TagVersion> visibleTags =
        filterAccessible(
            tagRepository.findByPersonIdAt(dsl, entityId, timestamp, actor.id()),
            actor,
            grantedTags);

    return enrich(
        actor,
        grantedTags,
        timestamp,
        person,
        visibleInfos,
        visibleTags,
        filterAccessible(
            personRepository.findAllByEntityId(dsl, entityId, actor.id()), actor, grantedTags),
        filterAccessible(
            infoRepository.findAllByPersonId(dsl, entityId, actor.id()), actor, grantedTags),
        filterAccessible(
            tagRepository.findAllByPersonId(dsl, entityId, actor.id()), actor, grantedTags));
  }

  public List<EnrichedPerson> listVersionsBetween(
      AuthenticatedUser actor, UUID entityId, OffsetDateTime from, OffsetDateTime until) {
    Set<UUID> grantedTags = personRepository.findGrantedSecurityTags(dsl, actor.id());
    List<PersonVersion> personHistory =
        filterAccessible(
            personRepository.findAllByEntityId(dsl, entityId, actor.id()), actor, grantedTags);
    if (personHistory.isEmpty()) {
      throw new NoSuchElementException("Person not found");
    }

    List<InfoVersion> infoHistory =
        filterAccessible(
            infoRepository.findAllByPersonId(dsl, entityId, actor.id()), actor, grantedTags);
    List<TagVersion> tagHistory =
        filterAccessible(
            tagRepository.findAllByPersonId(dsl, entityId, actor.id()), actor, grantedTags);

    List<Edit> changeRevisions = historyGroupRepository.findBetween(dsl, entityId, from, until);

    List<EnrichedPerson> result = new ArrayList<>();
    for (Edit revision : changeRevisions) {
      try {
        result.add(getVersionAt(actor, entityId, revision.editedAt()));
      } catch (NoSuchElementException | SecurityException ignored) {
        // Skip windows where the person itself is not visible to the caller.
      }
    }
    return result;
  }

  private EnrichedPerson enrich(
      AuthenticatedUser actor,
      Set<UUID> grantedTags,
      OffsetDateTime snapshotTimestamp,
      PersonVersion person,
      List<InfoVersion> visibleInfos,
      List<TagVersion> visibleTags,
      List<PersonVersion> personHistory,
      List<InfoVersion> infoHistory,
      List<TagVersion> tagHistory) {
    Edit aggregateLastEdit =
        historyGroupRepository
            .findLatestForPersonAtOrBefore(dsl, person.entityId(), snapshotTimestamp)
            .orElse(person.lastEdit());
    Optional<Edit> aggregateNextEdit =
        historyGroupRepository.findNextForPersonAfter(dsl, person.entityId(), snapshotTimestamp);
    boolean isFirst =
        historyGroupRepository
            .findEarliestForPerson(dsl, person.entityId())
            .map(first -> first.sameRevisionAs(aggregateLastEdit))
            .orElse(true);
    List<EnrichedInfo> enrichedInfos =
        visibleInfos.stream()
            .flatMap(
                info ->
                    visibleIndexInfo(info.indexId(), actor, grantedTags)
                        .map(
                            indexInfo ->
                                Stream.of(
                                    new EnrichedInfo(
                                        info,
                                        indexInfo,
                                        wasEditedInLastRevision(info, aggregateLastEdit))))
                        .orElseGet(Stream::empty))
            .toList();
    List<EnrichedTag> enrichedTags =
        visibleTags.stream()
            .map(
                tag ->
                    enrichTag(
                        actor, grantedTags, snapshotTimestamp, tag, aggregateLastEdit, true, false))
            .toList();

    return new EnrichedPerson(
        person, enrichedInfos, enrichedTags, aggregateLastEdit, aggregateNextEdit, isFirst);
  }

  private Optional<IndexInfo> visibleIndexInfo(
      UUID indexId, AuthenticatedUser actor, Set<UUID> grantedTags) {
    return indexInfoRepository
        .findById(dsl, indexId)
        .filter(
            indexInfo ->
                securityTagAccessService.canAccess(
                    actor, indexInfo.indexDataSecurityId(), false, grantedTags));
  }

  private List<NoteVersion> visibleNotes(
      AuthenticatedUser actor, UUID indexTagId, OffsetDateTime timestamp) {
    return noteService.getForTargetAt(actor, "index_tag", indexTagId, timestamp);
  }

  EnrichedTag enrichTagAt(
      AuthenticatedUser actor,
      OffsetDateTime timestamp,
      TagVersion tagVersion,
      boolean includeChildren) {
    Set<UUID> grantedTags = personRepository.findGrantedSecurityTags(dsl, actor.id());
    return enrichTag(actor, grantedTags, timestamp, tagVersion, null, includeChildren, true);
  }

  private EnrichedTag enrichTag(
      AuthenticatedUser actor,
      Set<UUID> grantedTags,
      OffsetDateTime snapshotTimestamp,
      TagVersion tag,
      Edit aggregateLastEdit,
      boolean includeChildren,
      boolean nestedSummary) {
    UUID relatedPersonId = relatedPersonEntityId(tag);
    UUID ownerPersonId = ownerPersonEntityId(tag);
    Optional<IndexTagReference> relatedIndexTag = relatedIndexTag(tag, actor);
    Optional<TagTarget> target =
        nestedSummary
            ? personTarget(grantedTags, actor, ownerPersonId, snapshotTimestamp)
            : directTarget(grantedTags, actor, relatedPersonId, relatedIndexTag, snapshotTimestamp);
    return new EnrichedTag(
        tag,
        tagName(tag, actor),
        relatedIndexTag,
        relatedPersonId,
        shallowPerson(actor, relatedPersonId, snapshotTimestamp),
        ownerPersonId,
        nestedSummary ? shallowPerson(actor, ownerPersonId, snapshotTimestamp) : Optional.empty(),
        target,
        includeChildren
            ? childTags(actor, grantedTags, snapshotTimestamp, tag.entityId())
            : List.of(),
        visibleNotes(actor, tag.indexId(), snapshotTimestamp),
        aggregateLastEdit != null && wasEditedInLastRevision(tag, aggregateLastEdit));
  }

  private List<EnrichedTag> childTags(
      AuthenticatedUser actor,
      Set<UUID> grantedTags,
      OffsetDateTime snapshotTimestamp,
      UUID relatedTagId) {
    return filterAccessible(
            tagRepository.findByRelatedTagIdAt(dsl, relatedTagId, snapshotTimestamp, actor.id()),
            actor,
            grantedTags)
        .stream()
        .map(tag -> enrichTag(actor, grantedTags, snapshotTimestamp, tag, null, false, true))
        .toList();
  }

  private Optional<PersonView> shallowPerson(
      AuthenticatedUser actor, UUID personEntityId, OffsetDateTime snapshotTimestamp) {
    if (personEntityId == null) {
      return Optional.empty();
    }

    try {
      return Optional.of(
          new ReferencedPerson(
              personService.getVersionAt(actor, personEntityId, snapshotTimestamp),
              referencedPersonDisplayName(actor, personEntityId, snapshotTimestamp)));
    } catch (RuntimeException ex) {
      return Optional.empty();
    }
  }

  private String referencedPersonDisplayName(
      AuthenticatedUser actor, UUID personEntityId, OffsetDateTime snapshotTimestamp) {
    Map<UUID, IndexInfo> indexInfoById =
        indexInfoRepository.findAll(dsl).stream()
            .collect(Collectors.toMap(IndexInfo::id, Function.identity()));
    return personDisplayNameService.displayName(
        infoRepository.findByPersonIdAt(dsl, personEntityId, snapshotTimestamp, actor.id()),
        indexInfoById);
  }

  private Optional<IndexTagReference> relatedIndexTag(TagVersion tag, AuthenticatedUser actor) {
    if (tag.relatedIndexTagId() == null) {
      return Optional.empty();
    }
    return indexTagRepository.findReferenceById(dsl, tag.relatedIndexTagId(), languageId(actor));
  }

  private String tagName(TagVersion tag, AuthenticatedUser actor) {
    String displayName =
        indexTagRepository
            .findReferenceById(dsl, tag.indexId(), languageId(actor))
            .map(IndexTagReference::displayName)
            .orElse(tag.indexId().toString());
    return tag.statusCurrentInd() ? displayName : formerPrefix(actor) + " " + displayName;
  }

  private UUID relatedPersonEntityId(TagVersion tag) {
    if (tag.relatedTagId() == null) {
      return null;
    }
    return tagRepository
        .findRelatedPersonEntityIdAt(dsl, tag.relatedTagId(), tag.lastEdit().editedAt())
        .orElse(null);
  }

  private UUID ownerPersonEntityId(TagVersion tag) {
    return tag.personId();
  }

  private Optional<TagTarget> directTarget(
      Set<UUID> grantedTags,
      AuthenticatedUser actor,
      UUID relatedPersonId,
      Optional<IndexTagReference> relatedIndexTag,
      OffsetDateTime snapshotTimestamp) {
    if (relatedPersonId != null) {
      return personTarget(grantedTags, actor, relatedPersonId, snapshotTimestamp);
    }
    if (relatedIndexTag.isPresent()) {
      IndexTagReference target = relatedIndexTag.orElseThrow();
      return Optional.of(TagTarget.tag(target.id(), target.displayName()));
    }
    return Optional.empty();
  }

  private Optional<TagTarget> personTarget(
      Set<UUID> grantedTags,
      AuthenticatedUser actor,
      UUID personEntityId,
      OffsetDateTime snapshotTimestamp) {
    if (personEntityId == null) {
      return Optional.empty();
    }
    return Optional.of(
        TagTarget.person(personEntityId, shallowPerson(actor, personEntityId, snapshotTimestamp)));
  }

  private String languageId(AuthenticatedUser actor) {
    return actor.languageId() == null ? "EN" : actor.languageId();
  }

  private String formerPrefix(AuthenticatedUser actor) {
    String languageId = languageId(actor).toUpperCase(java.util.Locale.ROOT);
    return switch (languageId) {
      case "NL" -> "Voormalig";
      case "DE" -> "Ehemalig";
      default -> "Former";
    };
  }

  private boolean wasEditedInLastRevision(VersionedEntity version, Edit aggregateLastEdit) {
    return version.lastEdit().sameRevisionAs(aggregateLastEdit);
  }

  private <T extends VersionedEntity> List<T> filterAccessible(
      List<T> versions, AuthenticatedUser actor, Set<UUID> grantedTags) {
    return versions.stream()
        .filter(
            version ->
                securityTagAccessService.canRead(
                    actor,
                    version.lastEdit().userId(),
                    version.indexDataSecurityId(),
                    version.privacyInd(),
                    grantedTags))
        .toList();
  }
}
