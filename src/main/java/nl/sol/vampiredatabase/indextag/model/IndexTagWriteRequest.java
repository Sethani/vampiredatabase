package nl.sol.vampiredatabase.indextag.model;

import java.util.UUID;

public record IndexTagWriteRequest(
    String name,
    String badgeFilename,
    UUID parentTagId,
    UUID relatedIndexTagId,
    UUID relatedCategoryId,
    UUID categoryId,
    UUID indexDataSecurityId,
    short rankPoints) {}
