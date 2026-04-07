package nl.sol.vampiredatabase.eventparticipant.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantWriteRequest;
import nl.sol.vampiredatabase.eventparticipant.repository.EventParticipantRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class EventParticipantService
    extends AbstractVersionedService<EventParticipantVersion, EventParticipantWriteRequest> {

  private final SecurityTagAccessService securityTagAccessService;

  public EventParticipantService(
      DSLContext dsl,
      EventParticipantRepository repository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService) {
    super(dsl, repository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.securityTagAccessService = securityTagAccessService;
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
