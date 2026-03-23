package nl.sol.vampiredatabase.indextag.model;

import java.util.List;
import java.util.UUID;

public record IndexTagDetails(UUID id, String displayName, List<IndexTagNoteReference> notes) {}
