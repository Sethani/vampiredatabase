package nl.sol.vampiredatabase.boon.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.boon.model.Boon;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import nl.sol.vampiredatabase.boon.model.EnrichedBoon;
import nl.sol.vampiredatabase.boon.repository.BoonRepository;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.indexboon.service.IndexBoonService;
import nl.sol.vampiredatabase.person.model.EnrichedPerson;
import nl.sol.vampiredatabase.person.service.EnrichedPersonService;
import nl.sol.vampiredatabase.person.service.PersonService;
import org.jooq.DSLContext;

@ApplicationScoped
public class BoonService {

  private final DSLContext dsl;
  private final BoonRepository repository;
  private final IndexBoonService indexBoonService;
  private final PersonService personService;
  private final EnrichedPersonService enrichedPersonService;
  private final SecurityTagAccessService securityTagAccessService;

  public BoonService(
      DSLContext dsl,
      BoonRepository repository,
      IndexBoonService indexBoonService,
      PersonService personService,
      EnrichedPersonService enrichedPersonService,
      SecurityTagAccessService securityTagAccessService) {
    this.dsl = dsl;
    this.repository = repository;
    this.indexBoonService = indexBoonService;
    this.personService = personService;
    this.enrichedPersonService = enrichedPersonService;
    this.securityTagAccessService = securityTagAccessService;
  }

  public EnrichedBoon getById(AuthenticatedUser actor, UUID id) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    Boon boon = repository.findById(dsl, id).orElseThrow(() -> new NoSuchElementException("Boon not found"));
    requireAccess(actor, boon, grantedTags);
    return enrich(actor, boon);
  }

  public List<EnrichedBoon> listByPerson(AuthenticatedUser actor, UUID personEntityId) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findByPersonEntityId(dsl, personEntityId).stream()
        .filter(boon -> canAccess(actor, boon, grantedTags))
        .map(boon -> enrich(actor, boon))
        .toList();
  }

  @Transactional
  public EnrichedBoon create(AuthenticatedUser actor, BoonWriteRequest request) {
    validateRequest(request);
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    requireTargetAccess(actor, request.indexDataSecurityId(), request.privacyInd(), grantedTags);
    personService.getCurrent(actor, request.debtorId());
    personService.getCurrent(actor, request.creditorId());
    Boon boon = repository.insert(dsl, request.debtorId(), request.creditorId(), actor.id(), request);
    return enrich(actor, boon);
  }

  @Transactional
  public EnrichedBoon update(AuthenticatedUser actor, UUID id, BoonWriteRequest request) {
    validateRequest(request);
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    Boon current = repository.findById(dsl, id).orElseThrow(() -> new NoSuchElementException("Boon not found"));
    requireAccess(actor, current, grantedTags);
    requireTargetAccess(actor, request.indexDataSecurityId(), request.privacyInd(), grantedTags);
    personService.getCurrent(actor, request.debtorId());
    personService.getCurrent(actor, request.creditorId());
    Boon updated = repository.update(dsl, id, request.debtorId(), request.creditorId(), request);
    if (updated == null) {
      throw new NoSuchElementException("Boon not found");
    }
    return enrich(actor, updated);
  }

  @Transactional
  public void delete(AuthenticatedUser actor, UUID id) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    Boon current = repository.findById(dsl, id).orElseThrow(() -> new NoSuchElementException("Boon not found"));
    requireAccess(actor, current, grantedTags);
    if (!repository.delete(dsl, id)) {
      throw new NoSuchElementException("Boon not found");
    }
  }

  private EnrichedBoon enrich(AuthenticatedUser actor, Boon boon) {
    IndexBoon indexBoon = indexBoonService.getById(boon.indexId());
    return new EnrichedBoon(
        boon,
        indexBoon,
        resolvePerson(actor, boon.debtorId()),
        resolvePerson(actor, boon.creditorId()));
  }

  private Optional<EnrichedPerson> resolvePerson(AuthenticatedUser actor, UUID personEntityId) {
    try {
      return Optional.of(enrichedPersonService.getCurrent(actor, personEntityId));
    } catch (NoSuchElementException | SecurityException exception) {
      return Optional.empty();
    }
  }

  private boolean canAccess(AuthenticatedUser actor, Boon boon, Set<UUID> grantedTags) {
    return securityTagAccessService.canAccess(
        actor,
        boon.createdByUserId(),
        boon.indexDataSecurityId(),
        boon.privacyInd(),
        grantedTags);
  }

  private void requireAccess(AuthenticatedUser actor, Boon boon, Set<UUID> grantedTags) {
    securityTagAccessService.requireAccess(
        actor,
        boon.createdByUserId(),
        boon.indexDataSecurityId(),
        boon.privacyInd(),
        grantedTags);
  }

  private void requireTargetAccess(
      AuthenticatedUser actor, UUID indexDataSecurityId, boolean privacyInd, Set<UUID> grantedTags) {
    if (!securityTagAccessService.canAccess(actor, actor.id(), indexDataSecurityId, privacyInd, grantedTags)) {
      throw new SecurityException("User cannot write boon with requested security");
    }
  }

  private void validateRequest(BoonWriteRequest request) {
    if (request.fulfilledAt() != null && request.fulfilledAt().isBefore(request.grantedAt())) {
      throw new IllegalArgumentException("Fulfilled time cannot be before granted time");
    }
  }
}
