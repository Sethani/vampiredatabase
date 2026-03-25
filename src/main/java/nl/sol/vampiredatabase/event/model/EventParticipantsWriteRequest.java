package nl.sol.vampiredatabase.event.model;

import java.util.List;
import java.util.UUID;

public record EventParticipantsWriteRequest(List<UUID> participantIds) {}
