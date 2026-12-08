package nl.sol.vampiredatabase.searchlayout.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_CATEGORY;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_INFO;
import static nl.sol.vampiredatabase.jooq.Tables.USER_PERSON_SEARCH_LAYOUT;
import static nl.sol.vampiredatabase.jooq.Tables.USER_PERSON_SEARCH_LAYOUT_INFO;
import static nl.sol.vampiredatabase.jooq.Tables.USER_PERSON_SEARCH_LAYOUT_TAG_CATEGORY;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.searchlayout.model.PersonSearchLayout;
import nl.sol.vampiredatabase.searchlayout.model.PersonSearchLayoutCommand;
import nl.sol.vampiredatabase.searchlayout.model.PersonSearchLayoutSort;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.impl.DSL;

@ApplicationScoped
public class PersonSearchLayoutRepository {

  private static final Field<UUID> LAYOUT_ID = USER_PERSON_SEARCH_LAYOUT.ID;
  private static final Field<UUID> LAYOUT_USER_ID = USER_PERSON_SEARCH_LAYOUT.USER_ID;
  private static final Field<String> LAYOUT_NAME = USER_PERSON_SEARCH_LAYOUT.NAME;
  private static final Field<Boolean> LAYOUT_IS_DEFAULT = USER_PERSON_SEARCH_LAYOUT.IS_DEFAULT;
  private static final Field<Boolean> LAYOUT_IS_SHARED = USER_PERSON_SEARCH_LAYOUT.IS_SHARED;
  private static final Field<Boolean> LAYOUT_IS_GLOBAL_DEFAULT =
      USER_PERSON_SEARCH_LAYOUT.IS_GLOBAL_DEFAULT;
  private static final Field<Boolean> LAYOUT_SHOW_BADGES = USER_PERSON_SEARCH_LAYOUT.SHOW_BADGES;
  private static final Field<String> LAYOUT_SORT_DIRECTION =
      USER_PERSON_SEARCH_LAYOUT.SORT_DIRECTION;
  private static final Field<String> LAYOUT_SORT_PERSON_FIELD =
      USER_PERSON_SEARCH_LAYOUT.SORT_PERSON_FIELD;
  private static final Field<UUID> LAYOUT_SORT_INFO_INDEX_ID =
      USER_PERSON_SEARCH_LAYOUT.SORT_INFO_INDEX_ID;
  private static final Field<UUID> LAYOUT_SORT_TAG_CATEGORY_ID =
      USER_PERSON_SEARCH_LAYOUT.SORT_TAG_CATEGORY_ID;

  private static final Field<UUID> LAYOUT_INFO_LAYOUT_ID =
      USER_PERSON_SEARCH_LAYOUT_INFO.USER_PERSON_SEARCH_LAYOUT_ID;
  private static final Field<UUID> LAYOUT_INFO_INDEX_INFO_ID =
      USER_PERSON_SEARCH_LAYOUT_INFO.INDEX_INFO_ID;
  private static final Field<Integer> LAYOUT_INFO_DISPLAY_ORDER =
      USER_PERSON_SEARCH_LAYOUT_INFO.DISPLAY_ORDER;

  private static final Field<UUID> LAYOUT_TAG_CATEGORY_LAYOUT_ID =
      USER_PERSON_SEARCH_LAYOUT_TAG_CATEGORY.USER_PERSON_SEARCH_LAYOUT_ID;
  private static final Field<UUID> LAYOUT_TAG_CATEGORY_INDEX_CATEGORY_ID =
      USER_PERSON_SEARCH_LAYOUT_TAG_CATEGORY.INDEX_CATEGORY_ID;
  private static final Field<Integer> LAYOUT_TAG_CATEGORY_DISPLAY_ORDER =
      USER_PERSON_SEARCH_LAYOUT_TAG_CATEGORY.DISPLAY_ORDER;

  private static final Field<UUID> INDEX_INFO_ID = INDEX_INFO.ID;
  private static final Field<UUID> INDEX_CATEGORY_ID = INDEX_CATEGORY.ID;

  public List<PersonSearchLayout> findAllAccessibleByUserId(DSLContext dsl, UUID userId) {
    var records =
        dsl.select(
                LAYOUT_ID,
                LAYOUT_NAME,
                LAYOUT_IS_SHARED,
                LAYOUT_IS_DEFAULT,
                LAYOUT_IS_GLOBAL_DEFAULT,
                LAYOUT_SHOW_BADGES,
                LAYOUT_SORT_DIRECTION,
                LAYOUT_SORT_PERSON_FIELD,
                LAYOUT_SORT_INFO_INDEX_ID,
                LAYOUT_SORT_TAG_CATEGORY_ID)
            .from(USER_PERSON_SEARCH_LAYOUT)
            .where(LAYOUT_USER_ID.eq(userId).or(LAYOUT_IS_SHARED.eq(true)))
            .orderBy(
                LAYOUT_IS_GLOBAL_DEFAULT.desc(),
                LAYOUT_IS_DEFAULT.desc(),
                LAYOUT_IS_SHARED.desc(),
                LAYOUT_NAME.asc())
            .fetch();
    return hydrateLayouts(dsl, records);
  }

  public Optional<PersonSearchLayout> findAccessibleById(
      DSLContext dsl, UUID userId, UUID layoutId) {
    Record record =
        dsl.select(
                LAYOUT_ID,
                LAYOUT_NAME,
                LAYOUT_IS_SHARED,
                LAYOUT_IS_DEFAULT,
                LAYOUT_IS_GLOBAL_DEFAULT,
                LAYOUT_SHOW_BADGES,
                LAYOUT_SORT_DIRECTION,
                LAYOUT_SORT_PERSON_FIELD,
                LAYOUT_SORT_INFO_INDEX_ID,
                LAYOUT_SORT_TAG_CATEGORY_ID)
            .from(USER_PERSON_SEARCH_LAYOUT)
            .where(LAYOUT_USER_ID.eq(userId).or(LAYOUT_IS_SHARED.eq(true)))
            .and(LAYOUT_ID.eq(layoutId))
            .fetchOne();
    if (record == null) {
      return Optional.empty();
    }
    return Optional.of(hydrateLayouts(dsl, List.of(record)).getFirst());
  }

  public Optional<PersonSearchLayout> findDefaultByUserId(DSLContext dsl, UUID userId) {
    Record record =
        dsl.select(
                LAYOUT_ID,
                LAYOUT_NAME,
                LAYOUT_IS_SHARED,
                LAYOUT_IS_DEFAULT,
                LAYOUT_IS_GLOBAL_DEFAULT,
                LAYOUT_SHOW_BADGES,
                LAYOUT_SORT_DIRECTION,
                LAYOUT_SORT_PERSON_FIELD,
                LAYOUT_SORT_INFO_INDEX_ID,
                LAYOUT_SORT_TAG_CATEGORY_ID)
            .from(USER_PERSON_SEARCH_LAYOUT)
            .where(LAYOUT_USER_ID.eq(userId))
            .and(LAYOUT_IS_SHARED.eq(false))
            .and(LAYOUT_IS_DEFAULT.eq(true))
            .fetchOne();
    if (record == null) {
      return Optional.empty();
    }
    return Optional.of(hydrateLayouts(dsl, List.of(record)).getFirst());
  }

  public Optional<PersonSearchLayout> findGlobalDefault(DSLContext dsl) {
    Record record =
        dsl.select(
                LAYOUT_ID,
                LAYOUT_NAME,
                LAYOUT_IS_SHARED,
                LAYOUT_IS_DEFAULT,
                LAYOUT_IS_GLOBAL_DEFAULT,
                LAYOUT_SHOW_BADGES,
                LAYOUT_SORT_DIRECTION,
                LAYOUT_SORT_PERSON_FIELD,
                LAYOUT_SORT_INFO_INDEX_ID,
                LAYOUT_SORT_TAG_CATEGORY_ID)
            .from(USER_PERSON_SEARCH_LAYOUT)
            .where(LAYOUT_IS_GLOBAL_DEFAULT.eq(true))
            .fetchOne();
    if (record == null) {
      return Optional.empty();
    }
    return Optional.of(hydrateLayouts(dsl, List.of(record)).getFirst());
  }

  public UUID insert(DSLContext dsl, UUID userId, PersonSearchLayoutCommand command) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(USER_PERSON_SEARCH_LAYOUT)
        .columns(
            LAYOUT_ID,
            LAYOUT_USER_ID,
            LAYOUT_NAME,
            LAYOUT_IS_SHARED,
            LAYOUT_IS_DEFAULT,
            LAYOUT_IS_GLOBAL_DEFAULT,
            LAYOUT_SHOW_BADGES,
            LAYOUT_SORT_DIRECTION,
            LAYOUT_SORT_PERSON_FIELD,
            LAYOUT_SORT_INFO_INDEX_ID,
            LAYOUT_SORT_TAG_CATEGORY_ID)
        .values(
            id,
            userId,
            command.name(),
            command.sharedLayout(),
            command.defaultLayout(),
            command.globalDefaultLayout(),
            command.showBadges(),
            command.sort() == null ? null : command.sort().direction(),
            command.sort() == null ? null : command.sort().personField(),
            command.sort() == null ? null : command.sort().infoIndexId(),
            command.sort() == null ? null : command.sort().tagCategoryId())
        .execute();
    replaceInfoSelections(dsl, id, command.infoIndexIds());
    replaceTagCategorySelections(dsl, id, command.tagCategoryIds());
    return id;
  }

  public boolean update(DSLContext dsl, UUID layoutId, PersonSearchLayoutCommand command) {
    boolean updated =
        dsl.update(USER_PERSON_SEARCH_LAYOUT)
                .set(LAYOUT_NAME, command.name())
                .set(LAYOUT_IS_SHARED, command.sharedLayout())
                .set(LAYOUT_IS_DEFAULT, command.defaultLayout())
                .set(LAYOUT_IS_GLOBAL_DEFAULT, command.globalDefaultLayout())
                .set(LAYOUT_SHOW_BADGES, command.showBadges())
                .set(
                    LAYOUT_SORT_DIRECTION,
                    command.sort() == null ? null : command.sort().direction())
                .set(
                    LAYOUT_SORT_PERSON_FIELD,
                    command.sort() == null ? null : command.sort().personField())
                .set(
                    LAYOUT_SORT_INFO_INDEX_ID,
                    command.sort() == null ? null : command.sort().infoIndexId())
                .set(
                    LAYOUT_SORT_TAG_CATEGORY_ID,
                    command.sort() == null ? null : command.sort().tagCategoryId())
                .where(LAYOUT_ID.eq(layoutId))
                .execute()
            == 1;
    if (!updated) {
      return false;
    }
    replaceInfoSelections(dsl, layoutId, command.infoIndexIds());
    replaceTagCategorySelections(dsl, layoutId, command.tagCategoryIds());
    return true;
  }

  public boolean delete(DSLContext dsl, UUID layoutId) {
    return dsl.deleteFrom(USER_PERSON_SEARCH_LAYOUT).where(LAYOUT_ID.eq(layoutId)).execute() == 1;
  }

  public long countPersonalByUserId(DSLContext dsl, UUID userId) {
    return dsl.fetchCount(
        USER_PERSON_SEARCH_LAYOUT, LAYOUT_USER_ID.eq(userId).and(LAYOUT_IS_SHARED.eq(false)));
  }

  public void clearDefaultForUser(DSLContext dsl, UUID userId) {
    dsl.update(USER_PERSON_SEARCH_LAYOUT)
        .set(LAYOUT_IS_DEFAULT, false)
        .where(LAYOUT_USER_ID.eq(userId))
        .and(LAYOUT_IS_SHARED.eq(false))
        .execute();
  }

  public void clearGlobalDefault(DSLContext dsl) {
    dsl.update(USER_PERSON_SEARCH_LAYOUT)
        .set(LAYOUT_IS_GLOBAL_DEFAULT, false)
        .where(LAYOUT_IS_GLOBAL_DEFAULT.eq(true))
        .execute();
  }

  public int countExistingInfoIndexIds(DSLContext dsl, List<UUID> indexIds) {
    if (indexIds.isEmpty()) {
      return 0;
    }
    return dsl.fetchCount(INDEX_INFO, INDEX_INFO_ID.in(indexIds));
  }

  public int countExistingTagCategoryIds(DSLContext dsl, List<UUID> categoryIds) {
    if (categoryIds.isEmpty()) {
      return 0;
    }
    return dsl.fetchCount(INDEX_CATEGORY, INDEX_CATEGORY_ID.in(categoryIds));
  }

  private void replaceInfoSelections(DSLContext dsl, UUID layoutId, List<UUID> infoIndexIds) {
    dsl.deleteFrom(USER_PERSON_SEARCH_LAYOUT_INFO)
        .where(LAYOUT_INFO_LAYOUT_ID.eq(layoutId))
        .execute();
    if (infoIndexIds.isEmpty()) {
      return;
    }
    List<org.jooq.Row3<UUID, UUID, Integer>> rows = new ArrayList<>();
    for (int i = 0; i < infoIndexIds.size(); i++) {
      rows.add(DSL.row(layoutId, infoIndexIds.get(i), i));
    }
    dsl.insertInto(USER_PERSON_SEARCH_LAYOUT_INFO)
        .columns(LAYOUT_INFO_LAYOUT_ID, LAYOUT_INFO_INDEX_INFO_ID, LAYOUT_INFO_DISPLAY_ORDER)
        .valuesOfRows(rows)
        .execute();
  }

  private void replaceTagCategorySelections(
      DSLContext dsl, UUID layoutId, List<UUID> tagCategoryIds) {
    dsl.deleteFrom(USER_PERSON_SEARCH_LAYOUT_TAG_CATEGORY)
        .where(LAYOUT_TAG_CATEGORY_LAYOUT_ID.eq(layoutId))
        .execute();
    if (tagCategoryIds.isEmpty()) {
      return;
    }
    List<org.jooq.Row3<UUID, UUID, Integer>> rows = new ArrayList<>();
    for (int i = 0; i < tagCategoryIds.size(); i++) {
      rows.add(DSL.row(layoutId, tagCategoryIds.get(i), i));
    }
    dsl.insertInto(USER_PERSON_SEARCH_LAYOUT_TAG_CATEGORY)
        .columns(
            LAYOUT_TAG_CATEGORY_LAYOUT_ID,
            LAYOUT_TAG_CATEGORY_INDEX_CATEGORY_ID,
            LAYOUT_TAG_CATEGORY_DISPLAY_ORDER)
        .valuesOfRows(rows)
        .execute();
  }

  private List<PersonSearchLayout> hydrateLayouts(
      DSLContext dsl, List<? extends Record> layoutRecords) {
    if (layoutRecords.isEmpty()) {
      return List.of();
    }

    List<UUID> layoutIds = layoutRecords.stream().map(record -> record.get(LAYOUT_ID)).toList();
    Map<UUID, List<UUID>> infoIdsByLayout = loadInfoIdsByLayout(dsl, layoutIds);
    Map<UUID, List<UUID>> tagCategoryIdsByLayout = loadTagCategoryIdsByLayout(dsl, layoutIds);

    return layoutRecords.stream()
        .map(
            record ->
                new PersonSearchLayout(
                    record.get(LAYOUT_ID),
                    record.get(LAYOUT_NAME),
                    Boolean.TRUE.equals(record.get(LAYOUT_IS_SHARED)),
                    Boolean.TRUE.equals(record.get(LAYOUT_IS_DEFAULT)),
                    Boolean.TRUE.equals(record.get(LAYOUT_IS_GLOBAL_DEFAULT)),
                    Boolean.TRUE.equals(record.get(LAYOUT_SHOW_BADGES)),
                    infoIdsByLayout.getOrDefault(record.get(LAYOUT_ID), List.of()),
                    tagCategoryIdsByLayout.getOrDefault(record.get(LAYOUT_ID), List.of()),
                    mapSort(record)))
        .toList();
  }

  private Map<UUID, List<UUID>> loadInfoIdsByLayout(DSLContext dsl, List<UUID> layoutIds) {
    Map<UUID, List<UUID>> values = new LinkedHashMap<>();
    dsl.select(LAYOUT_INFO_LAYOUT_ID, LAYOUT_INFO_INDEX_INFO_ID)
        .from(USER_PERSON_SEARCH_LAYOUT_INFO)
        .where(LAYOUT_INFO_LAYOUT_ID.in(layoutIds))
        .orderBy(LAYOUT_INFO_LAYOUT_ID.asc(), LAYOUT_INFO_DISPLAY_ORDER.asc())
        .fetch()
        .forEach(
            record ->
                values
                    .computeIfAbsent(
                        record.get(LAYOUT_INFO_LAYOUT_ID), ignored -> new ArrayList<>())
                    .add(record.get(LAYOUT_INFO_INDEX_INFO_ID)));
    return values;
  }

  private Map<UUID, List<UUID>> loadTagCategoryIdsByLayout(DSLContext dsl, List<UUID> layoutIds) {
    Map<UUID, List<UUID>> values = new LinkedHashMap<>();
    dsl.select(LAYOUT_TAG_CATEGORY_LAYOUT_ID, LAYOUT_TAG_CATEGORY_INDEX_CATEGORY_ID)
        .from(USER_PERSON_SEARCH_LAYOUT_TAG_CATEGORY)
        .where(LAYOUT_TAG_CATEGORY_LAYOUT_ID.in(layoutIds))
        .orderBy(LAYOUT_TAG_CATEGORY_LAYOUT_ID.asc(), LAYOUT_TAG_CATEGORY_DISPLAY_ORDER.asc())
        .fetch()
        .forEach(
            record ->
                values
                    .computeIfAbsent(
                        record.get(LAYOUT_TAG_CATEGORY_LAYOUT_ID), ignored -> new ArrayList<>())
                    .add(record.get(LAYOUT_TAG_CATEGORY_INDEX_CATEGORY_ID)));
    return values;
  }

  private PersonSearchLayoutSort mapSort(Record record) {
    String direction = record.get(LAYOUT_SORT_DIRECTION);
    String personField = record.get(LAYOUT_SORT_PERSON_FIELD);
    UUID infoIndexId = record.get(LAYOUT_SORT_INFO_INDEX_ID);
    UUID tagCategoryId = record.get(LAYOUT_SORT_TAG_CATEGORY_ID);
    if (direction == null && personField == null && infoIndexId == null && tagCategoryId == null) {
      return null;
    }
    return new PersonSearchLayoutSort(direction, personField, infoIndexId, tagCategoryId);
  }
}
