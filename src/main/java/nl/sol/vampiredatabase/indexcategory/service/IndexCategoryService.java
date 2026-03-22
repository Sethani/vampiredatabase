package nl.sol.vampiredatabase.indexcategory.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategory;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategoryReference;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategoryWriteRequest;
import nl.sol.vampiredatabase.indexcategory.repository.IndexCategoryRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class IndexCategoryService {

  private final DSLContext dsl;
  private final IndexCategoryRepository repository;
  private final SecurityTagAccessService securityTagAccessService;

  public IndexCategoryService(
      DSLContext dsl,
      IndexCategoryRepository repository,
      SecurityTagAccessService securityTagAccessService) {
    this.dsl = dsl;
    this.repository = repository;
    this.securityTagAccessService = securityTagAccessService;
  }

  public List<IndexCategory> listVisible(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findAll(dsl).stream()
        .filter(
            category ->
                securityTagAccessService.canAccess(
                    actor, category.indexDataSecurityId(), false, grantedTags))
        .toList();
  }

  public List<IndexCategoryReference> listVisibleReferences(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    boolean privileged = securityTagAccessService.hasAnyPermission(actor, "Admin", "Owner");
    String languageId = actor.languageId() == null ? "EN" : actor.languageId();
    return repository.findVisibleReferences(dsl, languageId, grantedTags, privileged);
  }

  public IndexCategory getVisibleById(AuthenticatedUser actor, UUID id) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    IndexCategory category =
        repository
            .findById(dsl, id)
            .orElseThrow(() -> new NoSuchElementException("Index category not found"));
    securityTagAccessService.requireAccess(actor, category.indexDataSecurityId(), false, grantedTags);
    return category;
  }

  public List<IndexCategory> listAll() {
    return repository.findAll(dsl);
  }

  public IndexCategory getById(UUID id) {
    return repository
        .findById(dsl, id)
        .orElseThrow(() -> new NoSuchElementException("Index category not found"));
  }

  @Transactional
  public IndexCategory create(IndexCategoryWriteRequest request) {
    return repository.insert(dsl, request);
  }

  @Transactional
  public IndexCategory update(UUID id, IndexCategoryWriteRequest request) {
    IndexCategory updated = repository.update(dsl, id, request);
    if (updated == null) {
      throw new NoSuchElementException("Index category not found");
    }
    return updated;
  }

  @Transactional
  public void delete(UUID id) {
    repository.deleteTagsByCategoryId(dsl, id);
    if (!repository.deleteCategory(dsl, id)) {
      throw new NoSuchElementException("Index category not found");
    }
  }
}
