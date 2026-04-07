package nl.sol.vampiredatabase.event.model;

import java.util.List;

public record EventParticipantsWriteRequest(List<EventParticipantEntryWriteRequest> participants) {}
