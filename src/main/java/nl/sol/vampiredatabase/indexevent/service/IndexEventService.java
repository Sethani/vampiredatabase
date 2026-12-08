package nl.sol.vampiredatabase.indexevent.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.indexevent.model.IndexEvent;
import nl.sol.vampiredatabase.indexevent.model.IndexEventReference;
import nl.sol.vampiredatabase.indexevent.model.IndexEventWriteRequest;
import nl.sol.vampiredatabase.indexevent.repository.IndexEventRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class IndexEventService {

  private final DSLContext dsl;
  private final IndexEventRepository repository;

  public IndexEventService(DSLContext dsl, IndexEventRepository repository) {
    this.dsl = dsl;
    this.repository = repository;
  }

  public List<IndexEvent> listAll() {
    return repository.findAll(dsl);
  }

  public List<IndexEventReference> listReferences() {
    return repository.findAllReferences(dsl);
  }

  public IndexEvent getById(UUID id) {
    return repository
        .findById(dsl, id)
        .orElseThrow(() -> new NoSuchElementException("Event template not found"));
  }

  @Transactional
  public IndexEvent create(IndexEventWriteRequest request) {
    return repository.insert(dsl, request);
  }

  @Transactional
  public IndexEvent update(UUID id, IndexEventWriteRequest request) {
    IndexEvent updated = repository.update(dsl, id, request);
    if (updated == null) {
      throw new NoSuchElementException("Event template not found");
    }
    return updated;
  }

  @Transactional
  public void delete(UUID id) {
    if (!repository.delete(dsl, id)) {
      throw new NoSuchElementException("Event template not found");
    }
  }
}
