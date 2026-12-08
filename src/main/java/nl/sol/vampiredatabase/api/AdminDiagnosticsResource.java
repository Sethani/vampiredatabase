package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import nl.sol.vampiredatabase.api.model.SqlDiagnosticsRequest;
import nl.sol.vampiredatabase.api.model.SqlDiagnosticsResponse;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.diagnostics.DiagnosticsSqlConfig;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;
import org.jooq.DSLContext;

@ApplicationScoped
@Path("/api/admin/diagnostics")
@Produces(MediaType.APPLICATION_JSON)
public class AdminDiagnosticsResource {
  private static final Logger LOG = Logger.getLogger(AdminDiagnosticsResource.class);
  private static final Set<String> ALLOWED_START_KEYWORDS =
      Set.of("select", "with", "explain", "values", "show", "insert", "update", "delete");
  private static final Set<String> BLOCKED_KEYWORDS =
      Set.of(
          "merge",
          "alter",
          "drop",
          "create",
          "truncate",
          "grant",
          "revoke",
          "comment",
          "vacuum",
          "analyze",
          "call",
          "do",
          "copy",
          "refresh",
          "reindex",
          "cluster",
          "listen",
          "notify",
          "unlisten",
          "set ",
          "reset ",
          "begin",
          "commit",
          "rollback");

  private final AuthService authService;
  private final JsonWebToken jsonWebToken;
  private final DiagnosticsSqlConfig diagnosticsSqlConfig;
  private final DSLContext dsl;

  public AdminDiagnosticsResource(
      AuthService authService,
      JsonWebToken jsonWebToken,
      DiagnosticsSqlConfig diagnosticsSqlConfig,
      DSLContext dsl) {
    this.authService = authService;
    this.jsonWebToken = jsonWebToken;
    this.diagnosticsSqlConfig = diagnosticsSqlConfig;
    this.dsl = dsl;
  }

  @Authenticated
  @POST
  @Path("/sql")
  @Tag(name = "Admin")
  public Response executeSql(SqlDiagnosticsRequest request) {
    AuthenticatedUser actor = requireAllowedActor();
    ValidatedSql validated = validateSql(request);

    long startedAt = System.nanoTime();
    SqlDiagnosticsResponse payload =
        dsl.connectionResult(connection -> executeValidatedSql(connection, validated, startedAt));

    LOG.warnf(
        "Developer SQL diagnostics executed by %s (%s): type=%s mutating=%s dryRun=%s rows=%d durationMs=%d sql=%s",
        actor.username(),
        actor.id(),
        payload.statementType(),
        payload.mutating(),
        payload.dryRun(),
        payload.rowCount(),
        payload.durationMs(),
        abbreviateSql(validated.sql()));

    return Response.ok(payload).build();
  }

  private AuthenticatedUser requireAllowedActor() {
    if (!diagnosticsSqlConfig.enabled()) {
      throw new ForbiddenException("SQL diagnostics are disabled");
    }

    AuthenticatedUser actor = authService.activeAuthenticatedUser(jsonWebToken);
    if (actor.permissions() == null
        || actor.permissions().stream().noneMatch(diagnosticsSqlConfig.allowedRoles()::contains)) {
      throw new ForbiddenException("You are not allowed to use SQL diagnostics");
    }
    return actor;
  }

  private ValidatedSql validateSql(SqlDiagnosticsRequest request) {
    if (request == null || request.sql() == null || request.sql().isBlank()) {
      throw new BadRequestException("SQL query is required");
    }

    String sql = request.sql().trim();
    if (sql.length() > diagnosticsSqlConfig.maxQueryLength()) {
      throw new BadRequestException("SQL query is too long");
    }
    if (sql.indexOf(';') >= 0) {
      throw new BadRequestException("Only a single SQL statement without semicolons is allowed");
    }

    String normalized = normalizeSql(sql);
    String firstKeyword = firstKeyword(normalized);
    if (!ALLOWED_START_KEYWORDS.contains(firstKeyword)) {
      throw new BadRequestException(
          "Only SELECT, INSERT, UPDATE, and DELETE style SQL statements are allowed");
    }
    for (String blockedKeyword : BLOCKED_KEYWORDS) {
      if (containsKeyword(normalized, blockedKeyword)) {
        throw new BadRequestException("Potentially mutating SQL is not allowed");
      }
    }
    String statementType = statementType(normalized, firstKeyword);
    boolean mutating = isMutating(statementType);
    boolean dryRun = request.dryRun() != null && request.dryRun();
    boolean confirmMutating = request.confirmMutating() != null && request.confirmMutating();
    if (mutating && !confirmMutating) {
      throw new BadRequestException("Mutating SQL requires explicit confirmation");
    }

    return new ValidatedSql(sql, statementType, mutating, dryRun);
  }

  private SqlDiagnosticsResponse readResultSet(ResultSet resultSet, long durationNanos)
      throws java.sql.SQLException {
    ResultSetMetaData metaData = resultSet.getMetaData();
    List<String> columns = new ArrayList<>();
    for (int index = 1; index <= metaData.getColumnCount(); index++) {
      columns.add(metaData.getColumnLabel(index));
    }

    List<Map<String, Object>> rows = new ArrayList<>();
    boolean truncated = false;
    while (resultSet.next()) {
      if (rows.size() >= diagnosticsSqlConfig.maxRows()) {
        truncated = true;
        break;
      }
      LinkedHashMap<String, Object> row = new LinkedHashMap<>();
      for (int index = 1; index <= metaData.getColumnCount(); index++) {
        row.put(columns.get(index - 1), resultSet.getObject(index));
      }
      rows.add(row);
    }

    return new SqlDiagnosticsResponse(
        "select",
        false,
        false,
        columns,
        rows,
        rows.size(),
        truncated,
        Duration.ofNanos(durationNanos).toMillis());
  }

  private String normalizeSql(String sql) {
    String withoutBlockComments = sql.replaceAll("(?s)/\\*.*?\\*/", " ");
    String withoutLineComments = withoutBlockComments.replaceAll("(?m)--.*?$", " ");
    String withoutStrings = withoutLineComments.replaceAll("'(?:''|[^'])*'", " ? ");
    return withoutStrings.replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
  }

  private String firstKeyword(String normalized) {
    int splitAt = normalized.indexOf(' ');
    return splitAt >= 0 ? normalized.substring(0, splitAt) : normalized;
  }

  private int queryTimeoutSeconds(Duration timeout) {
    long seconds = Math.max(1L, timeout.toSeconds());
    return Math.toIntExact(seconds);
  }

  private SqlDiagnosticsResponse executeValidatedSql(
      Connection connection, ValidatedSql validated, long startedAt) throws SQLException {
    boolean transactional = validated.mutating() || validated.dryRun();
    boolean originalAutoCommit = connection.getAutoCommit();

    if (transactional) {
      connection.setAutoCommit(false);
    }

    try (Statement statement = connection.createStatement()) {
      statement.setQueryTimeout(queryTimeoutSeconds(diagnosticsSqlConfig.timeout()));
      statement.setMaxRows(diagnosticsSqlConfig.maxRows() + 1);
      boolean hasResultSet = statement.execute(validated.sql());

      SqlDiagnosticsResponse payload;
      if (hasResultSet) {
        try (ResultSet resultSet = statement.getResultSet()) {
          payload = readResultSet(resultSet, System.nanoTime() - startedAt, validated);
        }
      } else {
        payload =
            new SqlDiagnosticsResponse(
                validated.statementType(),
                validated.mutating(),
                validated.dryRun(),
                List.of(),
                List.of(),
                statement.getUpdateCount(),
                false,
                Duration.ofNanos(System.nanoTime() - startedAt).toMillis());
      }

      if (transactional) {
        if (validated.dryRun()) {
          connection.rollback();
        } else {
          connection.commit();
        }
      }

      return payload;
    } catch (SQLException exception) {
      if (transactional) {
        connection.rollback();
      }
      throw exception;
    } finally {
      if (transactional) {
        connection.setAutoCommit(originalAutoCommit);
      }
    }
  }

  private SqlDiagnosticsResponse readResultSet(
      ResultSet resultSet, long durationNanos, ValidatedSql validated) throws SQLException {
    ResultSetMetaData metaData = resultSet.getMetaData();
    List<String> columns = new ArrayList<>();
    for (int index = 1; index <= metaData.getColumnCount(); index++) {
      columns.add(metaData.getColumnLabel(index));
    }

    List<Map<String, Object>> rows = new ArrayList<>();
    boolean truncated = false;
    while (resultSet.next()) {
      if (rows.size() >= diagnosticsSqlConfig.maxRows()) {
        truncated = true;
        break;
      }
      LinkedHashMap<String, Object> row = new LinkedHashMap<>();
      for (int index = 1; index <= metaData.getColumnCount(); index++) {
        row.put(columns.get(index - 1), resultSet.getObject(index));
      }
      rows.add(row);
    }

    return new SqlDiagnosticsResponse(
        validated.statementType(),
        validated.mutating(),
        validated.dryRun(),
        columns,
        rows,
        rows.size(),
        truncated,
        Duration.ofNanos(durationNanos).toMillis());
  }

  private boolean containsKeyword(String normalized, String keyword) {
    String trimmedKeyword = keyword.trim();
    return java.util.regex.Pattern.compile(
            "\\b" + java.util.regex.Pattern.quote(trimmedKeyword) + "\\b")
        .matcher(normalized)
        .find();
  }

  private String statementType(String normalized, String firstKeyword) {
    if (!"with".equals(firstKeyword)) {
      return firstKeyword;
    }
    if (containsKeyword(normalized, "delete")) {
      return "delete";
    }
    if (containsKeyword(normalized, "update")) {
      return "update";
    }
    if (containsKeyword(normalized, "insert")) {
      return "insert";
    }
    return "select";
  }

  private boolean isMutating(String statementType) {
    return Set.of("insert", "update", "delete").contains(statementType);
  }

  private String abbreviateSql(String sql) {
    String compact = sql.replaceAll("\\s+", " ").trim();
    if (compact.length() <= 240) {
      return compact;
    }
    return compact.substring(0, 237) + "...";
  }

  private record ValidatedSql(String sql, String statementType, boolean mutating, boolean dryRun) {}
}
