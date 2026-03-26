package nl.sol.vampiredatabase.indexcategory.model;

import java.util.UUID;

public record IndexCategoryWriteRequest(
    String name, UUID indexDataSecurityId, boolean menu, Integer viewOrder) {}
