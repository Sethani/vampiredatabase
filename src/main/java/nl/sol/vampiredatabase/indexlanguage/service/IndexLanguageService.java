package nl.sol.vampiredatabase.indexlanguage.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.NoSuchElementException;
import nl.sol.vampiredatabase.indexlanguage.model.IndexLanguage;
import nl.sol.vampiredatabase.indexlanguage.repository.IndexLanguageRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class IndexLanguageService {

  private final DSLContext dsl;
  private final IndexLanguageRepository repository;

  public IndexLanguageService(DSLContext dsl, IndexLanguageRepository repository) {
    this.dsl = dsl;
    this.repository = repository;
  }

  public List<IndexLanguage> listAll() {
    return repository.findAll(dsl);
  }

  public IndexLanguage getById(String id) {
    return repository
        .findById(dsl, id)
        .orElseThrow(() -> new NoSuchElementException("Language not found"));
  }

  @Transactional
  public IndexLanguage create(String id, String name) {
    return repository.insert(dsl, new IndexLanguage(normalizeId(id), name));
  }

  @Transactional
  public IndexLanguage update(String id, String name) {
    IndexLanguage language = new IndexLanguage(normalizeId(id), name);
    if (!repository.update(dsl, language)) {
      throw new NoSuchElementException("Language not found");
    }
    return language;
  }

  @Transactional
  public void delete(String id) {
    if (!repository.delete(dsl, normalizeId(id))) {
      throw new NoSuchElementException("Language not found");
    }
  }

  private String normalizeId(String id) {
    if (id == null) {
      throw new IllegalArgumentException("Language id is required");
    }
    String normalized = id.trim().toUpperCase();
    if (normalized.length() != 2) {
      throw new IllegalArgumentException("Language id must be exactly 2 characters");
    }
    return normalized;
  }
}
