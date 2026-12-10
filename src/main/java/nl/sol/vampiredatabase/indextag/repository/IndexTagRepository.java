package nl.sol.vampiredatabase.indextag.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_CATEGORY;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_TAG;
import static nl.sol.vampiredatabase.jooq.Tables.TRANSLATIONS_TAGS;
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
import org.jooq.Record;
import org.jooq.impl.DSL;

@ApplicationScoped
public class IndexTagRepository {

  /** Internal reference keys, independent of translations and installation-specific IDs. */
  public Set<UUID> findInactiveCharacterTagIds(DSLContext dsl) {
    return dsl.select(INDEX_TAG.ID)
        .from(INDEX_TAG)
        .join(INDEX_CATEGORY)
        .on(INDEX_CATEGORY.ID.eq(INDEX_TAG.CATEGORY_ID))
        .where(DSL.lower(INDEX_CATEGORY.NAME).eq("active"))
        .and(DSL.lower(INDEX_TAG.NAME).in("died", "left", "inert"))
        .fetchSet(INDEX_TAG.ID);
  }

  public Optional<IndexTagDefinition> findById(DSLContext dsl, UUID id) {
    return dsl.select(
            INDEX_TAG.ID,
            INDEX_TAG.NAME,
            INDEX_TAG.BADGE_FILENAME,
            INDEX_TAG.PARENT_TAG_ID,
            INDEX_TAG.RELATED_INDEX_TAG_ID,
            INDEX_TAG.RELATED_CATEGORY_ID,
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
            INDEX_TAG.BADGE_FILENAME,
            INDEX_TAG.PARENT_TAG_ID,
            INDEX_TAG.RELATED_INDEX_TAG_ID,
            INDEX_TAG.RELATED_CATEGORY_ID,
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
    org.jooq.Field<String> displayName =
        DSL.coalesce(requestedTranslation.INPUT, englishTranslation.INPUT, INDEX_TAG.NAME);

    Condition visibilityCondition = DSL.trueCondition();
    if (!privileged) {
      visibilityCondition =
          INDEX_TAG
              .INDEX_DATA_SECURITY_ID
              .isNull()
              .or(INDEX_TAG.INDEX_DATA_SECURITY_ID.in(grantedSecurityTags));
    }

    return dsl.select(INDEX_TAG.ID, displayName)
        .from(INDEX_TAG)
        .leftJoin(requestedTranslation)
        .on(
            requestedTranslation
                .INDEX_ID
                .eq(INDEX_TAG.ID)
                .and(requestedTranslation.LANGUAGE_ID.eq(languageId)))
        .leftJoin(englishTranslation)
        .on(
            englishTranslation
                .INDEX_ID
                .eq(INDEX_TAG.ID)
                .and(englishTranslation.LANGUAGE_ID.eq("EN")))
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
    org.jooq.Field<String> displayName =
        DSL.coalesce(requestedTranslation.INPUT, englishTranslation.INPUT, INDEX_TAG.NAME);

    return dsl.select(INDEX_TAG.ID, displayName)
        .from(INDEX_TAG)
        .leftJoin(requestedTranslation)
        .on(
            requestedTranslation
                .INDEX_ID
                .eq(INDEX_TAG.ID)
                .and(requestedTranslation.LANGUAGE_ID.eq(languageId)))
        .leftJoin(englishTranslation)
        .on(
            englishTranslation
                .INDEX_ID
                .eq(INDEX_TAG.ID)
                .and(englishTranslation.LANGUAGE_ID.eq("EN")))
        .where(INDEX_TAG.ID.eq(id))
        .fetchOptional(
            record -> new IndexTagReference(record.get(INDEX_TAG.ID), record.get(displayName)));
  }

  public IndexTagDefinition insert(DSLContext dsl, IndexTagWriteRequest request) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(INDEX_TAG)
        .columns(
            INDEX_TAG.ID,
            INDEX_TAG.NAME,
            INDEX_TAG.BADGE_FILENAME,
            INDEX_TAG.PARENT_TAG_ID,
            INDEX_TAG.RELATED_INDEX_TAG_ID,
            INDEX_TAG.RELATED_CATEGORY_ID,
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
                .set(INDEX_TAG.BADGE_FILENAME, request.badgeFilename())
                .set(INDEX_TAG.PARENT_TAG_ID, request.parentTagId())
                .set(INDEX_TAG.RELATED_INDEX_TAG_ID, request.relatedIndexTagId())
                .set(INDEX_TAG.RELATED_CATEGORY_ID, request.relatedCategoryId())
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
        record.get(INDEX_TAG.BADGE_FILENAME),
        record.get(INDEX_TAG.PARENT_TAG_ID),
        record.get(INDEX_TAG.RELATED_INDEX_TAG_ID),
        record.get(INDEX_TAG.RELATED_CATEGORY_ID),
        record.get(INDEX_TAG.CATEGORY_ID),
        record.get(INDEX_TAG.INDEX_DATA_SECURITY_ID),
        record.get(INDEX_TAG.RANK_POINTS),
        record.get(INDEX_TAG.VIEW_ORDER));
  }

  private void upsertEnglishTranslation(DSLContext dsl, UUID tagId, String input) {
    dsl.insertInto(TRANSLATIONS_TAGS)
        .columns(
            TRANSLATIONS_TAGS.TEXT_ID,
            TRANSLATIONS_TAGS.INDEX_ID,
            TRANSLATIONS_TAGS.LANGUAGE_ID,
            TRANSLATIONS_TAGS.INPUT)
        .values(UUID.randomUUID(), tagId, "EN", input)
        .onConflict(TRANSLATIONS_TAGS.INDEX_ID, TRANSLATIONS_TAGS.LANGUAGE_ID)
        .doUpdate()
        .set(TRANSLATIONS_TAGS.INPUT, input)
        .execute();
  }
}
