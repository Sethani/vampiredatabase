package nl.sol.vampiredatabase.event.model;

import jakarta.validation.constraints.NotNull;

public record EventAttendanceWriteRequest(
    @NotNull Boolean attending, boolean hospitalityGranted, String hospitalityComment) {}
