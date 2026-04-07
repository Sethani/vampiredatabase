package nl.sol.vampiredatabase.api.model;

public record SqlDiagnosticsRequest(String sql, Boolean dryRun, Boolean confirmMutating) {}
