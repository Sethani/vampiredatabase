package nl.sol.vampiredatabase.person.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class PersonService extends AbstractVersionedService<PersonVersion, PersonWriteRequest> {

  private final DSLContext dsl;
  private final PersonRepository personRepository;

  public PersonService(
      DSLContext dsl,
      PersonRepository personRepository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService) {
    super(dsl, personRepository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.dsl = dsl;
    this.personRepository = personRepository;
  }

  @Override
  public PersonVersion getCurrent(AuthenticatedUser actor, UUID entityId) {
    if (isOwnPerson(actor, entityId)) {
      return personRepository
          .findCurrentByEntityIdAnyAccess(dsl, entityId)
          .orElseThrow(() -> new java.util.NoSuchElementException(notFoundMessage()));
    }
    return super.getCurrent(actor, entityId);
  }

  @Override
  public PersonVersion getVersionAt(
      AuthenticatedUser actor, UUID entityId, java.time.OffsetDateTime timestamp) {
    if (isOwnPerson(actor, entityId)) {
      return personRepository
          .findByEntityIdAtAnyAccess(dsl, entityId, timestamp)
          .orElseThrow(() -> new java.util.NoSuchElementException(notFoundMessage()));
    }
    return super.getVersionAt(actor, entityId, timestamp);
  }

  @Override
  public java.util.List<PersonVersion> listVersionsBetween(
      AuthenticatedUser actor,
      UUID entityId,
      java.time.OffsetDateTime from,
      java.time.OffsetDateTime until) {
    if (isOwnPerson(actor, entityId)) {
      return personRepository.findVersionsBetweenAnyAccess(dsl, entityId, from, until);
    }
    return super.listVersionsBetween(actor, entityId, from, until);
  }

  @Override
  protected String itemType() {
    return "person";
  }

  @Override
  protected String notFoundMessage() {
    return "Person not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write person with requested security";
  }

  @Override
  protected boolean isUnchanged(PersonVersion current, PersonWriteRequest request) {
    return java.util.Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd();
  }

  @Override
  protected Set<AggregateTarget> rollbackTargets(
      org.jooq.DSLContext dsl, UUID entityId, PersonVersion current, PersonWriteRequest request) {
    return Set.of(new AggregateTarget("person", entityId));
  }

  @Override
  protected AggregateTarget changeSetOwner(
      org.jooq.DSLContext dsl, UUID entityId, PersonVersion current, PersonWriteRequest request) {
    return new AggregateTarget("person", entityId);
  }

  private boolean isOwnPerson(AuthenticatedUser actor, UUID entityId) {
    return actor.personEntityId() != null && actor.personEntityId().equals(entityId);
  }
}
