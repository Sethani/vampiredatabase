package nl.sol.vampiredatabase.indexlanguage.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_LANGUAGE;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import nl.sol.vampiredatabase.indexlanguage.model.IndexLanguage;
import org.jooq.DSLContext;

@ApplicationScoped
public class IndexLanguageRepository {

  public List<IndexLanguage> findAll(DSLContext dsl) {
    return dsl.select(INDEX_LANGUAGE.ID, INDEX_LANGUAGE.NAME)
        .from(INDEX_LANGUAGE)
        .orderBy(INDEX_LANGUAGE.ID.asc())
        .fetch(
            record ->
                new IndexLanguage(record.get(INDEX_LANGUAGE.ID), record.get(INDEX_LANGUAGE.NAME)));
  }

  public Optional<IndexLanguage> findById(DSLContext dsl, String id) {
    return dsl.select(INDEX_LANGUAGE.ID, INDEX_LANGUAGE.NAME)
        .from(INDEX_LANGUAGE)
        .where(INDEX_LANGUAGE.ID.eq(id))
        .fetchOptional(
            record ->
                new IndexLanguage(record.get(INDEX_LANGUAGE.ID), record.get(INDEX_LANGUAGE.NAME)));
  }

  public IndexLanguage insert(DSLContext dsl, IndexLanguage language) {
    dsl.insertInto(INDEX_LANGUAGE)
        .columns(INDEX_LANGUAGE.ID, INDEX_LANGUAGE.NAME)
        .values(language.id(), language.name())
        .execute();
    return language;
  }

  public boolean update(DSLContext dsl, IndexLanguage language) {
    return dsl.update(INDEX_LANGUAGE)
            .set(INDEX_LANGUAGE.NAME, language.name())
            .where(INDEX_LANGUAGE.ID.eq(language.id()))
            .execute()
        == 1;
  }

  public boolean delete(DSLContext dsl, String id) {
    return dsl.deleteFrom(INDEX_LANGUAGE).where(INDEX_LANGUAGE.ID.eq(id)).execute() == 1;
  }
}
