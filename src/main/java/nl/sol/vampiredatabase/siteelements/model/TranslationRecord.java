package nl.sol.vampiredatabase.siteelements.model;

import java.util.UUID;

public record TranslationRecord(UUID elementId, String language, String translation) {
}
