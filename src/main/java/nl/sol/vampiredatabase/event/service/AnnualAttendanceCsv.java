package nl.sol.vampiredatabase.event.service;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import nl.sol.vampiredatabase.event.model.AnnualAttendanceOverview;

public final class AnnualAttendanceCsv {
  private AnnualAttendanceCsv() {}

  public static void write(AnnualAttendanceOverview report, Writer writer) throws IOException {
    writer.write('\ufeff');
    List<String> header = new ArrayList<>(List.of("Person ID", "Person", "Total"));
    for (var event : report.events()) {
      header.add(
          event.eventDate()
              + " · "
              + (event.name() == null ? "Event" : event.name())
              + " ["
              + event.entityId()
              + "]");
    }
    row(writer, header);
    for (var person : report.people().content()) {
      List<String> values =
          new ArrayList<>(
              List.of(
                  person.entityId().toString(),
                  person.displayName(),
                  String.valueOf(person.total())));
      var attended = new HashSet<>(person.attendedEventIds());
      for (var event : report.events()) values.add(attended.contains(event.entityId()) ? "X" : "");
      row(writer, values);
    }
    writer.flush();
  }

  private static void row(Writer writer, List<String> values) throws IOException {
    for (int i = 0; i < values.size(); i++) {
      if (i > 0) writer.write(',');
      String value = values.get(i);
      String stripped = value.stripLeading();
      if (!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0) value = "'" + value;
      writer.write('"');
      writer.write(value.replace("\"", "\"\""));
      writer.write('"');
    }
    writer.write("\r\n");
  }
}
