package nl.sol.vampiredatabase.indexevent.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_EVENT;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.indexevent.model.IndexEvent;
import nl.sol.vampiredatabase.indexevent.model.IndexEventReference;
import nl.sol.vampiredatabase.indexevent.model.IndexEventWriteRequest;
import org.jooq.DSLContext;
import org.jooq.Record;

@ApplicationScoped
public class IndexEventRepository {

  public List<IndexEvent> findAll(DSLContext dsl) {
    return dsl.select(
            INDEX_EVENT.ID,
            INDEX_EVENT.NAME,
            INDEX_EVENT.DEFAULT_ADDRESS,
            INDEX_EVENT.DEFAULT_DOMAIN_ID,
            INDEX_EVENT.DEFAULT_HOST_TITLE_ID,
            INDEX_EVENT.XP)
        .from(INDEX_EVENT)
        .orderBy(INDEX_EVENT.NAME.asc())
        .fetch(this::mapRecord);
  }

  public List<IndexEventReference> findAllReferences(DSLContext dsl) {
    return dsl.select(INDEX_EVENT.ID, INDEX_EVENT.NAME)
        .from(INDEX_EVENT)
        .orderBy(INDEX_EVENT.NAME.asc())
        .fetch(
            record ->
                new IndexEventReference(record.get(INDEX_EVENT.ID), record.get(INDEX_EVENT.NAME)));
  }

  public Optional<IndexEvent> findById(DSLContext dsl, UUID id) {
    return dsl.select(
            INDEX_EVENT.ID,
            INDEX_EVENT.NAME,
            INDEX_EVENT.DEFAULT_ADDRESS,
            INDEX_EVENT.DEFAULT_DOMAIN_ID,
            INDEX_EVENT.DEFAULT_HOST_TITLE_ID,
            INDEX_EVENT.XP)
        .from(INDEX_EVENT)
        .where(INDEX_EVENT.ID.eq(id))
        .fetchOptional(this::mapRecord);
  }

  public IndexEvent insert(DSLContext dsl, IndexEventWriteRequest request) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(INDEX_EVENT)
        .columns(
            INDEX_EVENT.ID,
            INDEX_EVENT.NAME,
            INDEX_EVENT.DEFAULT_ADDRESS,
            INDEX_EVENT.DEFAULT_DOMAIN_ID,
            INDEX_EVENT.DEFAULT_HOST_TITLE_ID,
            INDEX_EVENT.XP)
        .values(
            id,
            request.name(),
            request.defaultAddress(),
            request.defaultDomainId(),
            request.defaultHostTitleId(),
            request.xp())
        .execute();
    return findById(dsl, id).orElseThrow();
  }

  public IndexEvent update(DSLContext dsl, UUID id, IndexEventWriteRequest request) {
    boolean updated =
        dsl.update(INDEX_EVENT)
                .set(INDEX_EVENT.NAME, request.name())
                .set(INDEX_EVENT.DEFAULT_ADDRESS, request.defaultAddress())
                .set(INDEX_EVENT.DEFAULT_DOMAIN_ID, request.defaultDomainId())
                .set(INDEX_EVENT.DEFAULT_HOST_TITLE_ID, request.defaultHostTitleId())
                .set(INDEX_EVENT.XP, request.xp())
                .where(INDEX_EVENT.ID.eq(id))
                .execute()
            == 1;

    if (!updated) {
      return null;
    }

    return findById(dsl, id).orElseThrow();
  }

  public boolean delete(DSLContext dsl, UUID id) {
    return dsl.deleteFrom(INDEX_EVENT).where(INDEX_EVENT.ID.eq(id)).execute() == 1;
  }

  private IndexEvent mapRecord(Record record) {
    return new IndexEvent(
        record.get(INDEX_EVENT.ID),
        record.get(INDEX_EVENT.NAME),
        record.get(INDEX_EVENT.DEFAULT_ADDRESS),
        record.get(INDEX_EVENT.DEFAULT_DOMAIN_ID),
        record.get(INDEX_EVENT.DEFAULT_HOST_TITLE_ID),
        record.get(INDEX_EVENT.XP));
  }
}
