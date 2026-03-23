package nl.sol.vampiredatabase.indextag.model;

import java.util.UUID;

public record EditableTagDefinitionReference(
    UUID id,
    String displayName,
    UUID parentTagId,
    UUID relatedIndexTagId,
    UUID relatedCategoryId,
    UUID categoryId) {}
