package nl.sol.vampiredatabase.indexcategory.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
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
    boolean privileged = securityTagAccessService.hasAnyPermission(actor, "Owner");
    String languageId = actor.languageId() == null ? "EN" : actor.languageId();
    return repository.findVisibleReferences(dsl, languageId, grantedTags, privileged);
  }

  public IndexCategory getVisibleById(AuthenticatedUser actor, UUID id) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    IndexCategory category =
        repository
            .findById(dsl, id)
            .orElseThrow(() -> new NoSuchElementException("Index category not found"));
    securityTagAccessService.requireAccess(
        actor, category.indexDataSecurityId(), false, grantedTags);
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

  public IndexCategory getByName(String name) {
    return repository
        .findByName(dsl, name)
        .orElseThrow(() -> new NoSuchElementException("Index category not found"));
  }

  @Transactional
  public IndexCategory create(IndexCategoryWriteRequest request) {
    Integer requestedViewOrder = request.viewOrder();
    int resolvedViewOrder =
        requestedViewOrder == null ? repository.nextViewOrder(dsl) : requestedViewOrder;
    return repository.insert(
        dsl,
        new IndexCategoryWriteRequest(
            request.name(), request.indexDataSecurityId(), request.menu(), resolvedViewOrder));
  }

  @Transactional
  public IndexCategory update(UUID id, IndexCategoryWriteRequest request) {
    IndexCategory existing = getById(id);
    IndexCategory updated =
        repository.update(
            dsl,
            id,
            new IndexCategoryWriteRequest(
                request.name(),
                request.indexDataSecurityId(),
                request.menu(),
                request.viewOrder() == null ? existing.viewOrder() : request.viewOrder()));
    if (updated == null) {
      throw new NoSuchElementException("Index category not found");
    }
    return updated;
  }

  @Transactional
  public List<IndexCategory> reorder(List<UUID> orderedIds) {
    List<IndexCategory> existing = repository.findAll(dsl);
    validateReorderRequest(
        orderedIds,
        existing.stream().map(IndexCategory::id).toList(),
        "Index category reorder request is incomplete");
    for (int i = 0; i < orderedIds.size(); i++) {
      repository.updateViewOrder(dsl, orderedIds.get(i), i + 1);
    }
    return repository.findAll(dsl);
  }

  @Transactional
  public void delete(UUID id) {
    repository.deleteTagsByCategoryId(dsl, id);
    if (!repository.deleteCategory(dsl, id)) {
      throw new NoSuchElementException("Index category not found");
    }
  }

  private void validateReorderRequest(
      List<UUID> orderedIds, List<UUID> existingIds, String message) {
    if (orderedIds == null
        || orderedIds.size() != existingIds.size()
        || orderedIds.stream().distinct().count() != orderedIds.size()
        || !existingIds.containsAll(orderedIds)
        || !orderedIds.containsAll(existingIds)) {
      throw new BadRequestException(message);
    }
  }
}
