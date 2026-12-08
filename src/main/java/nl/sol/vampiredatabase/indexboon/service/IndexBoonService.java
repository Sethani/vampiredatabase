package nl.sol.vampiredatabase.indexboon.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.indexboon.model.IndexBoonReference;
import nl.sol.vampiredatabase.indexboon.model.IndexBoonWriteRequest;
import nl.sol.vampiredatabase.indexboon.repository.IndexBoonRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class IndexBoonService {

  private final DSLContext dsl;
  private final IndexBoonRepository repository;

  public IndexBoonService(DSLContext dsl, IndexBoonRepository repository) {
    this.dsl = dsl;
    this.repository = repository;
  }

  public List<IndexBoon> listAll() {
    return repository.findAll(dsl);
  }

  public List<IndexBoonReference> listReferences(String languageId) {
    return repository.findAllReferences(dsl, languageId);
  }

  public IndexBoon getById(UUID id) {
    return repository
        .findById(dsl, id)
        .orElseThrow(() -> new NoSuchElementException("Boon type not found"));
  }

  public IndexBoon getById(UUID id, String languageId) {
    return repository
        .findById(dsl, id, languageId)
        .orElseThrow(() -> new NoSuchElementException("Boon type not found"));
  }

  @Transactional
  public IndexBoon create(IndexBoonWriteRequest request) {
    return repository.insert(dsl, request);
  }

  @Transactional
  public IndexBoon update(UUID id, IndexBoonWriteRequest request) {
    IndexBoon updated = repository.update(dsl, id, request);
    if (updated == null) {
      throw new NoSuchElementException("Boon type not found");
    }
    return updated;
  }

  @Transactional
  public void delete(UUID id) {
    if (!repository.delete(dsl, id)) {
      throw new NoSuchElementException("Boon type not found");
    }
  }
}
