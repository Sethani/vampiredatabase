package nl.sol.vampiredatabase.indexinfo.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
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
        .filter(indexInfo -> securityTagAccessService.canAccess(actor, indexInfo.indexDataSecurityId(), false, grantedTags))
        .toList();
  }

  public List<IndexInfoReference> listVisibleReferences(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    boolean privileged = securityTagAccessService.hasAnyPermission(actor, "Admin", "Owner");
    String languageId = actor.languageId() == null ? "EN" : actor.languageId();
    return repository.findVisibleReferences(dsl, languageId, grantedTags, privileged);
  }

  public IndexInfo getVisibleById(AuthenticatedUser actor, UUID id) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    IndexInfo indexInfo =
        repository.findById(dsl, id).orElseThrow(() -> new NoSuchElementException("Index info not found"));
    securityTagAccessService.requireAccess(actor, indexInfo.indexDataSecurityId(), false, grantedTags);
    return indexInfo;
  }

  public List<IndexInfo> listAll() {
    return repository.findAll(dsl);
  }

  public IndexInfo getById(UUID id) {
    return repository.findById(dsl, id).orElseThrow(() -> new NoSuchElementException("Index info not found"));
  }

  @Transactional
  public IndexInfo create(IndexInfoWriteRequest request) {
    return repository.insert(dsl, request);
  }

  @Transactional
  public IndexInfo update(UUID id, IndexInfoWriteRequest request) {
    IndexInfo updated = repository.update(dsl, id, request);
    if (updated == null) {
      throw new NoSuchElementException("Index info not found");
    }
    return updated;
  }

  @Transactional
  public void delete(UUID id) {
    repository.deleteInfoRowsByIndexId(dsl, id);
    if (!repository.deleteIndexInfo(dsl, id)) {
      throw new NoSuchElementException("Index info not found");
    }
  }
}
