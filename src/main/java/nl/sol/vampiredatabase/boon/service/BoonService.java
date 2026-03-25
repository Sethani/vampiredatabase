package nl.sol.vampiredatabase.boon.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.boon.model.Boon;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import nl.sol.vampiredatabase.boon.model.EnrichedBoon;
import nl.sol.vampiredatabase.boon.repository.BoonRepository;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.metadata.VersioningContext;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.indexboon.service.IndexBoonService;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.person.service.EnrichedPersonService;
import nl.sol.vampiredatabase.person.model.PersonView;
import nl.sol.vampiredatabase.person.model.ReferencedPerson;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import nl.sol.vampiredatabase.person.service.PersonDisplayNameService;
import nl.sol.vampiredatabase.person.service.PersonService;
import org.jooq.DSLContext;

@ApplicationScoped
public class BoonService extends AbstractVersionedService<Boon, BoonWriteRequest> {

  private final DSLContext dsl;
  private final BoonRepository repository;
  private final IndexBoonService indexBoonService;
  private final PersonService personService;
  private final PersonRepository personRepository;
  private final EnrichedPersonService enrichedPersonService;
  private final InfoRepository infoRepository;
  private final IndexInfoRepository indexInfoRepository;
  private final PersonDisplayNameService personDisplayNameService;
  private final SecurityTagAccessService securityTagAccessService;

  public BoonService(
      DSLContext dsl,
      BoonRepository repository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService,
      IndexBoonService indexBoonService,
      PersonService personService,
      PersonRepository personRepository,
      EnrichedPersonService enrichedPersonService,
      InfoRepository infoRepository,
      IndexInfoRepository indexInfoRepository,
      PersonDisplayNameService personDisplayNameService) {
    super(dsl, repository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.dsl = dsl;
    this.repository = repository;
    this.indexBoonService = indexBoonService;
    this.personService = personService;
    this.personRepository = personRepository;
    this.enrichedPersonService = enrichedPersonService;
    this.infoRepository = infoRepository;
    this.indexInfoRepository = indexInfoRepository;
    this.personDisplayNameService = personDisplayNameService;
    this.securityTagAccessService = securityTagAccessService;
  }

  public EnrichedBoon getById(AuthenticatedUser actor, UUID id) {
    UUID entityId = resolveEntityId(id);
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    Boon boon =
        repository.findCurrentByEntityIdAnyAccess(dsl, entityId)
            .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
    if (!canAccess(actor, boon, grantedTags)) {
      throw new SecurityException("User cannot access entity");
    }
    return enrich(actor, boon);
  }

  public EnrichedBoon getByIdAt(AuthenticatedUser actor, UUID id, OffsetDateTime at) {
    UUID entityId = resolveEntityId(id);
    Boon boon = getVersionAt(actor, entityId, at);
    return enrich(actor, boon);
  }

  public List<EnrichedBoon> listByPerson(AuthenticatedUser actor, UUID personEntityId) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findCurrentByPersonEntityId(dsl, personEntityId, actor.id()).stream()
        .filter(boon -> canAccess(actor, boon, grantedTags))
        .map(boon -> enrich(actor, boon))
        .toList();
  }

  public List<EnrichedBoon> listVisible(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findAllCurrentAnyAccess(dsl).stream()
        .filter(boon -> canAccess(actor, boon, grantedTags))
        .map(boon -> enrich(actor, boon))
        .toList();
  }

  public List<EnrichedBoon> listVersionsBetweenEnriched(
      AuthenticatedUser actor, UUID id, OffsetDateTime from, OffsetDateTime until) {
    UUID entityId = resolveEntityId(id);
    return listVersionsBetween(actor, entityId, from, until).stream()
        .map(boon -> enrich(actor, boon))
        .toList();
  }

  @Override
  public Boon create(AuthenticatedUser actor, BoonWriteRequest request) {
    requireEditPermission(actor);
    validateRequest(request);
    personService.getCurrent(actor, request.debtorId());
    personService.getCurrent(actor, request.creditorId());
    return super.create(actor, request);
  }

  public EnrichedBoon createEnriched(AuthenticatedUser actor, BoonWriteRequest request) {
    return enrich(actor, create(actor, request));
  }

  @Override
  public Boon update(AuthenticatedUser actor, UUID id, BoonWriteRequest request) {
    requireEditPermission(actor);
    validateRequest(request);
    personService.getCurrent(actor, request.debtorId());
    personService.getCurrent(actor, request.creditorId());
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          UUID entityId = resolveEntityId(id);
          Boon current =
              repository.findCurrentByEntityIdAnyAccess(tx, entityId)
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

          VersioningContext context = createVersioningContext(tx, actor.id(), current.entityId(), current, request);
          repository.markNotCurrent(tx, current.id());
          metadataRepository().closeActive(tx, itemType(), current.id(), context);

          UUID versionId = repository.insertVersion(tx, current.entityId(), request);
          metadataRepository().create(tx, itemType(), versionId, context);
          return repository.findCurrentByEntityIdAnyAccess(tx, current.entityId()).orElseThrow();
        });
  }

  public EnrichedBoon updateEnriched(AuthenticatedUser actor, UUID id, BoonWriteRequest request) {
    return enrich(actor, update(actor, id, request));
  }

  @Override
  public void delete(AuthenticatedUser actor, UUID entityId) {
    requireEditPermission(actor);
    dsl.transaction(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          UUID resolvedEntityId = resolveEntityId(entityId);
          Boon current =
              repository.findCurrentByEntityIdAnyAccess(tx, resolvedEntityId)
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          securityTagAccessService.requireAccess(
              actor,
              current.lastEdit().userId(),
              current.indexDataSecurityId(),
              current.privacyInd(),
              grantedTags);

          VersioningContext context =
              createVersioningContext(tx, actor.id(), current.entityId(), current, null);
          repository.markNotCurrent(tx, current.id());
          metadataRepository().closeActive(tx, itemType(), current.id(), context);
        });
  }

  @Override
  protected String itemType() {
    return "boon";
  }

  @Override
  protected String notFoundMessage() {
    return "Boon not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write boon with requested security";
  }

  @Override
  protected boolean isUnchanged(Boon current, BoonWriteRequest request) {
    return java.util.Objects.equals(current.debtorId(), request.debtorId())
        && java.util.Objects.equals(current.creditorId(), request.creditorId())
        && java.util.Objects.equals(current.indexId(), request.indexId())
        && java.util.Objects.equals(current.grantedAt(), request.grantedAt())
        && java.util.Objects.equals(current.fulfilledAt(), request.fulfilledAt())
        && java.util.Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd();
  }

  @Override
  protected Set<AggregateTarget> rollbackTargets(
      DSLContext dsl, UUID entityId, Boon current, BoonWriteRequest request) {
    Set<AggregateTarget> rollbackTargets = new LinkedHashSet<>();
    addPersonTarget(rollbackTargets, current == null ? null : current.debtorId());
    addPersonTarget(rollbackTargets, current == null ? null : current.creditorId());
    addPersonTarget(rollbackTargets, request == null ? null : request.debtorId());
    addPersonTarget(rollbackTargets, request == null ? null : request.creditorId());
    return rollbackTargets;
  }

  @Override
  protected AggregateTarget changeSetOwner(
      DSLContext dsl, UUID entityId, Boon current, BoonWriteRequest request) {
    if (entityId != null) {
      return new AggregateTarget("boon", entityId);
    }
    if (current != null) {
      return new AggregateTarget("boon", current.entityId());
    }
    return null;
  }

  private EnrichedBoon enrich(AuthenticatedUser actor, Boon boon) {
    IndexBoon indexBoon = indexBoonService.getById(boon.indexId());
    return new EnrichedBoon(
        boon,
        indexBoon,
        resolvePerson(actor, boon.debtorId()),
        resolvePerson(actor, boon.creditorId()));
  }

  private Optional<PersonView> resolvePerson(AuthenticatedUser actor, UUID personEntityId) {
    try {
      return Optional.of(enrichedPersonService.getCurrent(actor, personEntityId));
    } catch (NoSuchElementException | SecurityException exception) {
      return personRepository
          .findCurrentByEntityIdAnyAccess(dsl, personEntityId)
          .map(
              person ->
                  new ReferencedPerson(
                      person,
                      personDisplayNameService.displayName(
                          infoRepository.findCurrentByPersonIdAnyAccess(dsl, personEntityId),
                          indexInfoRepository.findAll(dsl).stream()
                              .collect(Collectors.toMap(IndexInfo::id, Function.identity())))));
    }
  }

  private boolean canAccess(AuthenticatedUser actor, Boon boon, Set<UUID> grantedTags) {
    return actor.personEntityId() != null
            && (actor.personEntityId().equals(boon.debtorId())
                || actor.personEntityId().equals(boon.creditorId()))
        || securityTagAccessService.canAccess(
            actor,
            boon.lastEdit().userId(),
            boon.indexDataSecurityId(),
            boon.privacyInd(),
            grantedTags);
  }

  private UUID resolveEntityId(UUID reference) {
    if (repository.existsCurrentByEntityId(dsl, reference)) {
      return reference;
    }
    return repository.findEntityIdByVersionId(dsl, reference)
        .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
  }

  private void addPersonTarget(Set<AggregateTarget> rollbackTargets, UUID personEntityId) {
    if (personEntityId != null) {
      rollbackTargets.add(new AggregateTarget("person", personEntityId));
    }
  }

  private void requireTargetAccess(
      AuthenticatedUser actor, BoonWriteRequest request, Set<UUID> grantedTags) {
    if (!securityTagAccessService.canAccess(
        actor, actor.id(), request.indexDataSecurityId(), request.privacyInd(), grantedTags)) {
      throw new SecurityException(writeDeniedMessage());
    }
  }

  private void requireEditPermission(AuthenticatedUser actor) {
    if (!securityTagAccessService.hasAnyPermission(actor, "Keeper", "Admin")) {
      throw new SecurityException("User cannot edit boons");
    }
  }

  private void validateRequest(BoonWriteRequest request) {
    if (request.fulfilledAt() != null && request.fulfilledAt().isBefore(request.grantedAt())) {
      throw new IllegalArgumentException("Fulfilled time cannot be before granted time");
    }
  }
}
