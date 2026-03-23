package nl.sol.vampiredatabase.searchlayout.model;

import java.util.List;
import java.util.UUID;

public record PersonSearchLayout(
    UUID id,
    String name,
    boolean defaultLayout,
    List<UUID> infoIndexIds,
    List<UUID> tagCategoryIds,
    PersonSearchLayoutSort sort) {}
