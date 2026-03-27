package nl.sol.vampiredatabase.api.model;

import java.util.List;
import java.util.UUID;

public record AdminReorderRequest(List<UUID> ids) {}
