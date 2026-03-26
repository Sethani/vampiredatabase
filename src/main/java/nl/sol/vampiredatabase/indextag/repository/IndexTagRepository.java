package nl.sol.vampiredatabase.indextag.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_TAG;
import static nl.sol.vampiredatabase.jooq.Tables.USER_DATA_SECURITY;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.indextag.model.IndexTagDefinition;
import nl.sol.vampiredatabase.indextag.model.IndexTagReference;
import nl.sol.vampiredatabase.indextag.model.IndexTagWriteRequest;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class IndexTagRepository {

  private static final org.jooq.Table<?> TRANSLATIONS_TAGS =
      DSL.table(DSL.name("translations_tags"));
  private static final org.jooq.Field<UUID> RELATED_INDEX_TAG_ID =
      DSL.field(DSL.name("index_tag", "related_index_tag_id"), SQLDataType.UUID);
  private static final org.jooq.Field<UUID> RELATED_CATEGORY_ID =
      DSL.field(DSL.name("index_tag", "related_category_id"), SQLDataType.UUID);
  private static final Field<String> BADGE_FILENAME =
      DSL.field(DSL.name("index_tag", "badge_filename"), SQLDataType.CLOB);
  private static final Field<UUID> TRANSLATION_TEXT_ID =
      DSL.field(DSL.name("text_id"), SQLDataType.UUID);
  private static final Field<UUID> TRANSLATION_INDEX_ID =
      DSL.field(DSL.name("index_id"), SQLDataType.UUID);
  private static final Field<String> TRANSLATION_LANGUAGE_ID =
      DSL.field(DSL.name("language_id"), SQLDataType.CHAR(2));
  private static final Field<String> TRANSLATION_INPUT =
      DSL.field(DSL.name("input"), SQLDataType.VARCHAR);

  public Optional<IndexTagDefinition> findById(DSLContext dsl, UUID id) {
    return dsl.select(
            INDEX_TAG.ID,
            INDEX_TAG.NAME,
            BADGE_FILENAME,
            INDEX_TAG.PARENT_TAG_ID,
            RELATED_INDEX_TAG_ID,
            RELATED_CATEGORY_ID,
            INDEX_TAG.CATEGORY_ID,
            INDEX_TAG.INDEX_DATA_SECURITY_ID,
            INDEX_TAG.RANK_POINTS,
            INDEX_TAG.VIEW_ORDER)
        .from(INDEX_TAG)
        .where(INDEX_TAG.ID.eq(id))
        .fetchOptional(this::mapRecord);
  }

  public List<IndexTagDefinition> findAll(DSLContext dsl) {
    return dsl.select(
            INDEX_TAG.ID,
            INDEX_TAG.NAME,
            BADGE_FILENAME,
            INDEX_TAG.PARENT_TAG_ID,
            RELATED_INDEX_TAG_ID,
            RELATED_CATEGORY_ID,
            INDEX_TAG.CATEGORY_ID,
            INDEX_TAG.INDEX_DATA_SECURITY_ID,
            INDEX_TAG.RANK_POINTS,
            INDEX_TAG.VIEW_ORDER)
        .from(INDEX_TAG)
        .orderBy(INDEX_TAG.VIEW_ORDER.asc(), INDEX_TAG.NAME.asc())
        .fetch(this::mapRecord);
  }

  public List<IndexTagReference> findVisibleReferences(
      DSLContext dsl, String languageId, Set<UUID> grantedSecurityTags, boolean privileged) {
    var requestedTranslation = TRANSLATIONS_TAGS.as("requested_translation");
    var englishTranslation = TRANSLATIONS_TAGS.as("english_translation");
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
    Field<String> displayName = DSL.coalesce(requestedInput, englishInput, INDEX_TAG.NAME);

    Condition visibilityCondition = DSL.trueCondition();
    if (!privileged) {
      visibilityCondition =
          INDEX_TAG.INDEX_DATA_SECURITY_ID.isNull()
              .or(INDEX_TAG.INDEX_DATA_SECURITY_ID.in(grantedSecurityTags));
    }

    return dsl.select(INDEX_TAG.ID, displayName)
        .from(INDEX_TAG)
        .leftJoin(requestedTranslation)
        .on(requestedIndexId.eq(INDEX_TAG.ID).and(requestedLanguageId.eq(languageId)))
        .leftJoin(englishTranslation)
        .on(englishIndexId.eq(INDEX_TAG.ID).and(englishLanguageId.eq("EN")))
        .where(visibilityCondition)
        .orderBy(INDEX_TAG.VIEW_ORDER.asc(), displayName.asc())
        .fetch(record -> new IndexTagReference(record.get(INDEX_TAG.ID), record.get(displayName)));
  }

  public Optional<IndexTagReference> findReferenceById(DSLContext dsl, UUID id) {
    return findReferenceById(dsl, id, "EN");
  }

  public Optional<IndexTagReference> findReferenceById(DSLContext dsl, UUID id, String languageId) {
    var requestedTranslation = TRANSLATIONS_TAGS.as("requested_translation");
    var englishTranslation = TRANSLATIONS_TAGS.as("english_translation");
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
    Field<String> displayName = DSL.coalesce(requestedInput, englishInput, INDEX_TAG.NAME);

    return dsl.select(INDEX_TAG.ID, displayName)
        .from(INDEX_TAG)
        .leftJoin(requestedTranslation)
        .on(requestedIndexId.eq(INDEX_TAG.ID).and(requestedLanguageId.eq(languageId)))
        .leftJoin(englishTranslation)
        .on(englishIndexId.eq(INDEX_TAG.ID).and(englishLanguageId.eq("EN")))
        .where(INDEX_TAG.ID.eq(id))
        .fetchOptional(record -> new IndexTagReference(record.get(INDEX_TAG.ID), record.get(displayName)));
  }

  public IndexTagDefinition insert(DSLContext dsl, IndexTagWriteRequest request) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(INDEX_TAG)
        .columns(
            INDEX_TAG.ID,
            INDEX_TAG.NAME,
            BADGE_FILENAME,
            INDEX_TAG.PARENT_TAG_ID,
            RELATED_INDEX_TAG_ID,
            RELATED_CATEGORY_ID,
            INDEX_TAG.CATEGORY_ID,
            INDEX_TAG.INDEX_DATA_SECURITY_ID,
            INDEX_TAG.RANK_POINTS)
        .values(
            id,
            request.name(),
            request.badgeFilename(),
            request.parentTagId(),
            request.relatedIndexTagId(),
            request.relatedCategoryId(),
            request.categoryId(),
            request.indexDataSecurityId(),
            request.rankPoints())
        .execute();
    upsertEnglishTranslation(dsl, id, request.name());
    return findById(dsl, id).orElseThrow();
  }

  public IndexTagDefinition update(DSLContext dsl, UUID id, IndexTagWriteRequest request) {
    boolean updated =
        dsl.update(INDEX_TAG)
                .set(INDEX_TAG.NAME, request.name())
                .set(BADGE_FILENAME, request.badgeFilename())
                .set(INDEX_TAG.PARENT_TAG_ID, request.parentTagId())
                .set(RELATED_INDEX_TAG_ID, request.relatedIndexTagId())
                .set(RELATED_CATEGORY_ID, request.relatedCategoryId())
                .set(INDEX_TAG.CATEGORY_ID, request.categoryId())
                .set(INDEX_TAG.INDEX_DATA_SECURITY_ID, request.indexDataSecurityId())
                .set(INDEX_TAG.RANK_POINTS, request.rankPoints())
                .where(INDEX_TAG.ID.eq(id))
                .execute()
            == 1;

    if (!updated) {
      return null;
    }

    upsertEnglishTranslation(dsl, id, request.name());
    return findById(dsl, id).orElseThrow();
  }

  public boolean delete(DSLContext dsl, UUID id) {
    return dsl.deleteFrom(INDEX_TAG).where(INDEX_TAG.ID.eq(id)).execute() == 1;
  }

  public Set<UUID> findGrantedSecurityTags(DSLContext dsl, UUID userId) {
    return Set.copyOf(
        dsl.select(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID)
            .from(USER_DATA_SECURITY)
            .where(USER_DATA_SECURITY.USER_ID.eq(userId))
            .fetch(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID));
  }

  private IndexTagDefinition mapRecord(Record record) {
    return new IndexTagDefinition(
        record.get(INDEX_TAG.ID),
        record.get(INDEX_TAG.NAME),
        record.get(BADGE_FILENAME),
        record.get(INDEX_TAG.PARENT_TAG_ID),
        record.get(RELATED_INDEX_TAG_ID),
        record.get(RELATED_CATEGORY_ID),
        record.get(INDEX_TAG.CATEGORY_ID),
        record.get(INDEX_TAG.INDEX_DATA_SECURITY_ID),
        record.get(INDEX_TAG.RANK_POINTS),
        record.get(INDEX_TAG.VIEW_ORDER));
  }

  private void upsertEnglishTranslation(DSLContext dsl, UUID tagId, String input) {
    dsl.insertInto(TRANSLATIONS_TAGS)
        .columns(
            TRANSLATION_TEXT_ID,
            TRANSLATION_INDEX_ID,
            TRANSLATION_LANGUAGE_ID,
            TRANSLATION_INPUT)
        .values(UUID.randomUUID(), tagId, "EN", input)
        .onConflict(TRANSLATION_INDEX_ID, TRANSLATION_LANGUAGE_ID)
        .doUpdate()
        .set(TRANSLATION_INPUT, input)
        .execute();
  }
}
