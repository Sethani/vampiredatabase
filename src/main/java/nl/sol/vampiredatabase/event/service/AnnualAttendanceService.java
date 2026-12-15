package nl.sol.vampiredatabase.event.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.model.PageResult;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.event.model.AnnualAttendanceOverview;
import nl.sol.vampiredatabase.event.model.EventVersion;
import nl.sol.vampiredatabase.eventparticipant.repository.EventParticipantRepository;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import nl.sol.vampiredatabase.person.service.PersonDisplayNameService;
import org.jooq.DSLContext;

@ApplicationScoped
public class AnnualAttendanceService {
  private final DSLContext dsl;
  private final EventService events;
  private final EventParticipantRepository attendance;
  private final PersonRepository people;
  private final InfoRepository infos;
  private final IndexInfoRepository infoTypes;
  private final PersonDisplayNameService names;
  private final SecurityTagAccessService security;

  public AnnualAttendanceService(
      DSLContext dsl,
      EventService events,
      EventParticipantRepository attendance,
      PersonRepository people,
      InfoRepository infos,
      IndexInfoRepository infoTypes,
      PersonDisplayNameService names,
      SecurityTagAccessService security) {
    this.dsl = dsl;
    this.events = events;
    this.attendance = attendance;
    this.people = people;
    this.infos = infos;
    this.infoTypes = infoTypes;
    this.names = names;
    this.security = security;
  }

  public AnnualAttendanceOverview overview(
      AuthenticatedUser actor,
      UUID domain,
      int year,
      Integer requestedPage,
      Integer requestedSize) {
    return build(actor, domain, year, requestedPage, requestedSize, false);
  }

  public AnnualAttendanceOverview export(AuthenticatedUser actor, UUID domain, int year) {
    return build(actor, domain, year, 0, 100, true);
  }

  private AnnualAttendanceOverview build(
      AuthenticatedUser actor,
      UUID domain,
      int year,
      Integer requestedPage,
      Integer requestedSize,
      boolean export) {
    if (domain == null) throw new IllegalArgumentException("Select a domain");
    if (year < 1 || year > 9998)
      throw new IllegalArgumentException("Year must be between 1 and 9998");
    if (requestedPage != null && requestedPage < 0)
      throw new IllegalArgumentException("Page must be zero or greater");
    if (requestedSize != null && (requestedSize < 1 || requestedSize > 100))
      throw new IllegalArgumentException("Page size must be between 1 and 100");
    int size = requestedSize == null ? 50 : requestedSize;
    LocalDate from = LocalDate.of(year, 1, 1);
    LocalDate until = from.plusYears(1);
    List<EventVersion> visibleEvents =
        events.listVisible(actor).stream()
            .filter(EventVersion::currentInd)
            .filter(e -> domain.equals(e.domainId()) && e.eventDate() != null)
            .filter(e -> !e.eventDate().isBefore(from) && e.eventDate().isBefore(until))
            .sorted(
                Comparator.comparing(EventVersion::eventDate).thenComparing(EventVersion::entityId))
            .toList();
    var columns =
        visibleEvents.stream()
            .map(e -> new AnnualAttendanceOverview.Column(e.entityId(), e.name(), e.eventDate()))
            .toList();
    if (columns.isEmpty())
      return new AnnualAttendanceOverview(
          domain, year, columns, new PageResult<>(List.of(), 0, size, 0, 0));

    Map<UUID, Set<UUID>> attended = new HashMap<>();
    attendance
        .findCurrentByEventIds(
            dsl,
            columns.stream().map(AnnualAttendanceOverview.Column::entityId).toList(),
            actor.id())
        .stream()
        .filter(a -> a.currentInd() && "guest".equals(a.status()))
        .forEach(
            a ->
                attended
                    .computeIfAbsent(a.participantEntityId(), ignored -> new LinkedHashSet<>())
                    .add(a.eventEntityId()));

    Set<UUID> grants = people.findGrantedSecurityTags(dsl, actor.id());
    Map<UUID, PersonVersion> visiblePeople = new LinkedHashMap<>();
    people.findAllCurrent(dsl, actor.id()).stream()
        .filter(p -> attended.containsKey(p.entityId()))
        .filter(
            p ->
                security.canAccess(
                    actor, p.lastEdit().userId(), p.indexDataSecurityId(), p.privacyInd(), grants))
        .forEach(p -> visiblePeople.put(p.entityId(), p));
    // PersonService's explicit own-person read exception also applies here.
    if (actor.personEntityId() != null && attended.containsKey(actor.personEntityId())) {
      people
          .findCurrentByEntityIdAnyAccess(dsl, actor.personEntityId())
          .ifPresent(p -> visiblePeople.put(p.entityId(), p));
    }
    Map<UUID, IndexInfo> types =
        infoTypes.findAll(dsl).stream()
            .collect(Collectors.toMap(IndexInfo::id, Function.identity()));
    Set<UUID> infoGrants = infos.findGrantedSecurityTags(dsl, actor.id());
    Map<UUID, List<InfoVersion>> visibleNames =
        infos.findAllCurrent(dsl, actor.id()).stream()
            .filter(i -> visiblePeople.containsKey(i.personId()))
            .filter(
                i ->
                    security.canAccess(
                        actor,
                        i.lastEdit().userId(),
                        i.indexDataSecurityId(),
                        i.privacyInd(),
                        infoGrants))
            .collect(Collectors.groupingBy(InfoVersion::personId));
    List<AnnualAttendanceOverview.PersonRow> rows =
        visiblePeople.keySet().stream()
            .map(
                id ->
                    new AnnualAttendanceOverview.PersonRow(
                        id,
                        names.displayName(visibleNames.getOrDefault(id, List.of()), types),
                        attended.get(id).size(),
                        columns.stream()
                            .map(AnnualAttendanceOverview.Column::entityId)
                            .filter(attended.get(id)::contains)
                            .toList()))
            .sorted(
                Comparator.comparingInt(AnnualAttendanceOverview.PersonRow::total)
                    .reversed()
                    .thenComparing(
                        AnnualAttendanceOverview.PersonRow::displayName,
                        String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(AnnualAttendanceOverview.PersonRow::entityId))
            .toList();
    if (export) {
      return new AnnualAttendanceOverview(
          domain,
          year,
          columns,
          new PageResult<>(rows, 0, Math.max(1, rows.size()), rows.size(), rows.isEmpty() ? 0 : 1));
    }
    int pages = (int) ((rows.size() + (long) size - 1) / size);
    int page = Math.min(requestedPage == null ? 0 : requestedPage, Math.max(0, pages - 1));
    int start = page * size;
    return new AnnualAttendanceOverview(
        domain,
        year,
        columns,
        new PageResult<>(
            rows.subList(start, Math.min(start + size, rows.size())),
            page,
            size,
            rows.size(),
            pages));
  }
}
