package nl.sol.vampiredatabase.api.model;

public record AdminPasswordResetRequest(
    String password, Boolean generatePassword, Boolean revokeSessions) {}
