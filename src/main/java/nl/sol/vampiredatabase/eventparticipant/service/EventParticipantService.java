package nl.sol.vampiredatabase.eventparticipant.service;

import static nl.sol.vampiredatabase.jooq.Tables.EVENT;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.event.model.EventAttendanceWriteRequest;
import nl.sol.vampiredatabase.event.service.EventService;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantWriteRequest;
import nl.sol.vampiredatabase.eventparticipant.repository.EventParticipantRepository;
import nl.sol.vampiredatabase.person.service.PersonService;
import org.jooq.DSLContext;

@ApplicationScoped
public class EventParticipantService
    extends AbstractVersionedService<EventParticipantVersion, EventParticipantWriteRequest> {

  private final SecurityTagAccessService securityTagAccessService;
  private final EventParticipantRepository repository;
  private final EventService eventService;
  private final PersonService personService;

  public EventParticipantService(
      DSLContext dsl,
      EventParticipantRepository repository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService,
      EventService eventService,
      PersonService personService) {
    super(dsl, repository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.securityTagAccessService = securityTagAccessService;
    this.repository = repository;
    this.eventService = eventService;
    this.personService = personService;
  }

  /** Changes only this person's attendance; event hosting and other guests are untouched. */
  public UUID saveAttendance(
      AuthenticatedUser actor,
      UUID eventReference,
      UUID personId,
      EventAttendanceWriteRequest attendance) {
    requireEditPermission(actor);
    UUID eventId = eventService.getById(actor, eventReference).entityId();
    personService.getCurrent(actor, personId);
    return dsl()
        .transactionResult(
            configuration -> {
              DSLContext tx = configuration.dsl();
              // Serialize repeated/concurrent person-page registrations for the same event.
              tx.select(EVENT.ID)
                  .from(EVENT)
                  .where(EVENT.ENTITY_ID.eq(eventId).and(EVENT.CURRENT_IND.isTrue()))
                  .forUpdate()
                  .fetchOptional()
                  .orElseThrow(() -> new NoSuchElementException("Event not found"));
              EventParticipantVersion current =
                  repository.findCurrentByEventId(tx, eventId, actor.id()).stream()
                      .filter(row -> personId.equals(row.participantEntityId()))
                      .findFirst()
                      .orElse(null);
              if (!attendance.attending() && current == null) return eventId;
              EventParticipantWriteRequest request =
                  attendance.attending()
                      ? new EventParticipantWriteRequest(
                          eventId,
                          personId,
                          current == null ? "guest" : current.status(),
                          attendance.hospitalityGranted(),
                          attendance.hospitalityComment())
                      : null;
              if (current != null && request != null && isUnchanged(current, request))
                return eventId;
              UUID entityId = current == null ? UUID.randomUUID() : current.entityId();
              var context = createVersioningContext(tx, actor.id(), entityId, current, request);
              if (current != null) {
                repository.markNotCurrent(tx, current.id());
                metadataRepository().closeActive(tx, itemType(), current.id(), context);
              }
              if (request != null) {
                UUID versionId = repository.insertVersion(tx, entityId, request);
                metadataRepository().create(tx, itemType(), versionId, context);
              }
              return eventId;
            });
  }

  @Override
  public EventParticipantVersion create(
      nl.sol.vampiredatabase.auth.model.AuthenticatedUser actor,
      EventParticipantWriteRequest request) {
    requireEditPermission(actor);
    return super.create(actor, request);
  }

  @Override
  public EventParticipantVersion update(
      nl.sol.vampiredatabase.auth.model.AuthenticatedUser actor,
      UUID entityId,
      EventParticipantWriteRequest request) {
    requireEditPermission(actor);
    return super.update(actor, entityId, request);
  }

  @Override
  public void delete(nl.sol.vampiredatabase.auth.model.AuthenticatedUser actor, UUID entityId) {
    requireEditPermission(actor);
    super.delete(actor, entityId);
  }

  @Override
  protected String itemType() {
    return "event_participant";
  }

  @Override
  protected String notFoundMessage() {
    return "Event participant not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write event participant";
  }

  @Override
  protected boolean isUnchanged(
      EventParticipantVersion current, EventParticipantWriteRequest request) {
    return java.util.Objects.equals(current.eventEntityId(), request.eventEntityId())
        && java.util.Objects.equals(current.participantEntityId(), request.participantEntityId())
        && java.util.Objects.equals(current.status(), request.status())
        && current.hospitalityGranted() == request.hospitalityGranted()
        && java.util.Objects.equals(current.hospitalityComment(), request.hospitalityComment());
  }

  @Override
  protected Set<AggregateTarget> rollbackTargets(
      org.jooq.DSLContext dsl,
      UUID entityId,
      EventParticipantVersion current,
      EventParticipantWriteRequest request) {
    if (request != null) {
      return Set.of(new AggregateTarget("event", request.eventEntityId()));
    }
    if (current != null) {
      return Set.of(new AggregateTarget("event", current.eventEntityId()));
    }
    return Set.of();
  }

  @Override
  protected AggregateTarget changeSetOwner(
      org.jooq.DSLContext dsl,
      UUID entityId,
      EventParticipantVersion current,
      EventParticipantWriteRequest request) {
    if (request != null) {
      return new AggregateTarget("event", request.eventEntityId());
    }
    if (current != null) {
      return new AggregateTarget("event", current.eventEntityId());
    }
    return null;
  }

  private void requireEditPermission(nl.sol.vampiredatabase.auth.model.AuthenticatedUser actor) {
    if (!securityTagAccessService.hasAnyPermission(actor, "Keeper", "Admin")) {
      throw new SecurityException("User cannot edit events");
    }
  }
}
