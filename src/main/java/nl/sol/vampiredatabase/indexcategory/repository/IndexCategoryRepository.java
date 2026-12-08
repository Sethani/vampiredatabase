package nl.sol.vampiredatabase.indexcategory.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_CATEGORY;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_TAG;
import static nl.sol.vampiredatabase.jooq.Tables.TRANSLATIONS_CATEGORY;
import static nl.sol.vampiredatabase.jooq.Tables.USER_DATA_SECURITY;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategory;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategoryReference;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategoryWriteRequest;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;

@ApplicationScoped
public class IndexCategoryRepository {

  private static final Field<Boolean> INDEX_CATEGORY_MENU = INDEX_CATEGORY.MENU;

  public List<IndexCategory> findAll(DSLContext dsl) {
    return dsl.select(
            INDEX_CATEGORY.ID,
            INDEX_CATEGORY.NAME,
            INDEX_CATEGORY.INDEX_DATA_SECURITY_ID,
            INDEX_CATEGORY_MENU,
            INDEX_CATEGORY.VIEW_ORDER)
        .from(INDEX_CATEGORY)
        .orderBy(INDEX_CATEGORY.VIEW_ORDER.asc(), INDEX_CATEGORY.NAME.asc())
        .fetch(this::mapRecord);
  }

  public List<IndexCategoryReference> findVisibleReferences(
      DSLContext dsl, String languageId, Set<UUID> grantedSecurityTags, boolean privileged) {
    var requestedTranslation = TRANSLATIONS_CATEGORY.as("requested_translation");
    var englishTranslation = TRANSLATIONS_CATEGORY.as("english_translation");
    Field<String> displayName =
        DSL.coalesce(requestedTranslation.INPUT, englishTranslation.INPUT, INDEX_CATEGORY.NAME);

    Condition visibilityCondition = DSL.trueCondition();
    if (!privileged) {
      visibilityCondition =
          INDEX_CATEGORY
              .INDEX_DATA_SECURITY_ID
              .isNull()
              .or(INDEX_CATEGORY.INDEX_DATA_SECURITY_ID.in(grantedSecurityTags));
    }

    return dsl.select(INDEX_CATEGORY.ID, displayName, INDEX_CATEGORY_MENU)
        .from(INDEX_CATEGORY)
        .leftJoin(requestedTranslation)
        .on(
            requestedTranslation
                .INDEX_ID
                .eq(INDEX_CATEGORY.ID)
                .and(requestedTranslation.LANGUAGE_ID.eq(languageId)))
        .leftJoin(englishTranslation)
        .on(
            englishTranslation
                .INDEX_ID
                .eq(INDEX_CATEGORY.ID)
                .and(englishTranslation.LANGUAGE_ID.eq("EN")))
        .where(visibilityCondition)
        .orderBy(INDEX_CATEGORY.VIEW_ORDER.asc(), displayName.asc())
        .fetch(
            record ->
                new IndexCategoryReference(
                    record.get(INDEX_CATEGORY.ID),
                    record.get(displayName),
                    Boolean.TRUE.equals(record.get(INDEX_CATEGORY_MENU))));
  }

  public Optional<IndexCategory> findById(DSLContext dsl, UUID id) {
    return dsl.select(
            INDEX_CATEGORY.ID,
            INDEX_CATEGORY.NAME,
            INDEX_CATEGORY.INDEX_DATA_SECURITY_ID,
            INDEX_CATEGORY_MENU,
            INDEX_CATEGORY.VIEW_ORDER)
        .from(INDEX_CATEGORY)
        .where(INDEX_CATEGORY.ID.eq(id))
        .fetchOptional(this::mapRecord);
  }

  public Optional<IndexCategory> findByName(DSLContext dsl, String name) {
    return dsl.select(
            INDEX_CATEGORY.ID,
            INDEX_CATEGORY.NAME,
            INDEX_CATEGORY.INDEX_DATA_SECURITY_ID,
            INDEX_CATEGORY_MENU,
            INDEX_CATEGORY.VIEW_ORDER)
        .from(INDEX_CATEGORY)
        .where(INDEX_CATEGORY.NAME.eq(name))
        .fetchOptional(this::mapRecord);
  }

  public IndexCategory insert(DSLContext dsl, IndexCategoryWriteRequest request) {
    UUID id = UUID.randomUUID();
    var insert =
        dsl.insertInto(INDEX_CATEGORY)
            .set(INDEX_CATEGORY.ID, id)
            .set(INDEX_CATEGORY.NAME, request.name())
            .set(INDEX_CATEGORY.INDEX_DATA_SECURITY_ID, request.indexDataSecurityId())
            .set(INDEX_CATEGORY_MENU, request.menu());
    if (request.viewOrder() != null) {
      insert.set(INDEX_CATEGORY.VIEW_ORDER, request.viewOrder());
    }
    insert.execute();
    upsertEnglishTranslation(dsl, id, request.name());
    return findById(dsl, id).orElseThrow();
  }

  public IndexCategory update(DSLContext dsl, UUID id, IndexCategoryWriteRequest request) {
    var update =
        dsl.update(INDEX_CATEGORY)
            .set(INDEX_CATEGORY.NAME, request.name())
            .set(INDEX_CATEGORY.INDEX_DATA_SECURITY_ID, request.indexDataSecurityId())
            .set(INDEX_CATEGORY_MENU, request.menu());
    if (request.viewOrder() != null) {
      update.set(INDEX_CATEGORY.VIEW_ORDER, request.viewOrder());
    }
    boolean updated = update.where(INDEX_CATEGORY.ID.eq(id)).execute() == 1;

    if (!updated) {
      return null;
    }

    upsertEnglishTranslation(dsl, id, request.name());
    return findById(dsl, id).orElseThrow();
  }

  public boolean deleteCategory(DSLContext dsl, UUID id) {
    return dsl.deleteFrom(INDEX_CATEGORY).where(INDEX_CATEGORY.ID.eq(id)).execute() == 1;
  }

  public void deleteTagsByCategoryId(DSLContext dsl, UUID categoryId) {
    dsl.deleteFrom(INDEX_TAG).where(INDEX_TAG.CATEGORY_ID.eq(categoryId)).execute();
  }

  public Set<UUID> findGrantedSecurityTags(DSLContext dsl, UUID userId) {
    return Set.copyOf(
        dsl.select(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID)
            .from(USER_DATA_SECURITY)
            .where(USER_DATA_SECURITY.USER_ID.eq(userId))
            .fetch(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID));
  }

  public int nextViewOrder(DSLContext dsl) {
    Integer maxViewOrder =
        dsl.select(DSL.max(INDEX_CATEGORY.VIEW_ORDER))
            .from(INDEX_CATEGORY)
            .fetchOne(0, Integer.class);
    return maxViewOrder == null ? 1 : maxViewOrder + 1;
  }

  public boolean updateViewOrder(DSLContext dsl, UUID id, int viewOrder) {
    return dsl.update(INDEX_CATEGORY)
            .set(INDEX_CATEGORY.VIEW_ORDER, viewOrder)
            .where(INDEX_CATEGORY.ID.eq(id))
            .execute()
        == 1;
  }

  private IndexCategory mapRecord(org.jooq.Record record) {
    return new IndexCategory(
        record.get(INDEX_CATEGORY.ID),
        record.get(INDEX_CATEGORY.NAME),
        record.get(INDEX_CATEGORY.INDEX_DATA_SECURITY_ID),
        Boolean.TRUE.equals(record.get(INDEX_CATEGORY_MENU)),
        record.get(INDEX_CATEGORY.VIEW_ORDER));
  }

  private void upsertEnglishTranslation(DSLContext dsl, UUID categoryId, String input) {
    dsl.insertInto(TRANSLATIONS_CATEGORY)
        .columns(
            TRANSLATIONS_CATEGORY.TEXT_ID,
            TRANSLATIONS_CATEGORY.INDEX_ID,
            TRANSLATIONS_CATEGORY.LANGUAGE_ID,
            TRANSLATIONS_CATEGORY.INPUT)
        .values(UUID.randomUUID(), categoryId, "EN", input)
        .onConflict(TRANSLATIONS_CATEGORY.INDEX_ID, TRANSLATIONS_CATEGORY.LANGUAGE_ID)
        .doUpdate()
        .set(TRANSLATIONS_CATEGORY.INPUT, input)
        .execute();
  }
}
