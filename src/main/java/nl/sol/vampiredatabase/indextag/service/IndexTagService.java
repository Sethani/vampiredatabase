package nl.sol.vampiredatabase.indextag.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.indextag.model.IndexTagDefinition;
import nl.sol.vampiredatabase.indextag.model.IndexTagReference;
import nl.sol.vampiredatabase.indextag.model.IndexTagWriteRequest;
import nl.sol.vampiredatabase.indextag.repository.IndexTagRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class IndexTagService {

  private final DSLContext dsl;
  private final IndexTagRepository repository;
  private final SecurityTagAccessService securityTagAccessService;

  public IndexTagService(
      DSLContext dsl,
      IndexTagRepository repository,
      SecurityTagAccessService securityTagAccessService) {
    this.dsl = dsl;
    this.repository = repository;
    this.securityTagAccessService = securityTagAccessService;
  }

  public List<IndexTagDefinition> listVisible(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findAll(dsl).stream()
        .filter(
            tag ->
                securityTagAccessService.canAccess(
                    actor, tag.indexDataSecurityId(), false, grantedTags))
        .toList();
  }

  public List<IndexTagReference> listVisibleReferences(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    boolean privileged = securityTagAccessService.hasAnyPermission(actor, "Owner");
    String languageId = actor.languageId() == null ? "EN" : actor.languageId();
    return repository.findVisibleReferences(dsl, languageId, grantedTags, privileged);
  }

  public List<IndexTagReference> listVisibleReferencesByCategory(
      AuthenticatedUser actor, UUID categoryId) {
    String languageId = actor.languageId() == null ? "EN" : actor.languageId();
    return listVisible(actor).stream()
        .filter(tag -> categoryId.equals(tag.categoryId()))
        .sorted(
            java.util.Comparator.comparing(IndexTagDefinition::viewOrder)
                .thenComparing(IndexTagDefinition::name))
        .map(
            tag ->
                repository
                    .findReferenceById(dsl, tag.id(), languageId)
                    .orElse(new IndexTagReference(tag.id(), tag.name())))
        .toList();
  }

  public IndexTagDefinition getVisibleById(AuthenticatedUser actor, UUID id) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    IndexTagDefinition tag =
        repository
            .findById(dsl, id)
            .orElseThrow(() -> new NoSuchElementException("Index tag not found"));
    securityTagAccessService.requireAccess(actor, tag.indexDataSecurityId(), false, grantedTags);
    return tag;
  }

  public IndexTagReference getVisibleReferenceById(AuthenticatedUser actor, UUID id) {
    getVisibleById(actor, id);
    String languageId = actor.languageId() == null ? "EN" : actor.languageId();
    return repository
        .findReferenceById(dsl, id, languageId)
        .orElseThrow(() -> new NoSuchElementException("Index tag not found"));
  }

  public List<IndexTagDefinition> listAll() {
    return repository.findAll(dsl);
  }

  public IndexTagDefinition getById(UUID id) {
    return repository
        .findById(dsl, id)
        .orElseThrow(() -> new NoSuchElementException("Index tag not found"));
  }

  @Transactional
  public IndexTagDefinition create(IndexTagWriteRequest request) {
    return repository.insert(dsl, request);
  }

  @Transactional
  public IndexTagDefinition update(UUID id, IndexTagWriteRequest request) {
    IndexTagDefinition updated = repository.update(dsl, id, request);
    if (updated == null) {
      throw new NoSuchElementException("Index tag not found");
    }
    return updated;
  }

  @Transactional
  public void delete(UUID id) {
    if (!repository.delete(dsl, id)) {
      throw new NoSuchElementException("Index tag not found");
    }
  }
}
