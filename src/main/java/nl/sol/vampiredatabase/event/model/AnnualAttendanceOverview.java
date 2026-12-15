package nl.sol.vampiredatabase.event.model;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.common.model.PageResult;

public record AnnualAttendanceOverview(
    UUID domainId, int year, List<Column> events, PageResult<PersonRow> people) {

  public record Column(UUID entityId, String name, LocalDate eventDate) {}

  public record PersonRow(
      UUID entityId, String displayName, int total, List<UUID> attendedEventIds) {}
}
