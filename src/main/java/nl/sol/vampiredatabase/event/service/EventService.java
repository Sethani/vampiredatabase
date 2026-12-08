package nl.sol.vampiredatabase.event.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.metadata.VersioningContext;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.event.model.EventVersion;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import nl.sol.vampiredatabase.event.repository.EventRepository;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

@ApplicationScoped
public class EventService extends AbstractVersionedService<EventVersion, EventWriteRequest> {

  private final DSLContext dsl;
  private final EventRepository repository;
  private final SecurityTagAccessService securityTagAccessService;

  public EventService(
      DSLContext dsl,
      EventRepository eventRepository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService) {
    super(dsl, eventRepository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.dsl = dsl;
    this.repository = eventRepository;
    this.securityTagAccessService = securityTagAccessService;
  }

  public EventVersion getById(AuthenticatedUser actor, UUID reference) {
    UUID entityId = resolveEntityId(reference);
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    EventVersion event =
        repository
            .findCurrentByEntityIdAnyAccess(dsl, entityId)
            .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
    requireReadAccess(actor, event, grantedTags);
    return event;
  }

  public List<EventVersion> listByHost(AuthenticatedUser actor, UUID hostEntityId) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findCurrentByHostEntityId(dsl, hostEntityId, actor.id()).stream()
        .filter(event -> canAccess(actor, event, grantedTags))
        .toList();
  }

  public List<EventVersion> listVisible(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findAllCurrentAnyAccess(dsl).stream()
        .filter(event -> canAccess(actor, event, grantedTags))
        .toList();
  }

  @Override
  public EventVersion create(AuthenticatedUser actor, EventWriteRequest request) {
    requireEditPermission(actor);
    validateRequest(actor, request);
    return super.create(actor, request);
  }

  @Override
  public EventVersion update(AuthenticatedUser actor, UUID id, EventWriteRequest request) {
    requireEditPermission(actor);
    validateRequest(actor, request);
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          UUID entityId = resolveEntityId(id);
          EventVersion current =
              repository
                  .findCurrentByEntityIdAnyAccess(tx, entityId)
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          requireReadAccess(actor, current, grantedTags);
          requireTargetAccess(actor, request, grantedTags);

          if (isUnchanged(current, request)) {
            return current;
          }

          VersioningContext context =
              createVersioningContext(tx, actor.id(), current.entityId(), current, request);
          repository.markNotCurrent(tx, current.id());
          metadataRepository().closeActive(tx, itemType(), current.id(), context);

          UUID versionId = repository.insertVersion(tx, current.entityId(), request);
          metadataRepository().create(tx, itemType(), versionId, context);
          return repository.findCurrentByEntityIdAnyAccess(tx, current.entityId()).orElseThrow();
        });
  }

  @Override
  public void delete(AuthenticatedUser actor, UUID id) {
    requireEditPermission(actor);
    dsl.transaction(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          UUID entityId = resolveEntityId(id);
          EventVersion current =
              repository
                  .findCurrentByEntityIdAnyAccess(tx, entityId)
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          requireReadAccess(actor, current, grantedTags);

          VersioningContext context =
              createVersioningContext(tx, actor.id(), current.entityId(), current, null);
          repository.markNotCurrent(tx, current.id());
          metadataRepository().closeActive(tx, itemType(), current.id(), context);
        });
  }

  @Override
  public EventVersion getCurrent(AuthenticatedUser actor, UUID entityId) {
    return getById(actor, entityId);
  }

  @Override
  public EventVersion getVersionAt(AuthenticatedUser actor, UUID id, OffsetDateTime timestamp) {
    UUID entityId = resolveEntityId(id);
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    EventVersion event =
        repository
            .findByEntityIdAtAnyAccess(dsl, entityId, timestamp)
            .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
    requireReadAccess(actor, event, grantedTags);
    return event;
  }

  @Override
  public List<EventVersion> listVersionsBetween(
      AuthenticatedUser actor, UUID id, OffsetDateTime from, OffsetDateTime until) {
    UUID entityId = resolveEntityId(id);
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findVersionsBetweenAnyAccess(dsl, entityId, from, until).stream()
        .filter(event -> canAccess(actor, event, grantedTags))
        .toList();
  }

  @Override
  protected String itemType() {
    return "event";
  }

  @Override
  protected String notFoundMessage() {
    return "Event not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write event with requested security";
  }

  @Override
  protected boolean isUnchanged(EventVersion current, EventWriteRequest request) {
    return java.util.Objects.equals(current.name(), request.name())
        && java.util.Objects.equals(current.address(), request.address())
        && java.util.Objects.equals(current.eventDate(), request.eventDate())
        && java.util.Objects.equals(current.startTime(), request.startTime())
        && java.util.Objects.equals(current.endTime(), request.endTime())
        && java.util.Objects.equals(current.domainId(), request.domainId())
        && java.util.Objects.equals(current.hostId(), request.hostId())
        && java.util.Objects.equals(current.description(), request.description())
        && java.util.Objects.equals(current.urlEn(), request.urlEn())
        && java.util.Objects.equals(current.urlDe(), request.urlDe())
        && java.util.Objects.equals(current.urlNl(), request.urlNl())
        && java.util.Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd();
  }

  private void requireEditPermission(AuthenticatedUser actor) {
    if (!securityTagAccessService.hasAnyPermission(actor, "Keeper", "Admin")) {
      throw new SecurityException("User cannot edit events");
    }
  }

  private void validateRequest(AuthenticatedUser actor, EventWriteRequest request) {
    if (request.hostId() != null
        && !dsl.fetchExists(
            DSL.table(DSL.name("person")),
            DSL.field(DSL.name("person", "entity_id"), UUID.class)
                .eq(request.hostId())
                .and(DSL.field(DSL.name("person", "current_ind"), Boolean.class).eq(true)))) {
      throw new NoSuchElementException("Person not found");
    }
  }

  private boolean canAccess(AuthenticatedUser actor, EventVersion event, Set<UUID> grantedTags) {
    return actor.personEntityId() != null && actor.personEntityId().equals(event.hostId())
        || securityTagAccessService.canAccess(
            actor,
            event.lastEdit().userId(),
            event.indexDataSecurityId(),
            event.privacyInd(),
            grantedTags);
  }

  private void requireReadAccess(
      AuthenticatedUser actor, EventVersion event, Set<UUID> grantedTags) {
    if (!canAccess(actor, event, grantedTags)) {
      throw new SecurityException("User cannot access entity");
    }
  }

  private void requireTargetAccess(
      AuthenticatedUser actor, EventWriteRequest request, Set<UUID> grantedTags) {
    if (!securityTagAccessService.canAccess(
        actor, actor.id(), request.indexDataSecurityId(), request.privacyInd(), grantedTags)) {
      throw new SecurityException(writeDeniedMessage());
    }
  }

  private UUID resolveEntityId(UUID reference) {
    if (repository.existsCurrentByEntityId(dsl, reference)) {
      return reference;
    }
    return repository
        .findEntityIdByVersionId(dsl, reference)
        .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
  }
}
