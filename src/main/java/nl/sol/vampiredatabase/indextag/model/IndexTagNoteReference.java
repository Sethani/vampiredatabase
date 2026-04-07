package nl.sol.vampiredatabase.indextag.model;

import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;

public record IndexTagNoteReference(UUID id, String value, boolean privacyInd, Edit lastEdit) {}
