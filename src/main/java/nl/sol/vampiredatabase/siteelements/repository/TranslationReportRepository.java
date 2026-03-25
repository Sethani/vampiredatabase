package nl.sol.vampiredatabase.siteelements.repository;

import static nl.sol.vampiredatabase.jooq.Tables.SITE_ELEMENTS;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_LANGUAGE;
import static nl.sol.vampiredatabase.jooq.Tables.TRANSLATIONS_SITE_ELEMENTS;

import jakarta.enterprise.context.ApplicationScoped;
import nl.sol.vampiredatabase.siteelements.model.MissingTranslationRow;
import nl.sol.vampiredatabase.siteelements.model.SiteElement;
import nl.sol.vampiredatabase.siteelements.model.TranslationElement;
import org.jooq.DSLContext;

import java.util.List;

@ApplicationScoped
public class TranslationReportRepository {

    public List<MissingTranslationRow> findMissingTranslations(DSLContext dsl) {
        return dsl.select(
                        SITE_ELEMENTS.ID,
                        SITE_ELEMENTS.TRANSLATION_KEY,
                        SITE_ELEMENTS.PAGE,
                        INDEX_LANGUAGE.ID)
                .from(SITE_ELEMENTS)
                .crossJoin(INDEX_LANGUAGE)
                .leftJoin(TRANSLATIONS_SITE_ELEMENTS)
                .on(TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID.eq(SITE_ELEMENTS.ID)
                        .and(TRANSLATIONS_SITE_ELEMENTS.LANGUAGE.eq(INDEX_LANGUAGE.ID)))
                .where(TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID.isNull())
                .orderBy(SITE_ELEMENTS.PAGE.asc(), SITE_ELEMENTS.TRANSLATION_KEY.asc(), INDEX_LANGUAGE.ID.asc())
                .fetch(record -> new MissingTranslationRow(
                        record.get(SITE_ELEMENTS.ID),
                        record.get(SITE_ELEMENTS.TRANSLATION_KEY),
                        record.get(SITE_ELEMENTS.PAGE),
                        record.get(INDEX_LANGUAGE.ID)
                ));
    }

    public List<TranslationElement> findAllOfPage(DSLContext dsl, String page, String language) {
        return dsl.select(SITE_ELEMENTS.TRANSLATION_KEY, TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD)
                .from(SITE_ELEMENTS)
                .leftJoin(TRANSLATIONS_SITE_ELEMENTS)
                .on(SITE_ELEMENTS.ID.eq(TRANSLATIONS_SITE_ELEMENTS.SITE_ELEMENT_ID))
                .where(SITE_ELEMENTS.PAGE.eq(page).and(TRANSLATIONS_SITE_ELEMENTS.LANGUAGE.eq(language)))
                .fetch(record -> new TranslationElement(record.get(SITE_ELEMENTS.TRANSLATION_KEY), language, record.get(TRANSLATIONS_SITE_ELEMENTS.TRANSLATIONRECORD)));

    }
}
