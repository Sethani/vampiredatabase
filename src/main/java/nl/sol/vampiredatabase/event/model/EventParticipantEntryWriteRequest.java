package nl.sol.vampiredatabase.event.model;

import java.util.UUID;

public record EventParticipantEntryWriteRequest(
    UUID participantId, boolean hospitalityGranted, String hospitalityComment) {}
