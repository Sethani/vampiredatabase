package nl.sol.vampiredatabase.common.versioning;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.HistoryGroupContext;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.metadata.VersioningContext;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import org.jooq.DSLContext;

public abstract class AbstractVersionedService<
    T extends VersionedEntity, W extends VersionedWriteRequest> {

  private DSLContext dsl;
  private VersionedAggregateRepository<T, W> repository;
  private ChangeSetRepository changeSetRepository;
  private MetadataRepository metadataRepository;
  private SecurityTagAccessService securityTagAccessService;

  protected AbstractVersionedService() {}

  protected AbstractVersionedService(
      DSLContext dsl,
      VersionedAggregateRepository<T, W> repository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService) {
    this.dsl = dsl;
    this.repository = repository;
    this.changeSetRepository = changeSetRepository;
    this.metadataRepository = metadataRepository;
    this.securityTagAccessService = securityTagAccessService;
  }

  public T create(AuthenticatedUser actor, W request) {
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          requireTargetAccess(actor, request, grantedTags);

          UUID entityId = UUID.randomUUID();
          VersioningContext context =
              createVersioningContext(tx, actor.id(), entityId, null, request);
          UUID versionId = repository.insertVersion(tx, entityId, request);
          metadataRepository.create(tx, itemType(), versionId, context);

          return repository.findCurrentByEntityId(tx, entityId, actor.id()).orElseThrow();
        });
  }

  public T update(AuthenticatedUser actor, UUID entityId, W request) {
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          T current =
              repository
                  .findCurrentByEntityId(tx, entityId, actor.id())
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          securityTagAccessService.requireAccess(
              actor,
              current.lastEdit().userId(),
              current.indexDataSecurityId(),
              current.privacyInd(),
              grantedTags);
          requireTargetAccess(actor, request, grantedTags);

          if (isUnchanged(current, request)) {
            return current;
          }
          VersioningContext context =
              createVersioningContext(tx, actor.id(), entityId, current, request);

          repository.markNotCurrent(tx, current.id());
          metadataRepository.closeActive(tx, itemType(), current.id(), context);

          UUID versionId = repository.insertVersion(tx, entityId, request);
          metadataRepository.create(tx, itemType(), versionId, context);

          return repository.findCurrentByEntityId(tx, entityId, actor.id()).orElseThrow();
        });
  }

  public void delete(AuthenticatedUser actor, UUID entityId) {
    dsl.transaction(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          T current =
              repository
                  .findCurrentByEntityId(tx, entityId, actor.id())
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          securityTagAccessService.requireAccess(
              actor,
              current.lastEdit().userId(),
              current.indexDataSecurityId(),
              current.privacyInd(),
              grantedTags);
          VersioningContext context =
              createVersioningContext(tx, actor.id(), entityId, current, null);
          repository.markNotCurrent(tx, current.id());
          metadataRepository.closeActive(tx, itemType(), current.id(), context);
        });
  }

  public T getCurrent(AuthenticatedUser actor, UUID entityId) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    T current =
        repository
            .findCurrentByEntityId(dsl, entityId, actor.id())
            .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
    securityTagAccessService.requireAccess(
        actor,
        current.lastEdit().userId(),
        current.indexDataSecurityId(),
        current.privacyInd(),
        grantedTags);
    return current;
  }

  public T getVersionAt(AuthenticatedUser actor, UUID entityId, OffsetDateTime timestamp) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    T version =
        repository
            .findByEntityIdAt(dsl, entityId, timestamp, actor.id())
            .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
    securityTagAccessService.requireAccess(
        actor,
        version.lastEdit().userId(),
        version.indexDataSecurityId(),
        version.privacyInd(),
        grantedTags);
    return version;
  }

  public List<T> listVersionsBetween(
      AuthenticatedUser actor, UUID entityId, OffsetDateTime from, OffsetDateTime until) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findVersionsBetween(dsl, entityId, from, until, actor.id()).stream()
        .filter(
            version ->
                securityTagAccessService.canAccess(
                    actor,
                    version.lastEdit().userId(),
                    version.indexDataSecurityId(),
                    version.privacyInd(),
                    grantedTags))
        .toList();
  }

  private void requireTargetAccess(AuthenticatedUser actor, W request, Set<UUID> grantedTags) {
    if (!securityTagAccessService.canAccess(
        actor, actor.id(), request.indexDataSecurityId(), request.privacyInd(), grantedTags)) {
      throw new SecurityException(writeDeniedMessage());
    }
  }

  protected abstract String itemType();

  protected abstract String notFoundMessage();

  protected abstract String writeDeniedMessage();

  protected abstract boolean isUnchanged(T current, W request);

  protected final DSLContext dsl() {
    return dsl;
  }

  protected final MetadataRepository metadataRepository() {
    return metadataRepository;
  }

  protected final SecurityTagAccessService securityTagAccessService() {
    return securityTagAccessService;
  }

  protected final HistoryGroupContext createHistoryGroupContext(DSLContext dsl, UUID actorUserId) {
    return changeSetRepository.createHistoryGroup(dsl, actorUserId);
  }

  protected final VersioningContext createVersioningContext(
      DSLContext dsl, UUID actorUserId, UUID entityId, T current, W request) {
    return changeSetRepository.create(
        dsl,
        actorUserId,
        rollbackTargets(dsl, entityId, current, request),
        changeSetOwner(dsl, entityId, current, request));
  }

  protected final VersioningContext createVersioningContext(
      DSLContext dsl,
      HistoryGroupContext historyGroup,
      Set<AggregateTarget> rollbackTargets,
      AggregateTarget owner) {
    return changeSetRepository.create(dsl, historyGroup, rollbackTargets, owner);
  }

  protected Set<AggregateTarget> rollbackTargets(
      DSLContext dsl, UUID entityId, T current, W request) {
    return entityId == null ? Set.of() : Set.of(new AggregateTarget(itemType(), entityId));
  }

  protected AggregateTarget changeSetOwner(DSLContext dsl, UUID entityId, T current, W request) {
    return entityId == null ? null : new AggregateTarget(itemType(), entityId);
  }
}
