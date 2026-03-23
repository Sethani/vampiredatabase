package nl.sol.vampiredatabase.auth.model;

import java.util.UUID;

public record UserUpsertCommand(
    String username,
    String passwordHash,
    String displayName,
    String email,
    String languageId,
    UUID personEntityId,
    String escapeWebsite,
    String stylesheet,
    boolean active) {}
