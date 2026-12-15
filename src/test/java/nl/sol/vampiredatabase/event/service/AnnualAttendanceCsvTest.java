package nl.sol.vampiredatabase.event.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringWriter;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.common.model.PageResult;
import nl.sol.vampiredatabase.event.model.AnnualAttendanceOverview;
import org.junit.jupiter.api.Test;

class AnnualAttendanceCsvTest {
  @Test
  void csvEscapesQuotedUnicodeAndMultilineValuesAndNeutralizesSpreadsheetFormulas()
      throws Exception {
    UUID event = UUID.randomUUID();
    UUID person = UUID.randomUUID();
    for (String name :
        List.of("=HYPERLINK(\"unsafe\")", "+formula", "-formula", "@formula", "\t=formula")) {
      var report =
          new AnnualAttendanceOverview(
              UUID.randomUUID(),
              2026,
              List.of(
                  new AnnualAttendanceOverview.Column(
                      event, "Réunion, \"Winter\"\nCourt", LocalDate.of(2026, 12, 31))),
              new PageResult<>(
                  List.of(new AnnualAttendanceOverview.PersonRow(person, name, 1, List.of(event))),
                  0,
                  50,
                  1,
                  1));
      var writer = new StringWriter();
      AnnualAttendanceCsv.write(report, writer);
      String csv = writer.toString();
      assertTrue(csv.startsWith("\ufeff\"Person ID\""));
      assertTrue(csv.contains("Réunion, \"\"Winter\"\"\nCourt"));
      assertTrue(csv.contains("\"'" + name.replace("\"", "\"\"") + "\""));
      assertTrue(csv.endsWith("\"1\",\"X\"\r\n"));
    }
  }
}
