package nl.sol.vampiredatabase.event.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.metadata.HistoryGroupRepository;
import nl.sol.vampiredatabase.event.model.EnrichedEvent;
import nl.sol.vampiredatabase.event.model.EnrichedEventParticipant;
import nl.sol.vampiredatabase.event.model.EventVersion;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion;
import nl.sol.vampiredatabase.eventparticipant.repository.EventParticipantRepository;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import nl.sol.vampiredatabase.indextag.model.IndexTagReference;
import nl.sol.vampiredatabase.indextag.repository.IndexTagRepository;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.person.model.PersonView;
import nl.sol.vampiredatabase.person.model.ReferencedPerson;
import nl.sol.vampiredatabase.person.service.PersonDisplayNameService;
import nl.sol.vampiredatabase.person.service.PersonService;
import org.jooq.DSLContext;

@ApplicationScoped
public class EnrichedEventService {

  private final DSLContext dsl;
  private final EventService eventService;
  private final EventParticipantRepository eventParticipantRepository;
  private final IndexTagRepository indexTagRepository;
  private final InfoRepository infoRepository;
  private final IndexInfoRepository indexInfoRepository;
  private final PersonService personService;
  private final PersonDisplayNameService personDisplayNameService;
  private final HistoryGroupRepository historyGroupRepository;

  public EnrichedEventService(
      DSLContext dsl,
      EventService eventService,
      EventParticipantRepository eventParticipantRepository,
      IndexTagRepository indexTagRepository,
      InfoRepository infoRepository,
      IndexInfoRepository indexInfoRepository,
      PersonService personService,
      PersonDisplayNameService personDisplayNameService,
      HistoryGroupRepository historyGroupRepository) {
    this.dsl = dsl;
    this.eventService = eventService;
    this.eventParticipantRepository = eventParticipantRepository;
    this.indexTagRepository = indexTagRepository;
    this.infoRepository = infoRepository;
    this.indexInfoRepository = indexInfoRepository;
    this.personService = personService;
    this.personDisplayNameService = personDisplayNameService;
    this.historyGroupRepository = historyGroupRepository;
  }

  public EnrichedEvent getCurrent(AuthenticatedUser actor, UUID entityId) {
    OffsetDateTime snapshotTimestamp = OffsetDateTime.now();
    EventVersion event = eventService.getCurrent(actor, entityId);
    List<EventParticipantVersion> participants =
        eventParticipantRepository.findCurrentByEventId(dsl, entityId, actor.id());
    return enrich(actor, snapshotTimestamp, event, participants);
  }

  public EnrichedEvent getVersionAt(
      AuthenticatedUser actor, UUID entityId, OffsetDateTime timestamp) {
    EventVersion event = eventService.getVersionAt(actor, entityId, timestamp);
    List<EventParticipantVersion> participants =
        eventParticipantRepository.findByEventIdAt(dsl, entityId, timestamp, actor.id());
    return enrich(actor, timestamp, event, participants);
  }

  public List<EnrichedEvent> listVersionsBetween(
      AuthenticatedUser actor, UUID entityId, OffsetDateTime from, OffsetDateTime until) {
    List<Edit> changeRevisions =
        historyGroupRepository.findBetween(dsl, "event", entityId, from, until);
    if (changeRevisions.isEmpty()) {
      throw new NoSuchElementException("Event not found");
    }

    List<EnrichedEvent> result = new ArrayList<>();
    for (Edit revision : changeRevisions) {
      try {
        result.add(getVersionAt(actor, entityId, revision.editedAt()));
      } catch (NoSuchElementException | SecurityException ignored) {
        // Skip revisions where the event itself is not visible to the caller.
      }
    }
    return result;
  }

  private EnrichedEvent enrich(
      AuthenticatedUser actor,
      OffsetDateTime snapshotTimestamp,
      EventVersion event,
      List<EventParticipantVersion> participants) {
    Edit aggregateLastEdit =
        historyGroupRepository
            .findLatestForTargetAtOrBefore(dsl, "event", event.entityId(), snapshotTimestamp)
            .orElse(event.lastEdit());
    Optional<Edit> aggregateNextEdit =
        historyGroupRepository.findNextForTargetAfter(
            dsl, "event", event.entityId(), snapshotTimestamp);
    boolean isFirst =
        historyGroupRepository
            .findEarliestForTarget(dsl, "event", event.entityId())
            .map(first -> first.sameRevisionAs(aggregateLastEdit))
            .orElse(true);

    return new EnrichedEvent(
        event,
        domain(event.domainId(), languageId(actor)),
        referencedPerson(actor, event.hostId(), snapshotTimestamp),
        participants.stream()
            .map(
                participant ->
                    new EnrichedEventParticipant(
                        participant,
                        referencedPerson(
                            actor, participant.participantEntityId(), snapshotTimestamp),
                        participant.lastEdit().sameRevisionAs(aggregateLastEdit)))
            .toList(),
        aggregateLastEdit,
        aggregateNextEdit,
        isFirst);
  }

  private Optional<IndexTagReference> domain(UUID domainId, String languageId) {
    if (domainId == null) {
      return Optional.empty();
    }
    return indexTagRepository.findReferenceById(dsl, domainId, languageId);
  }

  private Optional<PersonView> referencedPerson(
      AuthenticatedUser actor, UUID personEntityId, OffsetDateTime snapshotTimestamp) {
    if (personEntityId == null) {
      return Optional.empty();
    }

    try {
      return Optional.of(
          new ReferencedPerson(
              personService.getVersionAt(actor, personEntityId, snapshotTimestamp),
              referencedPersonDisplayName(actor, personEntityId, snapshotTimestamp)));
    } catch (RuntimeException exception) {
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

  private String languageId(AuthenticatedUser actor) {
    return actor.languageId() == null ? "EN" : actor.languageId();
  }
}
