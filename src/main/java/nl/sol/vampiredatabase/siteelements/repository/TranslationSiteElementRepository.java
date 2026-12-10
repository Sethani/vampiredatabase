package nl.sol.vampiredatabase.siteelements.repository;

import static nl.sol.vampiredatabase.jooq.Tables.TRANSLATIONS_SITE_ELEMENTS;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.siteelements.model.TranslationRecord;
import org.jooq.DSLContext;
import org.jooq.Record;

@ApplicationScoped
public class TranslationSiteElementRepository {
  public List<TranslationRecord> findAll(DSLContext dsl) {
    return dsl.select(
            TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID,
            TRANSLATIONS_SITE_ELEMENTS.LANGUAGE,
            TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD)
        .from(TRANSLATIONS_SITE_ELEMENTS)
        .orderBy(
            TRANSLATIONS_SITE_ELEMENTS.LANGUAGE.asc(),
            TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD.asc())
        .fetch(this::mapRecord);
  }

  public Optional<TranslationRecord> findByIdAndLanguage(DSLContext dsl, UUID id, String language) {
    return dsl.select(
            TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID,
            TRANSLATIONS_SITE_ELEMENTS.LANGUAGE,
            TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD)
        .from(TRANSLATIONS_SITE_ELEMENTS)
        .where(
            TRANSLATIONS_SITE_ELEMENTS
                .SITE_ELEMENT_ID
                .eq(id)
                .and(TRANSLATIONS_SITE_ELEMENTS.LANGUAGE.eq(language)))
        .fetchOptional(this::mapRecord);
  }

  public TranslationRecord insert(DSLContext dsl, TranslationRecord translationRecord) {
    dsl.insertInto(TRANSLATIONS_SITE_ELEMENTS)
        .columns(
            TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID,
            TRANSLATIONS_SITE_ELEMENTS.LANGUAGE,
            TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD)
        .values(
            translationRecord.elementId(),
            translationRecord.language(),
            translationRecord.translation())
        .execute();
    return findByIdAndLanguage(dsl, translationRecord.elementId(), translationRecord.language())
        .orElseThrow();
  }

  public TranslationRecord update(DSLContext dsl, TranslationRecord translationRecord) {
    boolean updated =
        dsl.update(TRANSLATIONS_SITE_ELEMENTS)
                .set(TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD, translationRecord.translation())
                .where(
                    TRANSLATIONS_SITE_ELEMENTS
                        .SITE_ELEMENT_ID
                        .eq(translationRecord.elementId())
                        .and(TRANSLATIONS_SITE_ELEMENTS.LANGUAGE.eq(translationRecord.language())))
                .execute()
            == 1;

    if (!updated) {
      return null;
    }

    return findByIdAndLanguage(dsl, translationRecord.elementId(), translationRecord.language())
        .orElseThrow();
  }

  public boolean delete(DSLContext dsl, UUID element, String language) {
    return dsl.deleteFrom(TRANSLATIONS_SITE_ELEMENTS)
            .where(
                TRANSLATIONS_SITE_ELEMENTS
                    .SITE_ELEMENT_ID
                    .eq(element)
                    .and(TRANSLATIONS_SITE_ELEMENTS.LANGUAGE.eq(language)))
            .execute()
        == 1;
  }

  private TranslationRecord mapRecord(Record record) {
    return new TranslationRecord(
        record.get(TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID),
        record.get(TRANSLATIONS_SITE_ELEMENTS.LANGUAGE),
        record.get(TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD));
  }
}
