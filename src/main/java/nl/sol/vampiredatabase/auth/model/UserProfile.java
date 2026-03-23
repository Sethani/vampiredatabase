package nl.sol.vampiredatabase.auth.model;

import java.util.UUID;

public record UserProfile(
    UUID id,
    String username,
    String displayName,
    String email,
    String languageId,
    UUID personEntityId,
    String escapeWebsite,
    String stylesheet,
    boolean active) {}
