package nl.sol.vampiredatabase.siteelements.repository;


import jakarta.enterprise.context.ApplicationScoped;
import nl.sol.vampiredatabase.siteelements.model.SiteElement;
import nl.sol.vampiredatabase.siteelements.model.SiteElementWriteRequest;
import org.jooq.DSLContext;
import org.jooq.Record;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static nl.sol.vampiredatabase.jooq.Tables.SITE_ELEMENTS;

@ApplicationScoped
public class SiteElementRepository {


    public List<SiteElement> findAll(DSLContext dsl) {
        return dsl.select(SITE_ELEMENTS.ID, SITE_ELEMENTS.TRANSLATION_KEY, SITE_ELEMENTS.PAGE, SITE_ELEMENTS.DESCRIPTION)
                .from(SITE_ELEMENTS)
                .orderBy(SITE_ELEMENTS.PAGE.asc(), SITE_ELEMENTS.TRANSLATION_KEY.asc())
                .fetch(this::mapRecord);
    }

    public Optional<SiteElement> findById(DSLContext dsl, UUID id) {
        return dsl.select(SITE_ELEMENTS.ID, SITE_ELEMENTS.TRANSLATION_KEY, SITE_ELEMENTS.PAGE, SITE_ELEMENTS.DESCRIPTION)
                .from(SITE_ELEMENTS)
                .where(SITE_ELEMENTS.ID.eq(id))
                .fetchOptional(this::mapRecord);
    }

    public Optional<SiteElement> findByKeyAndPage(DSLContext dsl, String key, String page) {
        return dsl.select(SITE_ELEMENTS.ID, SITE_ELEMENTS.TRANSLATION_KEY, SITE_ELEMENTS.PAGE, SITE_ELEMENTS.DESCRIPTION)
                .from(SITE_ELEMENTS)
                .where(SITE_ELEMENTS.TRANSLATION_KEY.eq(key).and(SITE_ELEMENTS.PAGE.eq(page)))
                .fetchOptional(this::mapRecord);
    }



    public SiteElement insert(DSLContext dsl, SiteElementWriteRequest request) {
        UUID id = UUID.randomUUID();
        dsl.insertInto(SITE_ELEMENTS)
                .columns(SITE_ELEMENTS.ID, SITE_ELEMENTS.TRANSLATION_KEY, SITE_ELEMENTS.PAGE, SITE_ELEMENTS.DESCRIPTION)
                .values(id, request.translationKey(), request.page(), request.description())
                .execute();
        return findById(dsl, id).orElseThrow();
    }

    public SiteElement update(DSLContext dsl, UUID id, SiteElementWriteRequest request) {
        boolean updated =
                dsl.update(SITE_ELEMENTS)
                        .set(SITE_ELEMENTS.TRANSLATION_KEY, request.translationKey())
                        .set(SITE_ELEMENTS.PAGE, request.page())
                        .set(SITE_ELEMENTS.DESCRIPTION, request.description())
                        .where(SITE_ELEMENTS.ID.eq(id))
                        .execute()
                        == 1;

        if (!updated) {
            return null;
        }

        return findById(dsl, id).orElseThrow();
    }

    public boolean delete(DSLContext dsl, UUID id) {
        return dsl.deleteFrom(SITE_ELEMENTS).where(SITE_ELEMENTS.ID.eq(id)).execute() == 1;
    }

    private SiteElement mapRecord(Record record) {
        return new SiteElement(record.get(SITE_ELEMENTS.ID), record.get(SITE_ELEMENTS.TRANSLATION_KEY), record.get(SITE_ELEMENTS.PAGE), record.get(SITE_ELEMENTS.DESCRIPTION));
    }
}
