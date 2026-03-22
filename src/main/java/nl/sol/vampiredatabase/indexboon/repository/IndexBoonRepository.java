package nl.sol.vampiredatabase.indexboon.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_BOON;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.indexboon.model.IndexBoonReference;
import org.jooq.DSLContext;
import org.jooq.Record;

@ApplicationScoped
public class IndexBoonRepository {

  public List<IndexBoon> findAll(DSLContext dsl) {
    return dsl.select(INDEX_BOON.ID, INDEX_BOON.NAME, INDEX_BOON.SIZE)
        .from(INDEX_BOON)
        .orderBy(INDEX_BOON.SIZE.asc(), INDEX_BOON.NAME.asc())
        .fetch(this::mapRecord);
  }

  public List<IndexBoonReference> findAllReferences(DSLContext dsl) {
    return dsl.select(INDEX_BOON.ID, INDEX_BOON.NAME)
        .from(INDEX_BOON)
        .orderBy(INDEX_BOON.SIZE.asc(), INDEX_BOON.NAME.asc())
        .fetch(record -> new IndexBoonReference(record.get(INDEX_BOON.ID), record.get(INDEX_BOON.NAME)));
  }

  public Optional<IndexBoon> findById(DSLContext dsl, UUID id) {
    return dsl.select(INDEX_BOON.ID, INDEX_BOON.NAME, INDEX_BOON.SIZE)
        .from(INDEX_BOON)
        .where(INDEX_BOON.ID.eq(id))
        .fetchOptional(this::mapRecord);
  }

  private IndexBoon mapRecord(Record record) {
    return new IndexBoon(record.get(INDEX_BOON.ID), record.get(INDEX_BOON.NAME), record.get(INDEX_BOON.SIZE));
  }
}
