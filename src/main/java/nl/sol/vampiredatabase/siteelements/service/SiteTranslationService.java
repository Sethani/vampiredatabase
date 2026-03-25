package nl.sol.vampiredatabase.siteelements.service;

import jakarta.annotation.Nonnull;
import jakarta.enterprise.context.ApplicationScoped;
import nl.sol.vampiredatabase.generated.model.MissingTranslationResponse;
import nl.sol.vampiredatabase.generated.model.SiteElementTranslationResponse;
import nl.sol.vampiredatabase.generated.model.Translation;
import nl.sol.vampiredatabase.indexlanguage.repository.IndexLanguageRepository;
import nl.sol.vampiredatabase.siteelements.model.SiteElement;
import nl.sol.vampiredatabase.siteelements.model.TranslationRecord;
import nl.sol.vampiredatabase.siteelements.repository.SiteElementRepository;
import nl.sol.vampiredatabase.siteelements.repository.TranslationReportRepository;
import nl.sol.vampiredatabase.siteelements.repository.TranslationSiteElementRepository;
import org.jooq.DSLContext;

import java.util.*;

@ApplicationScoped
public class SiteTranslationService {

    private final DSLContext dsl;
    private final SiteElementRepository repository;
    private final TranslationSiteElementRepository translationRepository;
    private final TranslationReportRepository translationReportRepository;

    public SiteTranslationService(DSLContext dsl, SiteElementRepository repository, TranslationSiteElementRepository translationRepository, IndexLanguageRepository languageRepository, TranslationReportRepository translationReportRepository) {
        this.dsl = dsl;
        this.repository = repository;
        this.translationRepository = translationRepository;
        this.translationReportRepository = translationReportRepository;
    }

    public Optional<SiteElement> getSiteElement(@Nonnull String translationKey, @Nonnull String page) {
        return repository.findByKeyAndPage(dsl, translationKey, page);
    }

    public Optional<TranslationRecord> getTranslation(@Nonnull UUID id, @Nonnull String language) {
        return translationRepository.findByIdAndLanguage(dsl, id, language);
    }

    public SiteElementTranslationResponse getTranslation(@Nonnull String translationKey, @Nonnull String page, @Nonnull String language) {

        var translation = getSiteElement(translationKey, page)
                .flatMap(element ->
                        getTranslation(element.id(), language)
                                .or(() ->
                                        !"EN".equalsIgnoreCase(language)
                                                ? getTranslation(element.id(), "EN")
                                                : Optional.empty()
                                )
                )
                .map(TranslationRecord::translation)
                .orElse(translationKey);

        return new SiteElementTranslationResponse(translationKey, language, translation);
    }

    public Optional<Translation> translate(Translation translation) {
        var element = repository.findByKeyAndPage(dsl, translation.getTranslationKey(), translation.getPage());
        if(element.isEmpty())
            return Optional.empty();

        var record = new TranslationRecord(element.get().id(), translation.getLanguage(), translation.getTranslation());
        var id = element.get().id();
        var current = translationRepository.findByIdAndLanguage(dsl, id, translation.getLanguage());

        var result = current.isPresent() ? translationRepository.update(dsl, record) : translationRepository.insert(dsl, record);

        var returnResult = new Translation();
        returnResult.setTranslationKey(translation.getTranslationKey());
        returnResult.setPage(translation.getPage());
        returnResult.setLanguage(result.language());
        returnResult.setTranslation(result.translation());

        return Optional.of(returnResult);

    }

    public List<MissingTranslationResponse> getMissingTranslations() {
        Map<UUID, MissingTranslationResponse> grouped = new LinkedHashMap<>();

        for (var row : translationReportRepository.findMissingTranslations(dsl)) {
            var response = grouped.computeIfAbsent(row.id(), id ->
                    new MissingTranslationResponse()
                            .id(id)
                            .translationKey(row.translationKey())
                            .page(row.page())
                            .languages(new ArrayList<>())
            );

            response.addLanguagesItem(row.language());
        }

        return new ArrayList<>(grouped.values());
    }

    public List<SiteElementTranslationResponse> getTranslationsForPage(String page, String language) {
        return translationReportRepository.findAllOfPage(dsl, page, language).stream().map(element -> new SiteElementTranslationResponse(element.translationKey(), element.language(), element.translation())).toList();
    }
}
