package nl.sol.vampiredatabase.indexboon.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.indexboon.model.IndexBoonReference;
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

  public List<IndexBoonReference> listReferences() {
    return repository.findAllReferences(dsl);
  }

  public IndexBoon getById(UUID id) {
    return repository.findById(dsl, id).orElseThrow(() -> new NoSuchElementException("Boon type not found"));
  }
}
