package nl.sol.vampiredatabase.indexboon.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_BOON;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.indexboon.model.IndexBoonReference;
import nl.sol.vampiredatabase.indexboon.model.IndexBoonWriteRequest;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class IndexBoonRepository {
  private static final org.jooq.Table<?> TRANSLATIONS_BOON =
      DSL.table(DSL.name("translations_boon"));
  private static final Field<UUID> TRANSLATION_TEXT_ID =
      DSL.field(DSL.name("text_id"), SQLDataType.UUID);
  private static final Field<UUID> TRANSLATION_INDEX_ID =
      DSL.field(DSL.name("index_id"), SQLDataType.UUID);
  private static final Field<String> TRANSLATION_LANGUAGE_ID =
      DSL.field(DSL.name("language_id"), SQLDataType.CHAR(2));
  private static final Field<String> TRANSLATION_INPUT =
      DSL.field(DSL.name("input"), SQLDataType.VARCHAR);

  public List<IndexBoon> findAll(DSLContext dsl) {
    return dsl.select(INDEX_BOON.ID, INDEX_BOON.NAME, INDEX_BOON.SIZE)
        .from(INDEX_BOON)
        .orderBy(INDEX_BOON.SIZE.asc(), INDEX_BOON.NAME.asc())
        .fetch(this::mapRecord);
  }

  public List<IndexBoonReference> findAllReferences(DSLContext dsl, String languageId) {
    var requestedTranslation = TRANSLATIONS_BOON.as("requested_translation");
    var englishTranslation = TRANSLATIONS_BOON.as("english_translation");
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
    Field<String> displayName = DSL.coalesce(requestedInput, englishInput, INDEX_BOON.NAME);

    return dsl.select(INDEX_BOON.ID, displayName)
        .from(INDEX_BOON)
        .leftJoin(requestedTranslation)
        .on(requestedIndexId.eq(INDEX_BOON.ID).and(requestedLanguageId.eq(languageId)))
        .leftJoin(englishTranslation)
        .on(englishIndexId.eq(INDEX_BOON.ID).and(englishLanguageId.eq("EN")))
        .orderBy(INDEX_BOON.SIZE.asc(), displayName.asc())
        .fetch(record -> new IndexBoonReference(record.get(INDEX_BOON.ID), record.get(displayName)));
  }

  public Optional<IndexBoon> findById(DSLContext dsl, UUID id) {
    return dsl.select(INDEX_BOON.ID, INDEX_BOON.NAME, INDEX_BOON.SIZE)
        .from(INDEX_BOON)
        .where(INDEX_BOON.ID.eq(id))
        .fetchOptional(this::mapRecord);
  }

  public Optional<IndexBoon> findById(DSLContext dsl, UUID id, String languageId) {
    var requestedTranslation = TRANSLATIONS_BOON.as("requested_translation");
    var englishTranslation = TRANSLATIONS_BOON.as("english_translation");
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
    Field<String> displayName = DSL.coalesce(requestedInput, englishInput, INDEX_BOON.NAME);

    return dsl.select(INDEX_BOON.ID, displayName, INDEX_BOON.SIZE)
        .from(INDEX_BOON)
        .leftJoin(requestedTranslation)
        .on(requestedIndexId.eq(INDEX_BOON.ID).and(requestedLanguageId.eq(languageId)))
        .leftJoin(englishTranslation)
        .on(englishIndexId.eq(INDEX_BOON.ID).and(englishLanguageId.eq("EN")))
        .where(INDEX_BOON.ID.eq(id))
        .fetchOptional(
            record ->
                new IndexBoon(record.get(INDEX_BOON.ID), record.get(displayName), record.get(INDEX_BOON.SIZE)));
  }

  public IndexBoon insert(DSLContext dsl, IndexBoonWriteRequest request) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(INDEX_BOON)
        .columns(INDEX_BOON.ID, INDEX_BOON.NAME, INDEX_BOON.SIZE)
        .values(id, request.name(), request.size())
        .execute();
    upsertEnglishTranslation(dsl, id, request.name());
    return findById(dsl, id).orElseThrow();
  }

  public IndexBoon update(DSLContext dsl, UUID id, IndexBoonWriteRequest request) {
    boolean updated =
        dsl.update(INDEX_BOON)
                .set(INDEX_BOON.NAME, request.name())
                .set(INDEX_BOON.SIZE, request.size())
                .where(INDEX_BOON.ID.eq(id))
                .execute()
            == 1;

    if (!updated) {
      return null;
    }

    upsertEnglishTranslation(dsl, id, request.name());
    return findById(dsl, id).orElseThrow();
  }

  public boolean delete(DSLContext dsl, UUID id) {
    return dsl.deleteFrom(INDEX_BOON).where(INDEX_BOON.ID.eq(id)).execute() == 1;
  }

  private IndexBoon mapRecord(Record record) {
    return new IndexBoon(record.get(INDEX_BOON.ID), record.get(INDEX_BOON.NAME), record.get(INDEX_BOON.SIZE));
  }

  private void upsertEnglishTranslation(DSLContext dsl, UUID boonId, String input) {
    dsl.insertInto(TRANSLATIONS_BOON)
        .columns(
            TRANSLATION_TEXT_ID,
            TRANSLATION_INDEX_ID,
            TRANSLATION_LANGUAGE_ID,
            TRANSLATION_INPUT)
        .values(UUID.randomUUID(), boonId, "EN", input)
        .onConflict(TRANSLATION_INDEX_ID, TRANSLATION_LANGUAGE_ID)
        .doUpdate()
        .set(TRANSLATION_INPUT, input)
        .execute();
  }
}
