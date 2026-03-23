package nl.sol.vampiredatabase.searchlayout.model;

import java.util.UUID;

public record PersonSearchLayoutSort(
    String direction, String personField, UUID infoIndexId, UUID tagCategoryId) {}
