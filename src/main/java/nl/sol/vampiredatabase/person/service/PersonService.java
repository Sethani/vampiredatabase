package nl.sol.vampiredatabase.person.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;
import java.util.UUID;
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
public class PersonService
    extends AbstractVersionedService<PersonVersion, PersonWriteRequest> {

  public PersonService(
      DSLContext dsl,
      PersonRepository personRepository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService) {
    super(dsl, personRepository, changeSetRepository, metadataRepository, securityTagAccessService);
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
}
