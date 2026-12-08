package nl.sol.vampiredatabase.admintranslation.service;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_BOON;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_CATEGORY;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_INFO;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_TAG;
import static nl.sol.vampiredatabase.jooq.Tables.SITE_ELEMENTS;
import static nl.sol.vampiredatabase.jooq.Tables.TRANSLATIONS_SITE_ELEMENTS;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import nl.sol.vampiredatabase.admintranslation.model.AdminTranslationRow;
import nl.sol.vampiredatabase.admintranslation.model.AdminTranslationUpdate;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class AdminTranslationService {

  private static final String GLOBAL_PAGE = "global";
  private static final String BOON = "boon";
  private static final String INFO = "info";
  private static final String CATEGORY = "category";
  private static final String TAG = "tag";
  private static final String SITE_ELEMENT = "site-element";

  private static final Table<?> TRANSLATIONS_BOON = DSL.table(DSL.name("translations_boon"));
  private static final Table<?> TRANSLATIONS_INFO = DSL.table(DSL.name("translations_info"));
  private static final Table<?> TRANSLATIONS_CATEGORY =
      DSL.table(DSL.name("translations_category"));
  private static final Table<?> TRANSLATIONS_TAGS = DSL.table(DSL.name("translations_tags"));

  private static final Field<UUID> TRANSLATION_TEXT_ID =
      DSL.field(DSL.name("text_id"), SQLDataType.UUID);
  private static final Field<UUID> TRANSLATION_INDEX_ID =
      DSL.field(DSL.name("index_id"), SQLDataType.UUID);
  private static final Field<String> TRANSLATION_LANGUAGE_ID =
      DSL.field(DSL.name("language_id"), SQLDataType.CHAR(2));
  private static final Field<String> TRANSLATION_INPUT =
      DSL.field(DSL.name("input"), SQLDataType.VARCHAR);

  private final DSLContext dsl;

  public AdminTranslationService(DSLContext dsl) {
    this.dsl = dsl;
  }

  public List<AdminTranslationRow> listAll() {
    Map<String, MutableTranslationRow> rows = new LinkedHashMap<>();

    dsl.select(INDEX_INFO.ID, INDEX_INFO.NAME)
        .from(INDEX_INFO)
        .fetch()
        .forEach(
            record ->
                addRow(
                    rows,
                    INFO,
                    record.get(INDEX_INFO.ID),
                    record.get(INDEX_INFO.NAME),
                    GLOBAL_PAGE));

    dsl.select(INDEX_BOON.ID, INDEX_BOON.NAME)
        .from(INDEX_BOON)
        .fetch()
        .forEach(
            record ->
                addRow(
                    rows,
                    BOON,
                    record.get(INDEX_BOON.ID),
                    record.get(INDEX_BOON.NAME),
                    GLOBAL_PAGE));

    dsl.select(INDEX_CATEGORY.ID, INDEX_CATEGORY.NAME)
        .from(INDEX_CATEGORY)
        .fetch()
        .forEach(
            record ->
                addRow(
                    rows,
                    CATEGORY,
                    record.get(INDEX_CATEGORY.ID),
                    record.get(INDEX_CATEGORY.NAME),
                    GLOBAL_PAGE));

    dsl.select(INDEX_TAG.ID, INDEX_TAG.NAME)
        .from(INDEX_TAG)
        .fetch()
        .forEach(
            record ->
                addRow(
                    rows, TAG, record.get(INDEX_TAG.ID), record.get(INDEX_TAG.NAME), GLOBAL_PAGE));

    dsl.select(SITE_ELEMENTS.ID, SITE_ELEMENTS.TRANSLATION_KEY, SITE_ELEMENTS.PAGE)
        .from(SITE_ELEMENTS)
        .fetch()
        .forEach(
            record ->
                addRow(
                    rows,
                    SITE_ELEMENT,
                    record.get(SITE_ELEMENTS.ID),
                    record.get(SITE_ELEMENTS.TRANSLATION_KEY),
                    record.get(SITE_ELEMENTS.PAGE)));

    attachIndexTranslations(rows, BOON, TRANSLATIONS_BOON);
    attachIndexTranslations(rows, INFO, TRANSLATIONS_INFO);
    attachIndexTranslations(rows, CATEGORY, TRANSLATIONS_CATEGORY);
    attachIndexTranslations(rows, TAG, TRANSLATIONS_TAGS);

    dsl.select(
            TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID,
            TRANSLATIONS_SITE_ELEMENTS.LANGUAGE,
            TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD)
        .from(TRANSLATIONS_SITE_ELEMENTS)
        .fetch()
        .forEach(
            record ->
                addTranslation(
                    rows,
                    SITE_ELEMENT,
                    record.get(TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID),
                    record.get(TRANSLATIONS_SITE_ELEMENTS.LANGUAGE),
                    record.get(TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD)));

    return rows.values().stream()
        .map(MutableTranslationRow::toRow)
        .sorted(
            Comparator.comparing(AdminTranslationRow::page, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AdminTranslationRow::systemName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AdminTranslationRow::sourceType, String.CASE_INSENSITIVE_ORDER))
        .toList();
  }

  public AdminTranslationRow save(AdminTranslationUpdate request) {
    AdminTranslationUpdate normalized = normalize(request);
    UUID sourceId = parseSourceId(normalized.sourceId());

    if (normalized.translations().isEmpty()) {
      throw new BadRequestException("At least one translation is required");
    }

    requireExisting(normalized.sourceType(), sourceId);

    for (Map.Entry<String, String> entry : normalized.translations().entrySet()) {
      String language = normalizeLanguage(entry.getKey());
      String translation = entry.getValue() == null ? "" : entry.getValue();
      switch (normalized.sourceType()) {
        case BOON -> upsertIndexTranslation(TRANSLATIONS_BOON, sourceId, language, translation);
        case INFO -> upsertIndexTranslation(TRANSLATIONS_INFO, sourceId, language, translation);
        case CATEGORY ->
            upsertIndexTranslation(TRANSLATIONS_CATEGORY, sourceId, language, translation);
        case TAG -> upsertIndexTranslation(TRANSLATIONS_TAGS, sourceId, language, translation);
        case SITE_ELEMENT -> upsertSiteElementTranslation(sourceId, language, translation);
        default -> throw new BadRequestException("Unsupported translation source type");
      }
    }

    return listAll().stream()
        .filter(
            row ->
                row.sourceType().equals(normalized.sourceType())
                    && row.sourceId().equals(sourceId.toString()))
        .findFirst()
        .orElseThrow(() -> new NotFoundException("Saved translation row could not be reloaded"));
  }

  public List<AdminTranslationRow> saveAll(List<AdminTranslationUpdate> requests) {
    if (requests == null || requests.isEmpty()) {
      throw new BadRequestException("At least one translation update is required");
    }

    List<AdminTranslationRow> saved = new ArrayList<>();
    for (AdminTranslationUpdate request : requests) {
      saved.add(save(request));
    }
    return saved;
  }

  private void attachIndexTranslations(
      Map<String, MutableTranslationRow> rows, String sourceType, Table<?> translationTable) {
    dsl.select(TRANSLATION_INDEX_ID, TRANSLATION_LANGUAGE_ID, TRANSLATION_INPUT)
        .from(translationTable)
        .fetch()
        .forEach(
            record ->
                addTranslation(
                    rows,
                    sourceType,
                    record.get(TRANSLATION_INDEX_ID),
                    record.get(TRANSLATION_LANGUAGE_ID),
                    record.get(TRANSLATION_INPUT)));
  }

  private void addRow(
      Map<String, MutableTranslationRow> rows,
      String sourceType,
      UUID sourceId,
      String systemName,
      String page) {
    rows.put(
        rowKey(sourceType, sourceId),
        new MutableTranslationRow(sourceType, sourceId.toString(), systemName, page));
  }

  private void addTranslation(
      Map<String, MutableTranslationRow> rows,
      String sourceType,
      UUID sourceId,
      String language,
      String translation) {
    MutableTranslationRow row = rows.get(rowKey(sourceType, sourceId));
    if (row != null) {
      row.translations.put(normalizeLanguage(language), translation == null ? "" : translation);
    }
  }

  private void upsertIndexTranslation(
      Table<?> translationTable, UUID sourceId, String language, String translation) {
    dsl.insertInto(translationTable)
        .columns(
            TRANSLATION_TEXT_ID, TRANSLATION_INDEX_ID, TRANSLATION_LANGUAGE_ID, TRANSLATION_INPUT)
        .values(UUID.randomUUID(), sourceId, language, translation)
        .onConflict(TRANSLATION_INDEX_ID, TRANSLATION_LANGUAGE_ID)
        .doUpdate()
        .set(TRANSLATION_INPUT, translation)
        .execute();
  }

  private void upsertSiteElementTranslation(UUID sourceId, String language, String translation) {
    dsl.insertInto(TRANSLATIONS_SITE_ELEMENTS)
        .columns(
            TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID,
            TRANSLATIONS_SITE_ELEMENTS.LANGUAGE,
            TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD)
        .values(sourceId, language, translation)
        .onConflict(TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID, TRANSLATIONS_SITE_ELEMENTS.LANGUAGE)
        .doUpdate()
        .set(TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD, translation)
        .execute();
  }

  private void requireExisting(String sourceType, UUID sourceId) {
    boolean exists =
        switch (sourceType) {
          case BOON -> exists(INDEX_BOON.ID, INDEX_BOON, sourceId);
          case INFO -> exists(INDEX_INFO.ID, INDEX_INFO, sourceId);
          case CATEGORY -> exists(INDEX_CATEGORY.ID, INDEX_CATEGORY, sourceId);
          case TAG -> exists(INDEX_TAG.ID, INDEX_TAG, sourceId);
          case SITE_ELEMENT -> exists(SITE_ELEMENTS.ID, SITE_ELEMENTS, sourceId);
          default -> false;
        };

    if (!exists) {
      throw new NotFoundException("Translation source not found");
    }
  }

  private boolean exists(Field<UUID> idField, Table<?> table, UUID sourceId) {
    return dsl.fetchExists(dsl.selectOne().from(table).where(idField.eq(sourceId)));
  }

  private AdminTranslationUpdate normalize(AdminTranslationUpdate request) {
    if (request == null) {
      throw new BadRequestException("Translation update payload is required");
    }

    String sourceType = normalizeSourceType(request.sourceType());
    String sourceId = Objects.requireNonNull(request.sourceId(), "Source id is required").trim();
    if (sourceId.isEmpty()) {
      throw new BadRequestException("Source id is required");
    }

    Map<String, String> translations = new LinkedHashMap<>();
    if (request.translations() != null) {
      for (Map.Entry<String, String> entry : request.translations().entrySet()) {
        if (entry.getKey() == null || entry.getKey().isBlank()) {
          continue;
        }
        translations.put(
            normalizeLanguage(entry.getKey()), entry.getValue() == null ? "" : entry.getValue());
      }
    }

    return new AdminTranslationUpdate(sourceType, sourceId, translations);
  }

  private String normalizeSourceType(String sourceType) {
    String normalized =
        Objects.requireNonNull(sourceType, "Source type is required")
            .trim()
            .toLowerCase(Locale.ROOT);
    return switch (normalized) {
      case BOON, INFO, CATEGORY, TAG, SITE_ELEMENT -> normalized;
      default -> throw new BadRequestException("Unsupported translation source type");
    };
  }

  private String normalizeLanguage(String language) {
    String normalized =
        Objects.requireNonNull(language, "Language is required").trim().toUpperCase(Locale.ROOT);
    if (normalized.isEmpty()) {
      throw new BadRequestException("Language is required");
    }
    return normalized;
  }

  private UUID parseSourceId(String sourceId) {
    try {
      return UUID.fromString(sourceId);
    } catch (IllegalArgumentException ex) {
      throw new BadRequestException("Source id must be a UUID");
    }
  }

  private String rowKey(String sourceType, UUID sourceId) {
    return sourceType + ":" + sourceId;
  }

  private static final class MutableTranslationRow {
    private final String sourceType;
    private final String sourceId;
    private final String systemName;
    private final String page;
    private final Map<String, String> translations = new LinkedHashMap<>();

    private MutableTranslationRow(
        String sourceType, String sourceId, String systemName, String page) {
      this.sourceType = sourceType;
      this.sourceId = sourceId;
      this.systemName = systemName;
      this.page = page;
    }

    private AdminTranslationRow toRow() {
      return new AdminTranslationRow(
          sourceType, sourceId, systemName, page, Map.copyOf(translations));
    }
  }
}
