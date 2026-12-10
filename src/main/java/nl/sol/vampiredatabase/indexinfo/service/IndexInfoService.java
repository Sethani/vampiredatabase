package nl.sol.vampiredatabase.indexinfo.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfoReference;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfoWriteRequest;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class IndexInfoService {

  private final DSLContext dsl;
  private final IndexInfoRepository repository;
  private final SecurityTagAccessService securityTagAccessService;

  public IndexInfoService(
      DSLContext dsl,
      IndexInfoRepository repository,
      SecurityTagAccessService securityTagAccessService) {
    this.dsl = dsl;
    this.repository = repository;
    this.securityTagAccessService = securityTagAccessService;
  }

  public List<IndexInfo> listVisible(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findAll(dsl).stream()
        .filter(
            indexInfo ->
                securityTagAccessService.canAccess(
                    actor, indexInfo.indexDataSecurityId(), false, grantedTags))
        .toList();
  }

  public List<IndexInfoReference> listVisibleReferences(AuthenticatedUser actor) {
    return listVisibleReferences(actor, true);
  }

  public List<IndexInfoReference> listVisibleEditableReferences(AuthenticatedUser actor) {
    return listVisibleReferences(actor, false);
  }

  private List<IndexInfoReference> listVisibleReferences(
      AuthenticatedUser actor, boolean includeComputed) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    boolean privileged = securityTagAccessService.hasAnyPermission(actor, "Owner");
    String languageId = actor.languageId() == null ? "EN" : actor.languageId();
    return repository.findVisibleReferences(
        dsl, languageId, grantedTags, privileged, includeComputed);
  }

  public IndexInfo getVisibleById(AuthenticatedUser actor, UUID id) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    IndexInfo indexInfo =
        repository
            .findById(dsl, id)
            .orElseThrow(() -> new NoSuchElementException("Index info not found"));
    securityTagAccessService.requireAccess(
        actor, indexInfo.indexDataSecurityId(), false, grantedTags);
    return indexInfo;
  }

  public List<IndexInfo> listAll() {
    return repository.findAll(dsl);
  }

  public IndexInfo getById(UUID id) {
    return repository
        .findById(dsl, id)
        .orElseThrow(() -> new NoSuchElementException("Index info not found"));
  }

  @Transactional
  public IndexInfo create(IndexInfoWriteRequest request) {
    Integer requestedViewOrder = request.viewOrder();
    int resolvedViewOrder =
        requestedViewOrder == null ? repository.nextViewOrder(dsl) : requestedViewOrder;
    return repository.insert(
        dsl,
        new IndexInfoWriteRequest(
            request.name(), request.indexDataSecurityId(), request.baseInfo(), resolvedViewOrder));
  }

  @Transactional
  public IndexInfo update(UUID id, IndexInfoWriteRequest request) {
    IndexInfo existing = getById(id);
    IndexInfo updated =
        repository.update(
            dsl,
            id,
            new IndexInfoWriteRequest(
                request.name(),
                request.indexDataSecurityId(),
                request.baseInfo(),
                request.viewOrder() == null ? existing.viewOrder() : request.viewOrder()));
    if (updated == null) {
      throw new NoSuchElementException("Index info not found");
    }
    return updated;
  }

  @Transactional
  public List<IndexInfo> reorder(List<UUID> orderedIds) {
    List<IndexInfo> existing = repository.findAll(dsl);
    validateReorderRequest(
        orderedIds,
        existing.stream().map(IndexInfo::id).toList(),
        "Index info reorder request is incomplete");
    if (existing.stream()
        .anyMatch(indexInfo -> indexInfo.computed() && !orderedIds.contains(indexInfo.id()))) {
      throw new BadRequestException("Computed index info cannot be removed from reorder requests");
    }
    for (int i = 0; i < orderedIds.size(); i++) {
      repository.updateViewOrder(dsl, orderedIds.get(i), i + 1);
    }
    return repository.findAll(dsl);
  }

  @Transactional
  public void delete(UUID id) {
    requireEditable(getById(id));
    repository.deleteInfoRowsByIndexId(dsl, id);
    if (!repository.deleteIndexInfo(dsl, id)) {
      throw new NoSuchElementException("Index info not found");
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

  private void requireEditable(IndexInfo indexInfo) {
    if (indexInfo.computed()) {
      throw new BadRequestException("Computed index info cannot be modified");
    }
  }
}
