package nl.sol.vampiredatabase.api.model;

import java.util.List;
import java.util.Map;

public record SqlDiagnosticsResponse(
    List<String> columns,
    List<Map<String, Object>> rows,
    int rowCount,
    boolean truncated,
    long durationMs) {}
