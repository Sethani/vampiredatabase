package nl.sol.vampiredatabase.admintranslation.model;

import java.util.Map;

public record AdminTranslationUpdate(
    String sourceType, String sourceId, Map<String, String> translations) {}
