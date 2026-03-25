package nl.sol.vampiredatabase.siteelements.model;

import java.util.UUID;

public record MissingTranslationRow(
        UUID id,
        String translationKey,
        String page,
        String language
) {}
