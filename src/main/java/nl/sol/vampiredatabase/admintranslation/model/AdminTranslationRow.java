package nl.sol.vampiredatabase.admintranslation.model;

import java.util.Map;

public record AdminTranslationRow(
    String sourceType,
    String sourceId,
    String systemName,
    String page,
    Map<String, String> translations) {}
