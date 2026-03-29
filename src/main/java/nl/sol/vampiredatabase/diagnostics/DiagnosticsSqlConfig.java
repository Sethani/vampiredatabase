package nl.sol.vampiredatabase.diagnostics;

import io.smallrye.config.ConfigMapping;
import java.time.Duration;
import java.util.List;

@ConfigMapping(prefix = "app.diagnostics.sql")
public interface DiagnosticsSqlConfig {

  boolean enabled();

  int maxRows();

  int maxQueryLength();

  Duration timeout();

  List<String> allowedRoles();
}
