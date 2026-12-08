package nl.sol.vampiredatabase.person.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class PersonReferenceService {
  private static final int DEFAULT_LIMIT = 20;
  private static final int MAX_LIMIT = 500;

  private final DSLContext dsl;
  private final PersonRepository personRepository;
  private final InfoRepository infoRepository;
  private final IndexInfoRepository indexInfoRepository;
  private final PersonDisplayNameService personDisplayNameService;

  public PersonReferenceService(
      DSLContext dsl,
      PersonRepository personRepository,
      InfoRepository infoRepository,
      IndexInfoRepository indexInfoRepository,
      PersonDisplayNameService personDisplayNameService) {
    this.dsl = dsl;
    this.personRepository = personRepository;
    this.infoRepository = infoRepository;
    this.indexInfoRepository = indexInfoRepository;
    this.personDisplayNameService = personDisplayNameService;
  }

  public List<ReferenceOption> searchVisible(AuthenticatedUser actor, String query, Integer limit) {
    int cappedLimit = Math.max(1, Math.min(limit == null ? DEFAULT_LIMIT : limit, MAX_LIMIT));
    String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    List<String> tokens =
        normalizedQuery.isBlank() ? List.of() : List.of(normalizedQuery.split("\\s+"));

    Map<UUID, List<InfoVersion>> infosByPersonId =
        infoRepository.findAllCurrent(dsl, actor.id()).stream()
            .collect(Collectors.groupingBy(InfoVersion::personId));
    Map<UUID, nl.sol.vampiredatabase.indexinfo.model.IndexInfo> indexInfoById =
        indexInfoRepository.findAll(dsl).stream()
            .collect(
                Collectors.toMap(
                    nl.sol.vampiredatabase.indexinfo.model.IndexInfo::id, Function.identity()));

    List<PersonVersion> visiblePeople =
        new ArrayList<>(personRepository.findAllCurrent(dsl, actor.id()));
    if (actor.personEntityId() != null
        && visiblePeople.stream()
            .noneMatch(person -> actor.personEntityId().equals(person.entityId()))) {
      personRepository
          .findCurrentByEntityIdAnyAccess(dsl, actor.personEntityId())
          .ifPresent(visiblePeople::add);
    }

    return visiblePeople.stream()
        .map(
            person ->
                toReference(
                    person,
                    infosByPersonId.getOrDefault(person.entityId(), Collections.emptyList()),
                    indexInfoById))
        .filter(
            option ->
                tokens.stream()
                    .allMatch(
                        token -> option.getDisplayName().toLowerCase(Locale.ROOT).contains(token)))
        .sorted(
            java.util.Comparator.comparing(
                    ReferenceOption::getDisplayName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(ReferenceOption::getId))
        .limit(cappedLimit)
        .toList();
  }

  private ReferenceOption toReference(
      PersonVersion person,
      List<InfoVersion> infos,
      Map<UUID, nl.sol.vampiredatabase.indexinfo.model.IndexInfo> indexInfoById) {
    return new ReferenceOption()
        .id(person.entityId())
        .displayName(personDisplayNameService.displayName(infos, indexInfoById));
  }
}
