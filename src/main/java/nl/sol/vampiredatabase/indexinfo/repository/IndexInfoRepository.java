package nl.sol.vampiredatabase.indexinfo.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INFO;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_INFO;
import static nl.sol.vampiredatabase.jooq.Tables.METADATA;
import static nl.sol.vampiredatabase.jooq.Tables.USER_DATA_SECURITY;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfoReference;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfoWriteRequest;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class IndexInfoRepository {

  private static final org.jooq.Table<?> TRANSLATIONS_INFO = DSL.table(DSL.name("translations_info"));
  private static final Field<Boolean> INDEX_INFO_BASE_INFO =
      DSL.field(DSL.name("base_info"), SQLDataType.BOOLEAN.nullable(false));
  private static final Field<String> INDEX_INFO_COMPUTED_KIND =
      DSL.field(DSL.name("computed_kind"), SQLDataType.VARCHAR);

  public List<IndexInfo> findAll(DSLContext dsl) {
    return dsl.select(
            INDEX_INFO.ID,
            INDEX_INFO.NAME,
            INDEX_INFO.INDEX_DATA_SECURITY_ID,
            INDEX_INFO.VIEW_ORDER,
            INDEX_INFO_BASE_INFO,
            INDEX_INFO_COMPUTED_KIND)
        .from(INDEX_INFO)
        .orderBy(INDEX_INFO.VIEW_ORDER.asc(), INDEX_INFO.NAME.asc())
        .fetch(this::mapRecord);
  }

  public List<IndexInfoReference> findVisibleReferences(
      DSLContext dsl,
      String languageId,
      Set<UUID> grantedSecurityTags,
      boolean privileged,
      boolean includeComputed) {
    var requestedTranslation = TRANSLATIONS_INFO.as("requested_translation");
    var englishTranslation = TRANSLATIONS_INFO.as("english_translation");
    Field<UUID> requestedIndexId =
        DSL.field(DSL.name("requested_translation", "index_id"), SQLDataType.UUID);
    Field<String> requestedLanguageId =
        DSL.field(DSL.name("requested_translation", "language_id"), SQLDataType.CHAR(2));
    Field<String> requestedInput =
        DSL.field(DSL.name("requested_translation", "input"), SQLDataType.VARCHAR);
    Field<UUID> englishIndexId =
        DSL.field(DSL.name("english_translation", "index_id"), SQLDataType.UUID);
    Field<String> englishLanguageId =
        DSL.field(DSL.name("english_translation", "language_id"), SQLDataType.CHAR(2));
    Field<String> englishInput =
        DSL.field(DSL.name("english_translation", "input"), SQLDataType.VARCHAR);
    Field<String> displayName = DSL.coalesce(requestedInput, englishInput, INDEX_INFO.NAME);

    Condition visibilityCondition = DSL.trueCondition();
    if (!privileged) {
      visibilityCondition =
          INDEX_INFO.INDEX_DATA_SECURITY_ID.isNull()
              .or(INDEX_INFO.INDEX_DATA_SECURITY_ID.in(grantedSecurityTags));
    }

    return dsl
        .select(INDEX_INFO.ID, displayName)
        .from(INDEX_INFO)
        .leftJoin(requestedTranslation)
        .on(requestedIndexId.eq(INDEX_INFO.ID).and(requestedLanguageId.eq(languageId)))
        .leftJoin(englishTranslation)
        .on(englishIndexId.eq(INDEX_INFO.ID).and(englishLanguageId.eq("EN")))
        .where(visibilityCondition)
        .and(includeComputed ? DSL.trueCondition() : INDEX_INFO_COMPUTED_KIND.isNull())
        .orderBy(INDEX_INFO.VIEW_ORDER.asc(), displayName.asc())
        .fetch(record -> new IndexInfoReference(record.get(INDEX_INFO.ID), record.get(displayName)));
  }

  public Optional<IndexInfo> findById(DSLContext dsl, UUID id) {
    return dsl.select(
            INDEX_INFO.ID,
            INDEX_INFO.NAME,
            INDEX_INFO.INDEX_DATA_SECURITY_ID,
            INDEX_INFO.VIEW_ORDER,
            INDEX_INFO_BASE_INFO,
            INDEX_INFO_COMPUTED_KIND)
        .from(INDEX_INFO)
        .where(INDEX_INFO.ID.eq(id))
        .fetchOptional(this::mapRecord);
  }

  public IndexInfo insert(DSLContext dsl, IndexInfoWriteRequest request) {
    UUID id = UUID.randomUUID();
    var insert =
        dsl.insertInto(INDEX_INFO)
            .set(INDEX_INFO.ID, id)
            .set(INDEX_INFO.NAME, request.name())
            .set(INDEX_INFO.INDEX_DATA_SECURITY_ID, request.indexDataSecurityId())
            .set(INDEX_INFO_BASE_INFO, request.baseInfo());
    if (request.viewOrder() != null) {
      insert.set(INDEX_INFO.VIEW_ORDER, request.viewOrder());
    }
    insert.execute();
    return findById(dsl, id).orElseThrow();
  }

  public IndexInfo update(DSLContext dsl, UUID id, IndexInfoWriteRequest request) {
    var update =
        dsl.update(INDEX_INFO)
            .set(INDEX_INFO.NAME, request.name())
            .set(INDEX_INFO.INDEX_DATA_SECURITY_ID, request.indexDataSecurityId())
            .set(INDEX_INFO_BASE_INFO, request.baseInfo());
    if (request.viewOrder() != null) {
      update.set(INDEX_INFO.VIEW_ORDER, request.viewOrder());
    }
    boolean updated = update.where(INDEX_INFO.ID.eq(id)).execute() == 1;

    if (!updated) {
      return null;
    }

    return findById(dsl, id).orElseThrow();
  }

  public boolean deleteIndexInfo(DSLContext dsl, UUID id) {
    return dsl.deleteFrom(INDEX_INFO).where(INDEX_INFO.ID.eq(id)).execute() == 1;
  }

  public void deleteInfoRowsByIndexId(DSLContext dsl, UUID indexId) {
    List<UUID> infoVersionIds =
        dsl.select(INFO.ID).from(INFO).where(INFO.INDEX_ID.eq(indexId)).fetch(INFO.ID);

    if (!infoVersionIds.isEmpty()) {
      dsl.deleteFrom(METADATA)
          .where(METADATA.ITEM_TYPE.eq("info"))
          .and(METADATA.ITEM_ID.in(infoVersionIds))
          .execute();
    }

    dsl.deleteFrom(INFO).where(INFO.INDEX_ID.eq(indexId)).execute();
  }

  public Set<UUID> findGrantedSecurityTags(DSLContext dsl, UUID userId) {
    return Set.copyOf(
        dsl.select(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID)
            .from(USER_DATA_SECURITY)
            .where(USER_DATA_SECURITY.USER_ID.eq(userId))
            .fetch(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID));
  }

  public int nextViewOrder(DSLContext dsl) {
    Integer maxViewOrder = dsl.select(DSL.max(INDEX_INFO.VIEW_ORDER)).from(INDEX_INFO).fetchOne(0, Integer.class);
    return maxViewOrder == null ? 1 : maxViewOrder + 1;
  }

  public boolean updateViewOrder(DSLContext dsl, UUID id, int viewOrder) {
    return dsl.update(INDEX_INFO).set(INDEX_INFO.VIEW_ORDER, viewOrder).where(INDEX_INFO.ID.eq(id)).execute() == 1;
  }

  private IndexInfo mapRecord(org.jooq.Record record) {
    return new IndexInfo(
        record.get(INDEX_INFO.ID),
        record.get(INDEX_INFO.NAME),
        record.get(INDEX_INFO.INDEX_DATA_SECURITY_ID),
        record.get(INDEX_INFO.VIEW_ORDER),
        Boolean.TRUE.equals(record.get(INDEX_INFO_BASE_INFO)),
        record.get(INDEX_INFO_COMPUTED_KIND));
  }
}
