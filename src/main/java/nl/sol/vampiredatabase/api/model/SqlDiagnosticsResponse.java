package nl.sol.vampiredatabase.api.model;

import java.util.List;
import java.util.Map;

public record SqlDiagnosticsResponse(
    String statementType,
    boolean mutating,
    boolean dryRun,
    List<String> columns,
    List<Map<String, Object>> rows,
    int rowCount,
    boolean truncated,
    long durationMs) {}
