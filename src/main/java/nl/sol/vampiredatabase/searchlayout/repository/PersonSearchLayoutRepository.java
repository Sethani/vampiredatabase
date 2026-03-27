package nl.sol.vampiredatabase.searchlayout.repository;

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
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class PersonSearchLayoutRepository {

  private static final Table<?> LAYOUT = DSL.table(DSL.name("user_person_search_layout"));
  private static final Table<?> LAYOUT_INFO = DSL.table(DSL.name("user_person_search_layout_info"));
  private static final Table<?> LAYOUT_TAG_CATEGORY =
      DSL.table(DSL.name("user_person_search_layout_tag_category"));
  private static final Table<?> INDEX_INFO = DSL.table(DSL.name("index_info"));
  private static final Table<?> INDEX_CATEGORY = DSL.table(DSL.name("index_category"));

  private static final Field<UUID> LAYOUT_ID =
      DSL.field(DSL.name("user_person_search_layout", "id"), SQLDataType.UUID);
  private static final Field<UUID> LAYOUT_USER_ID =
      DSL.field(DSL.name("user_person_search_layout", "user_id"), SQLDataType.UUID);
  private static final Field<String> LAYOUT_NAME =
      DSL.field(DSL.name("user_person_search_layout", "name"), SQLDataType.CLOB);
  private static final Field<Boolean> LAYOUT_IS_DEFAULT =
      DSL.field(DSL.name("user_person_search_layout", "is_default"), SQLDataType.BOOLEAN);
  private static final Field<Boolean> LAYOUT_IS_SHARED =
      DSL.field(DSL.name("user_person_search_layout", "is_shared"), SQLDataType.BOOLEAN);
  private static final Field<Boolean> LAYOUT_IS_GLOBAL_DEFAULT =
      DSL.field(DSL.name("user_person_search_layout", "is_global_default"), SQLDataType.BOOLEAN);
  private static final Field<Boolean> LAYOUT_SHOW_BADGES =
      DSL.field(DSL.name("user_person_search_layout", "show_badges"), SQLDataType.BOOLEAN);
  private static final Field<String> LAYOUT_SORT_DIRECTION =
      DSL.field(DSL.name("user_person_search_layout", "sort_direction"), SQLDataType.CLOB);
  private static final Field<String> LAYOUT_SORT_PERSON_FIELD =
      DSL.field(DSL.name("user_person_search_layout", "sort_person_field"), SQLDataType.CLOB);
  private static final Field<UUID> LAYOUT_SORT_INFO_INDEX_ID =
      DSL.field(DSL.name("user_person_search_layout", "sort_info_index_id"), SQLDataType.UUID);
  private static final Field<UUID> LAYOUT_SORT_TAG_CATEGORY_ID =
      DSL.field(DSL.name("user_person_search_layout", "sort_tag_category_id"), SQLDataType.UUID);

  private static final Field<UUID> LAYOUT_INFO_LAYOUT_ID =
      DSL.field(DSL.name("user_person_search_layout_info", "user_person_search_layout_id"), SQLDataType.UUID);
  private static final Field<UUID> LAYOUT_INFO_INDEX_INFO_ID =
      DSL.field(DSL.name("user_person_search_layout_info", "index_info_id"), SQLDataType.UUID);
  private static final Field<Integer> LAYOUT_INFO_DISPLAY_ORDER =
      DSL.field(DSL.name("user_person_search_layout_info", "display_order"), SQLDataType.INTEGER);

  private static final Field<UUID> LAYOUT_TAG_CATEGORY_LAYOUT_ID =
      DSL.field(
          DSL.name("user_person_search_layout_tag_category", "user_person_search_layout_id"),
          SQLDataType.UUID);
  private static final Field<UUID> LAYOUT_TAG_CATEGORY_INDEX_CATEGORY_ID =
      DSL.field(
          DSL.name("user_person_search_layout_tag_category", "index_category_id"), SQLDataType.UUID);
  private static final Field<Integer> LAYOUT_TAG_CATEGORY_DISPLAY_ORDER =
      DSL.field(
          DSL.name("user_person_search_layout_tag_category", "display_order"), SQLDataType.INTEGER);

  private static final Field<UUID> INDEX_INFO_ID =
      DSL.field(DSL.name("index_info", "id"), SQLDataType.UUID);
  private static final Field<UUID> INDEX_CATEGORY_ID =
      DSL.field(DSL.name("index_category", "id"), SQLDataType.UUID);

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
            .from(LAYOUT)
            .where(LAYOUT_USER_ID.eq(userId).or(LAYOUT_IS_SHARED.eq(true)))
            .orderBy(LAYOUT_IS_GLOBAL_DEFAULT.desc(), LAYOUT_IS_DEFAULT.desc(), LAYOUT_IS_SHARED.desc(), LAYOUT_NAME.asc())
            .fetch();
    return hydrateLayouts(dsl, records);
  }

  public Optional<PersonSearchLayout> findAccessibleById(DSLContext dsl, UUID userId, UUID layoutId) {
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
            .from(LAYOUT)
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
            .from(LAYOUT)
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
            .from(LAYOUT)
            .where(LAYOUT_IS_GLOBAL_DEFAULT.eq(true))
            .fetchOne();
    if (record == null) {
      return Optional.empty();
    }
    return Optional.of(hydrateLayouts(dsl, List.of(record)).getFirst());
  }

  public UUID insert(DSLContext dsl, UUID userId, PersonSearchLayoutCommand command) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(LAYOUT)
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
        dsl.update(LAYOUT)
                .set(LAYOUT_NAME, command.name())
                .set(LAYOUT_IS_SHARED, command.sharedLayout())
                .set(LAYOUT_IS_DEFAULT, command.defaultLayout())
                .set(LAYOUT_IS_GLOBAL_DEFAULT, command.globalDefaultLayout())
                .set(LAYOUT_SHOW_BADGES, command.showBadges())
                .set(LAYOUT_SORT_DIRECTION, command.sort() == null ? null : command.sort().direction())
                .set(LAYOUT_SORT_PERSON_FIELD, command.sort() == null ? null : command.sort().personField())
                .set(LAYOUT_SORT_INFO_INDEX_ID, command.sort() == null ? null : command.sort().infoIndexId())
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
    return dsl.deleteFrom(LAYOUT).where(LAYOUT_ID.eq(layoutId)).execute() == 1;
  }

  public long countPersonalByUserId(DSLContext dsl, UUID userId) {
    return dsl.fetchCount(LAYOUT, LAYOUT_USER_ID.eq(userId).and(LAYOUT_IS_SHARED.eq(false)));
  }

  public void clearDefaultForUser(DSLContext dsl, UUID userId) {
    dsl.update(LAYOUT)
        .set(LAYOUT_IS_DEFAULT, false)
        .where(LAYOUT_USER_ID.eq(userId))
        .and(LAYOUT_IS_SHARED.eq(false))
        .execute();
  }

  public void clearGlobalDefault(DSLContext dsl) {
    dsl.update(LAYOUT).set(LAYOUT_IS_GLOBAL_DEFAULT, false).where(LAYOUT_IS_GLOBAL_DEFAULT.eq(true)).execute();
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
    dsl.deleteFrom(LAYOUT_INFO).where(LAYOUT_INFO_LAYOUT_ID.eq(layoutId)).execute();
    if (infoIndexIds.isEmpty()) {
      return;
    }
    List<org.jooq.Row3<UUID, UUID, Integer>> rows = new ArrayList<>();
    for (int i = 0; i < infoIndexIds.size(); i++) {
      rows.add(DSL.row(layoutId, infoIndexIds.get(i), i));
    }
    dsl.insertInto(LAYOUT_INFO)
        .columns(LAYOUT_INFO_LAYOUT_ID, LAYOUT_INFO_INDEX_INFO_ID, LAYOUT_INFO_DISPLAY_ORDER)
        .valuesOfRows(rows)
        .execute();
  }

  private void replaceTagCategorySelections(DSLContext dsl, UUID layoutId, List<UUID> tagCategoryIds) {
    dsl.deleteFrom(LAYOUT_TAG_CATEGORY).where(LAYOUT_TAG_CATEGORY_LAYOUT_ID.eq(layoutId)).execute();
    if (tagCategoryIds.isEmpty()) {
      return;
    }
    List<org.jooq.Row3<UUID, UUID, Integer>> rows = new ArrayList<>();
    for (int i = 0; i < tagCategoryIds.size(); i++) {
      rows.add(DSL.row(layoutId, tagCategoryIds.get(i), i));
    }
    dsl.insertInto(LAYOUT_TAG_CATEGORY)
        .columns(
            LAYOUT_TAG_CATEGORY_LAYOUT_ID,
            LAYOUT_TAG_CATEGORY_INDEX_CATEGORY_ID,
            LAYOUT_TAG_CATEGORY_DISPLAY_ORDER)
        .valuesOfRows(rows)
        .execute();
  }

  private List<PersonSearchLayout> hydrateLayouts(DSLContext dsl, List<? extends Record> layoutRecords) {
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
        .from(LAYOUT_INFO)
        .where(LAYOUT_INFO_LAYOUT_ID.in(layoutIds))
        .orderBy(LAYOUT_INFO_LAYOUT_ID.asc(), LAYOUT_INFO_DISPLAY_ORDER.asc())
        .fetch()
        .forEach(
            record ->
                values
                    .computeIfAbsent(record.get(LAYOUT_INFO_LAYOUT_ID), ignored -> new ArrayList<>())
                    .add(record.get(LAYOUT_INFO_INDEX_INFO_ID)));
    return values;
  }

  private Map<UUID, List<UUID>> loadTagCategoryIdsByLayout(DSLContext dsl, List<UUID> layoutIds) {
    Map<UUID, List<UUID>> values = new LinkedHashMap<>();
    dsl.select(LAYOUT_TAG_CATEGORY_LAYOUT_ID, LAYOUT_TAG_CATEGORY_INDEX_CATEGORY_ID)
        .from(LAYOUT_TAG_CATEGORY)
        .where(LAYOUT_TAG_CATEGORY_LAYOUT_ID.in(layoutIds))
        .orderBy(LAYOUT_TAG_CATEGORY_LAYOUT_ID.asc(), LAYOUT_TAG_CATEGORY_DISPLAY_ORDER.asc())
        .fetch()
        .forEach(
            record ->
                values
                    .computeIfAbsent(record.get(LAYOUT_TAG_CATEGORY_LAYOUT_ID), ignored -> new ArrayList<>())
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
