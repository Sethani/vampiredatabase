package nl.sol.vampiredatabase.indextag.model;

import java.util.UUID;

public record IndexTagWriteRequest(
    String name,
    UUID parentTagId,
    UUID relatedIndexTagId,
    UUID relatedCategoryId,
    UUID categoryId,
    UUID indexDataSecurityId,
    short rankPoints) {}
