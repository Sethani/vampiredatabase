package nl.sol.vampiredatabase.indextag.model;

import java.util.UUID;

public record IndexTagDefinition(
    UUID id,
    String name,
    UUID parentTagId,
    UUID relatedIndexTagId,
    UUID relatedCategoryId,
    UUID categoryId,
    UUID indexDataSecurityId,
    short rankPoints,
    int viewOrder) {}
