package nl.sol.vampiredatabase.info.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.LinkedHashSet;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.metadata.VersioningContext;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.model.InfoWriteRequest;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class InfoService extends AbstractVersionedService<InfoVersion, InfoWriteRequest> {

  private final DSLContext dsl;
  private final InfoRepository infoRepository;
  private final PersonRepository personRepository;

  public InfoService(
      DSLContext dsl,
      InfoRepository infoRepository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService,
      PersonRepository personRepository) {
    super(dsl, infoRepository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.dsl = dsl;
    this.infoRepository = infoRepository;
    this.personRepository = personRepository;
  }

  @Override
  public InfoVersion create(AuthenticatedUser actor, InfoWriteRequest request) {
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = infoRepository.findGrantedSecurityTags(tx, actor.id());
          if (!securityTagAccessService()
              .canAccess(
                  actor,
                  actor.id(),
                  request.indexDataSecurityId(),
                  request.privacyInd(),
                  grantedTags)) {
            throw new SecurityException(writeDeniedMessage());
          }
          InfoWriteRequest normalized = normalizeRequest(tx, request);
          UUID entityId = UUID.randomUUID();
          VersioningContext context =
              createVersioningContext(tx, actor.id(), entityId, null, normalized);
          UUID versionId = infoRepository.insertVersion(tx, entityId, normalized);
          metadataRepository().create(tx, itemType(), versionId, context);
          return infoRepository.findCurrentByEntityId(tx, entityId, actor.id()).orElseThrow();
        });
  }

  @Override
  public InfoVersion update(AuthenticatedUser actor, UUID entityId, InfoWriteRequest request) {
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = infoRepository.findGrantedSecurityTags(tx, actor.id());
          InfoVersion current =
              infoRepository
                  .findCurrentByEntityId(tx, entityId, actor.id())
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          securityTagAccessService()
              .requireAccess(
                  actor,
                  current.lastEdit().userId(),
                  current.indexDataSecurityId(),
                  current.privacyInd(),
                  grantedTags);
          if (!securityTagAccessService()
              .canAccess(
                  actor,
                  actor.id(),
                  request.indexDataSecurityId(),
                  request.privacyInd(),
                  grantedTags)) {
            throw new SecurityException(writeDeniedMessage());
          }

          InfoWriteRequest normalized = normalizeRequest(tx, request);
          if (isUnchanged(current, normalized)) {
            return current;
          }

          VersioningContext context =
              createVersioningContext(tx, actor.id(), entityId, current, normalized);
          infoRepository.markNotCurrent(tx, current.id());
          metadataRepository().closeActive(tx, itemType(), current.id(), context);
          UUID versionId = infoRepository.insertVersion(tx, entityId, normalized);
          metadataRepository().create(tx, itemType(), versionId, context);
          return infoRepository.findCurrentByEntityId(tx, entityId, actor.id()).orElseThrow();
        });
  }

  @Override
  protected String itemType() {
    return "info";
  }

  @Override
  protected String notFoundMessage() {
    return "Info not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write info with requested security";
  }

  @Override
  protected boolean isUnchanged(InfoVersion current, InfoWriteRequest request) {
    return java.util.Objects.equals(current.indexId(), request.indexId())
        && java.util.Objects.equals(current.value(), request.value())
        && java.util.Objects.equals(current.personId(), request.personId())
        && java.util.Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd()
        && current.statusCurrentInd() == request.currentInd();
  }

  @Override
  protected Set<AggregateTarget> rollbackTargets(
      DSLContext dsl, UUID entityId, InfoVersion current, InfoWriteRequest request) {
    Set<AggregateTarget> rollbackTargets = new LinkedHashSet<>();
    if (request != null) {
      resolvePersonEntityId(dsl, request.personId())
          .ifPresent(
              personEntityId -> rollbackTargets.add(new AggregateTarget("person", personEntityId)));
    }
    if (current != null) {
      rollbackTargets.add(new AggregateTarget("person", current.personId()));
    }
    return rollbackTargets;
  }

  @Override
  protected AggregateTarget changeSetOwner(
      DSLContext dsl, UUID entityId, InfoVersion current, InfoWriteRequest request) {
    if (request != null) {
      return resolvePersonEntityId(dsl, request.personId())
          .map(personEntityId -> new AggregateTarget("person", personEntityId))
          .orElse(null);
    }
    if (current != null) {
      return new AggregateTarget("person", current.personId());
    }
    return null;
  }

  private java.util.Optional<UUID> resolvePersonEntityId(DSLContext dsl, UUID personReference) {
    if (personReference == null) {
      return java.util.Optional.empty();
    }
    if (personRepository.existsCurrentByEntityId(dsl, personReference)) {
      return java.util.Optional.of(personReference);
    }
    return personRepository.findEntityIdByVersionId(dsl, personReference);
  }

  private InfoWriteRequest normalizeRequest(DSLContext dsl, InfoWriteRequest request) {
    UUID personEntityId =
        resolvePersonEntityId(dsl, request.personId())
            .orElseThrow(() -> new NoSuchElementException("Person not found"));
    return new InfoWriteRequest(
        request.indexId(),
        request.value(),
        personEntityId,
        request.indexDataSecurityId(),
        request.privacyInd(),
        request.currentInd());
  }
}
