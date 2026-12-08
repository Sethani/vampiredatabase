package nl.sol.vampiredatabase.person.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;
import nl.sol.vampiredatabase.generated.model.InfoFilter;
import nl.sol.vampiredatabase.generated.model.PageResponsePersonSearchResult;
import nl.sol.vampiredatabase.generated.model.PersonRelation;
import nl.sol.vampiredatabase.generated.model.PersonSearchFilters;
import nl.sol.vampiredatabase.generated.model.PersonSearchProjection;
import nl.sol.vampiredatabase.generated.model.PersonSearchRequest;
import nl.sol.vampiredatabase.generated.model.PersonSearchResult;
import nl.sol.vampiredatabase.generated.model.PersonSort;
import nl.sol.vampiredatabase.generated.model.SearchInfo;
import nl.sol.vampiredatabase.generated.model.SearchTag;
import nl.sol.vampiredatabase.generated.model.SortDirection;
import nl.sol.vampiredatabase.generated.model.TagFilter;
import nl.sol.vampiredatabase.generated.model.TagTarget;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import nl.sol.vampiredatabase.indextag.model.IndexTagDefinition;
import nl.sol.vampiredatabase.indextag.model.IndexTagReference;
import nl.sol.vampiredatabase.indextag.repository.IndexTagRepository;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import nl.sol.vampiredatabase.point.model.PersonPointsSnapshot;
import nl.sol.vampiredatabase.point.service.PointsService;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.repository.TagRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class PersonSearchService {

  private final DSLContext dsl;
  private final PersonRepository personRepository;
  private final InfoRepository infoRepository;
  private final IndexInfoRepository indexInfoRepository;
  private final TagRepository tagRepository;
  private final IndexTagRepository indexTagRepository;
  private final SecurityTagAccessService securityTagAccessService;
  private final PersonDisplayNameService personDisplayNameService;
  private final PointsService pointsService;

  public PersonSearchService(
      DSLContext dsl,
      PersonRepository personRepository,
      InfoRepository infoRepository,
      IndexInfoRepository indexInfoRepository,
      TagRepository tagRepository,
      IndexTagRepository indexTagRepository,
      SecurityTagAccessService securityTagAccessService,
      PersonDisplayNameService personDisplayNameService,
      PointsService pointsService) {
    this.dsl = dsl;
    this.personRepository = personRepository;
    this.infoRepository = infoRepository;
    this.indexInfoRepository = indexInfoRepository;
    this.tagRepository = tagRepository;
    this.indexTagRepository = indexTagRepository;
    this.securityTagAccessService = securityTagAccessService;
    this.personDisplayNameService = personDisplayNameService;
    this.pointsService = pointsService;
  }

  public PageResponsePersonSearchResult search(
      AuthenticatedUser actor, PersonSearchRequest request) {
    PersonSearchRequest effectiveRequest = request == null ? new PersonSearchRequest() : request;
    PersonSearchFilters filters =
        effectiveRequest.getFilters() == null
            ? new PersonSearchFilters()
            : effectiveRequest.getFilters();
    PersonSearchProjection projection =
        effectiveRequest.getProjection() == null
            ? new PersonSearchProjection()
            : effectiveRequest.getProjection();
    int page = effectiveRequest.getPage() == null ? 0 : effectiveRequest.getPage();
    int size = effectiveRequest.getSize() == null ? 20 : effectiveRequest.getSize();
    if (page < 0) {
      throw new BadRequestException("Page must be 0 or greater");
    }
    if (size < 1 || size > 100) {
      throw new BadRequestException("Size must be between 1 and 100");
    }

    Set<UUID> grantedTags = personRepository.findGrantedSecurityTags(dsl, actor.id());
    List<PersonVersion> persons =
        includeOwnPerson(
            filterAccessible(personRepository.findAllCurrent(dsl, actor.id()), actor, grantedTags),
            actor);
    List<InfoVersion> infos =
        filterAccessible(infoRepository.findAllCurrent(dsl, actor.id()), actor, grantedTags);
    List<TagVersion> tags =
        filterAccessible(tagRepository.findAllCurrent(dsl, actor.id()), actor, grantedTags);

    Map<UUID, PersonVersion> personById =
        persons.stream().collect(Collectors.toMap(PersonVersion::entityId, Function.identity()));
    Map<UUID, List<InfoVersion>> infosByPerson = groupInfosByPerson(infos);
    Map<UUID, List<TagVersion>> tagsByPerson = groupTagsByPerson(tags);
    Map<UUID, IndexInfo> indexInfoById =
        indexInfoRepository.findAll(dsl).stream()
            .collect(Collectors.toMap(IndexInfo::id, Function.identity()));
    UUID pointsIndexId = resolveVisiblePointsIndexId(actor, grantedTags, indexInfoById);
    Map<UUID, TagVersion> tagById =
        tags.stream()
            .collect(
                Collectors.toMap(TagVersion::entityId, Function.identity(), (left, right) -> left));
    Map<UUID, IndexTagDefinition> indexTagById =
        indexTagRepository.findAll(dsl).stream()
            .collect(Collectors.toMap(IndexTagDefinition::id, Function.identity()));
    Map<UUID, ResolvedTag> resolvedTagById = buildResolvedTags(tags, tagById, indexTagById);
    Map<UUID, Set<UUID>> connectedPeople = buildConnectedPeople(tags, resolvedTagById);
    Map<String, String> indexTagNameCache = new HashMap<>();

    List<SearchCandidate> candidates =
        persons.stream()
            .map(
                person ->
                    new SearchCandidate(
                        person,
                        infosByPerson.getOrDefault(person.entityId(), List.of()),
                        tagsByPerson.getOrDefault(person.entityId(), List.of()),
                        pointsSnapshot(pointsIndexId, person.entityId())))
            .filter(
                candidate ->
                    matches(
                        candidate,
                        filters,
                        infosByPerson,
                        connectedPeople,
                        resolvedTagById,
                        pointsIndexId))
            .sorted(
                candidateComparator(
                    effectiveRequest.getSort(),
                    resolvedTagById,
                    indexTagNameCache,
                    infosByPerson,
                    indexInfoById,
                    pointsIndexId))
            .toList();

    int totalElements = candidates.size();
    int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
    int fromIndex = Math.min(page * size, totalElements);
    int toIndex = Math.min(fromIndex + size, totalElements);

    List<PersonSearchResult> content =
        candidates.subList(fromIndex, toIndex).stream()
            .map(
                candidate ->
                    toResult(
                        candidate,
                        projection,
                        resolvedTagById,
                        indexTagNameCache,
                        actor.languageId(),
                        infosByPerson,
                        indexInfoById,
                        pointsIndexId))
            .toList();

    return new PageResponsePersonSearchResult()
        .content(content)
        .page(page)
        .size(size)
        .totalElements(totalElements)
        .totalPages(totalPages);
  }

  private Map<UUID, List<InfoVersion>> groupInfosByPerson(List<InfoVersion> infos) {
    return infos.stream()
        .collect(
            Collectors.groupingBy(InfoVersion::personId, LinkedHashMap::new, Collectors.toList()));
  }

  private Map<UUID, List<TagVersion>> groupTagsByPerson(List<TagVersion> tags) {
    return tags.stream()
        .collect(
            Collectors.groupingBy(TagVersion::personId, LinkedHashMap::new, Collectors.toList()));
  }

  private Map<UUID, ResolvedTag> buildResolvedTags(
      List<TagVersion> tags,
      Map<UUID, TagVersion> tagById,
      Map<UUID, IndexTagDefinition> indexTagById) {
    Map<UUID, ResolvedTag> resolved = new HashMap<>();
    for (TagVersion tag : tags) {
      IndexTagDefinition directIndex = indexTagById.get(tag.indexId());
      TagVersion relatedTag = tag.relatedTagId() == null ? null : tagById.get(tag.relatedTagId());
      UUID relatedIndexId = tag.relatedIndexTagId();
      if (relatedIndexId == null && relatedTag != null) {
        relatedIndexId = relatedTag.indexId();
      }
      IndexTagDefinition relatedIndex =
          relatedIndexId == null ? null : indexTagById.get(relatedIndexId);
      UUID relatedPersonId = relatedTag == null ? null : relatedTag.personId();

      resolved.put(
          tag.entityId(),
          new ResolvedTag(
              tag,
              directIndex == null ? null : directIndex.categoryId(),
              relatedIndexId,
              relatedIndex == null ? null : relatedIndex.categoryId(),
              relatedPersonId));
    }
    return resolved;
  }

  private Map<UUID, Set<UUID>> buildConnectedPeople(
      List<TagVersion> tags, Map<UUID, ResolvedTag> resolvedTagById) {
    Map<UUID, Set<UUID>> connected = new HashMap<>();
    for (TagVersion tag : tags) {
      ResolvedTag resolvedTag = resolvedTagById.get(tag.entityId());
      if (resolvedTag == null || resolvedTag.relatedPersonId() == null) {
        continue;
      }
      if (Objects.equals(tag.personId(), resolvedTag.relatedPersonId())) {
        continue;
      }

      connected
          .computeIfAbsent(tag.personId(), ignored -> new java.util.LinkedHashSet<>())
          .add(resolvedTag.relatedPersonId());
      connected
          .computeIfAbsent(
              resolvedTag.relatedPersonId(), ignored -> new java.util.LinkedHashSet<>())
          .add(tag.personId());
    }
    return connected;
  }

  private boolean matches(
      SearchCandidate candidate,
      PersonSearchFilters filters,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, Set<UUID>> connectedPeople,
      Map<UUID, ResolvedTag> resolvedTagById,
      UUID pointsIndexId) {
    if (filters.getId() != null && !filters.getId().equals(candidate.person().entityId())) {
      return false;
    }
    if (!matchesInfoFilters(candidate, filters.getInfos(), pointsIndexId)) {
      return false;
    }
    if (!matchesAnyData(
        candidate.person().entityId(), filters.getAnyData(), infosByPerson, connectedPeople)) {
      return false;
    }
    return matchesTagFilters(candidate.ownTags(), filters.getTags(), resolvedTagById);
  }

  private boolean matchesInfoFilters(
      SearchCandidate candidate, List<InfoFilter> filters, UUID pointsIndexId) {
    if (filters == null || filters.isEmpty()) {
      return true;
    }

    for (InfoFilter filter : filters) {
      boolean matched;
      if (pointsIndexId != null && Objects.equals(filter.getIndexId(), pointsIndexId)) {
        matched = matchesPointsFilter(candidate.points(), filter.getValue());
      } else {
        matched =
            candidate.ownInfos().stream()
                .anyMatch(
                    info ->
                        Objects.equals(filter.getIndexId(), info.indexId())
                            && containsIgnoreCase(info.value(), filter.getValue()));
      }
      boolean negated = Boolean.TRUE.equals(filter.getNegated());
      if ((!negated && !matched) || (negated && matched)) {
        return false;
      }
    }
    return true;
  }

  private boolean matchesAnyData(
      UUID personId,
      String anyData,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, Set<UUID>> connectedPeople) {
    List<String> tokens = tokenize(anyData);
    if (tokens.isEmpty()) {
      return true;
    }

    return tokens.stream()
        .allMatch(
            token ->
                containsInInfos(infosByPerson.getOrDefault(personId, List.of()), token)
                    || connectedPeople.getOrDefault(personId, Set.of()).stream()
                        .anyMatch(
                            relatedPersonId ->
                                containsInInfos(
                                    infosByPerson.getOrDefault(relatedPersonId, List.of()),
                                    token)));
  }

  private boolean containsInInfos(Collection<InfoVersion> infos, String needle) {
    return infos.stream()
        .map(InfoVersion::value)
        .filter(Objects::nonNull)
        .map(this::normalize)
        .anyMatch(value -> value.contains(needle));
  }

  private boolean matchesTagFilters(
      List<TagVersion> tags, List<TagFilter> filters, Map<UUID, ResolvedTag> resolvedTagById) {
    if (filters == null || filters.isEmpty()) {
      return true;
    }

    for (TagFilter filter : filters) {
      boolean matched =
          tags.stream()
              .map(tag -> resolvedTagById.get(tag.entityId()))
              .filter(Objects::nonNull)
              .anyMatch(resolved -> matchesTagFilter(resolved, filter));
      boolean negated = Boolean.TRUE.equals(filter.getNegated());
      if ((!negated && !matched) || (negated && matched)) {
        return false;
      }
    }
    return true;
  }

  private boolean matchesTagFilter(ResolvedTag resolved, TagFilter filter) {
    if (filter.getIndexId() == null
        && filter.getCategoryId() == null
        && filter.getRelatedTagId() == null
        && filter.getRelatedIndexTagId() == null
        && filter.getRelatedPersonId() == null) {
      return false;
    }

    if (filter.getIndexId() != null
        && !Objects.equals(filter.getIndexId(), resolved.tag().indexId())
        && !Objects.equals(filter.getIndexId(), resolved.relatedIndexId())) {
      return false;
    }

    if (filter.getCategoryId() != null
        && !Objects.equals(filter.getCategoryId(), resolved.directCategoryId())
        && !Objects.equals(filter.getCategoryId(), resolved.relatedCategoryId())) {
      return false;
    }

    if (filter.getRelatedTagId() != null
        && !Objects.equals(filter.getRelatedTagId(), resolved.tag().relatedTagId())) {
      return false;
    }

    if (filter.getRelatedIndexTagId() != null
        && !Objects.equals(filter.getRelatedIndexTagId(), resolved.relatedIndexId())) {
      return false;
    }

    return filter.getRelatedPersonId() == null
        || Objects.equals(filter.getRelatedPersonId(), resolved.relatedPersonId());
  }

  private Comparator<SearchCandidate> candidateComparator(
      List<PersonSort> sorts,
      Map<UUID, ResolvedTag> resolvedTagById,
      Map<String, String> indexTagNameCache,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, IndexInfo> indexInfoById,
      UUID pointsIndexId) {
    List<PersonSort> effectiveSorts =
        (sorts == null || sorts.isEmpty())
            ? List.of(new PersonSort().personField(PersonSort.PersonFieldEnum.ID))
            : sorts;

    Comparator<SearchCandidate> comparator =
        Comparator.comparing(candidate -> candidate.person().entityId());
    boolean first = true;
    for (PersonSort sort : effectiveSorts) {
      Comparator<SearchCandidate> next =
          comparatorFor(
              sort,
              resolvedTagById,
              indexTagNameCache,
              infosByPerson,
              indexInfoById,
              pointsIndexId);
      comparator = first ? next : comparator.thenComparing(next);
      first = false;
    }
    return comparator;
  }

  private Comparator<SearchCandidate> comparatorFor(
      PersonSort sort,
      Map<UUID, ResolvedTag> resolvedTagById,
      Map<String, String> indexTagNameCache,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, IndexInfo> indexInfoById,
      UUID pointsIndexId) {
    int targetCount = 0;
    if (sort.getPersonField() != null) {
      targetCount++;
    }
    if (sort.getInfoIndexId() != null) {
      targetCount++;
    }
    if (sort.getTagCategoryId() != null) {
      targetCount++;
    }
    if (targetCount != 1) {
      throw new BadRequestException("Each sort rule must target exactly one field");
    }

    Comparator<SearchCandidate> comparator;
    if (sort.getPersonField() != null) {
      comparator =
          Comparator.comparing(
              candidate -> candidate.person().entityId(), Comparator.nullsLast(UUID::compareTo));
    } else if (sort.getInfoIndexId() != null) {
      if (pointsIndexId != null && Objects.equals(sort.getInfoIndexId(), pointsIndexId)) {
        comparator =
            Comparator.comparing(
                SearchCandidate::pointsTotal, Comparator.nullsLast(BigDecimal::compareTo));
      } else {
        comparator =
            Comparator.comparing(
                candidate -> normalizeNull(infoSortValue(candidate, sort.getInfoIndexId())),
                Comparator.nullsLast(String::compareTo));
      }
    } else {
      comparator =
          Comparator.comparing(
              candidate ->
                  normalizeNull(
                      tagSortValue(
                          candidate,
                          sort.getTagCategoryId(),
                          resolvedTagById,
                          indexTagNameCache,
                          infosByPerson,
                          indexInfoById)),
              Comparator.nullsLast(String::compareTo));
    }

    return sort.getDirection() == SortDirection.DESC ? comparator.reversed() : comparator;
  }

  private String infoSortValue(SearchCandidate candidate, UUID infoIndexId) {
    return candidate.ownInfos().stream()
        .filter(info -> Objects.equals(infoIndexId, info.indexId()))
        .map(InfoVersion::value)
        .filter(value -> value != null && !value.isBlank())
        .findFirst()
        .orElse(null);
  }

  private String tagSortValue(
      SearchCandidate candidate,
      UUID categoryId,
      Map<UUID, ResolvedTag> resolvedTagById,
      Map<String, String> indexTagNameCache,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, IndexInfo> indexInfoById) {
    return candidate.ownTags().stream()
        .map(tag -> resolvedTagById.get(tag.entityId()))
        .filter(Objects::nonNull)
        .filter(resolved -> matchesProjectionCategory(resolved, categoryId))
        .map(resolved -> displayValue(resolved, indexTagNameCache, infosByPerson, indexInfoById))
        .filter(value -> value != null && !value.isBlank())
        .findFirst()
        .orElse(null);
  }

  private PersonSearchResult toResult(
      SearchCandidate candidate,
      PersonSearchProjection projection,
      Map<UUID, ResolvedTag> resolvedTagById,
      Map<String, String> indexTagNameCache,
      String languageId,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, IndexInfo> indexInfoById,
      UUID pointsIndexId) {
    return new PersonSearchResult()
        .id(candidate.person().entityId())
        .infos(projectInfos(candidate, projection, pointsIndexId))
        .tags(
            projectTags(
                candidate,
                projection,
                resolvedTagById,
                indexTagNameCache,
                languageId,
                infosByPerson,
                indexInfoById));
  }

  private List<SearchInfo> projectInfos(
      SearchCandidate candidate, PersonSearchProjection projection, UUID pointsIndexId) {
    if (projection.getInfoIndexIds() == null || projection.getInfoIndexIds().isEmpty()) {
      return List.of();
    }

    Map<UUID, InfoVersion> infoByIndex =
        candidate.ownInfos().stream()
            .collect(
                Collectors.toMap(InfoVersion::indexId, Function.identity(), (left, right) -> left));

    List<SearchInfo> result = new ArrayList<>();
    for (UUID infoIndexId : projection.getInfoIndexIds()) {
      if (pointsIndexId != null && Objects.equals(infoIndexId, pointsIndexId)) {
        if (candidate.points() != null) {
          result.add(
              new SearchInfo()
                  .id(pointsIndexId)
                  .indexId(pointsIndexId)
                  .value(formatPoints(candidate.points().totalPoints()))
                  .currentInd(true));
        }
        continue;
      }
      InfoVersion info = infoByIndex.get(infoIndexId);
      if (info == null) {
        continue;
      }
      result.add(
          new SearchInfo()
              .id(info.entityId())
              .indexId(info.indexId())
              .value(info.value())
              .currentInd(info.statusCurrentInd()));
    }
    return result;
  }

  private List<SearchTag> projectTags(
      SearchCandidate candidate,
      PersonSearchProjection projection,
      Map<UUID, ResolvedTag> resolvedTagById,
      Map<String, String> indexTagNameCache,
      String languageId,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, IndexInfo> indexInfoById) {
    if (projection.getTagCategoryIds() == null || projection.getTagCategoryIds().isEmpty()) {
      return List.of();
    }

    Map<UUID, SearchTag> result = new LinkedHashMap<>();
    for (UUID categoryId : projection.getTagCategoryIds()) {
      for (TagVersion tag : candidate.ownTags()) {
        ResolvedTag resolved = resolvedTagById.get(tag.entityId());
        if (resolved == null || !matchesProjectionCategory(resolved, categoryId)) {
          continue;
        }

        result.putIfAbsent(
            tag.entityId(),
            new SearchTag()
                .id(tag.entityId())
                .indexId(tag.indexId())
                .categoryIds(projectedCategoryIds(resolved))
                .name(displayTagName(resolved.tag(), languageId, indexTagNameCache))
                .currentInd(tag.statusCurrentInd())
                .target(
                    toTarget(
                        resolved, languageId, indexTagNameCache, infosByPerson, indexInfoById)));
      }
    }
    return List.copyOf(result.values());
  }

  private List<UUID> projectedCategoryIds(ResolvedTag resolved) {
    LinkedHashSet<UUID> categoryIds = new LinkedHashSet<>();
    if (resolved.directCategoryId() != null) {
      categoryIds.add(resolved.directCategoryId());
    }
    if (resolved.relatedCategoryId() != null) {
      categoryIds.add(resolved.relatedCategoryId());
    }
    return List.copyOf(categoryIds);
  }

  private boolean matchesProjectionCategory(ResolvedTag resolved, UUID categoryId) {
    return Objects.equals(categoryId, resolved.directCategoryId())
        || Objects.equals(categoryId, resolved.relatedCategoryId());
  }

  private TagTarget toTarget(
      ResolvedTag resolved,
      String languageId,
      Map<String, String> indexTagNameCache,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, IndexInfo> indexInfoById) {
    if (resolved.relatedPersonId() != null) {
      return new TagTarget()
          .id(resolved.relatedPersonId())
          .type(TagTarget.TypeEnum.PERSON)
          .person(
              new PersonRelation()
                  .id(resolved.relatedPersonId())
                  .displayName(
                      personDisplayNameService.displayName(
                          infosByPerson.getOrDefault(resolved.relatedPersonId(), List.of()),
                          indexInfoById))
                  .level(0)
                  .infos(List.of())
                  .tags(List.of()));
    }

    if (resolved.relatedIndexId() != null) {
      return new TagTarget()
          .id(resolved.relatedIndexId())
          .type(TagTarget.TypeEnum.TAG)
          .name(indexTagName(resolved.relatedIndexId(), languageId, indexTagNameCache));
    }

    return null;
  }

  private String displayValue(
      ResolvedTag resolved,
      Map<String, String> indexTagNameCache,
      Map<UUID, List<InfoVersion>> infosByPerson,
      Map<UUID, IndexInfo> indexInfoById) {
    if (resolved.relatedIndexId() != null) {
      return indexTagName(resolved.relatedIndexId(), "EN", indexTagNameCache);
    }
    if (resolved.relatedPersonId() != null) {
      return personDisplayNameService.displayName(
          infosByPerson.getOrDefault(resolved.relatedPersonId(), List.of()), indexInfoById);
    }
    return displayTagName(resolved.tag(), "EN", indexTagNameCache);
  }

  private String displayTagName(
      TagVersion tag, String languageId, Map<String, String> indexTagNameCache) {
    String displayName = indexTagName(tag.indexId(), languageId, indexTagNameCache);
    return tag.statusCurrentInd() ? displayName : formerPrefix(languageId) + " " + displayName;
  }

  private String indexTagName(
      UUID indexTagId, String languageId, Map<String, String> indexTagNameCache) {
    if (indexTagId == null) {
      return null;
    }

    String cacheKey = indexTagId + "|" + normalizeLanguage(languageId);
    return indexTagNameCache.computeIfAbsent(
        cacheKey,
        ignored ->
            indexTagRepository
                .findReferenceById(dsl, indexTagId, normalizeLanguage(languageId))
                .map(IndexTagReference::displayName)
                .orElse(indexTagId.toString()));
  }

  private String normalizeLanguage(String languageId) {
    return languageId == null || languageId.isBlank() ? "EN" : languageId;
  }

  private String formerPrefix(String languageId) {
    return switch (normalizeLanguage(languageId).toUpperCase(Locale.ROOT)) {
      case "NL" -> "Voormalig";
      case "DE" -> "Ehemalig";
      default -> "Former";
    };
  }

  private String normalize(String value) {
    return value.toLowerCase(Locale.ROOT);
  }

  private List<String> tokenize(String value) {
    if (value == null || value.isBlank()) {
      return List.of();
    }
    return java.util.Arrays.stream(value.trim().split("\\s+"))
        .map(this::normalize)
        .filter(token -> !token.isBlank())
        .toList();
  }

  private boolean containsIgnoreCase(String haystack, String needle) {
    if (needle == null || needle.isBlank()) {
      return true;
    }
    if (haystack == null) {
      return false;
    }
    return normalize(haystack).contains(normalize(needle));
  }

  private String normalizeNull(String value) {
    return value == null ? null : normalize(value);
  }

  private <T extends VersionedEntity> List<T> filterAccessible(
      List<T> versions, AuthenticatedUser actor, Set<UUID> grantedTags) {
    return versions.stream()
        .filter(
            version ->
                securityTagAccessService.canRead(
                    actor,
                    version.lastEdit().userId(),
                    version.indexDataSecurityId(),
                    version.privacyInd(),
                    grantedTags))
        .toList();
  }

  private List<PersonVersion> includeOwnPerson(
      List<PersonVersion> persons, AuthenticatedUser actor) {
    if (actor.personEntityId() == null
        || persons.stream().anyMatch(person -> actor.personEntityId().equals(person.entityId()))) {
      return persons;
    }
    return personRepository
        .findCurrentByEntityIdAnyAccess(dsl, actor.personEntityId())
        .map(
            person -> {
              List<PersonVersion> merged = new ArrayList<>(persons);
              merged.add(person);
              return List.copyOf(merged);
            })
        .orElse(persons);
  }

  private record SearchCandidate(
      PersonVersion person,
      List<InfoVersion> ownInfos,
      List<TagVersion> ownTags,
      PersonPointsSnapshot points) {

    private BigDecimal pointsTotal() {
      return points == null ? null : points.totalPoints();
    }
  }

  private record ResolvedTag(
      TagVersion tag,
      UUID directCategoryId,
      UUID relatedIndexId,
      UUID relatedCategoryId,
      UUID relatedPersonId) {}

  private UUID resolveVisiblePointsIndexId(
      AuthenticatedUser actor, Set<UUID> grantedTags, Map<UUID, IndexInfo> indexInfoById) {
    UUID pointsIndexId = pointsService.getPointsIndexId();
    IndexInfo pointsIndex = indexInfoById.get(pointsIndexId);
    if (pointsIndex == null
        || !securityTagAccessService.canAccess(
            actor, pointsIndex.indexDataSecurityId(), false, grantedTags)) {
      return null;
    }
    return pointsIndexId;
  }

  private PersonPointsSnapshot pointsSnapshot(UUID pointsIndexId, UUID personEntityId) {
    if (pointsIndexId == null) {
      return null;
    }
    return pointsService.getPointsForPerson(personEntityId);
  }

  private boolean matchesPointsFilter(PersonPointsSnapshot snapshot, String rawValue) {
    if (snapshot == null) {
      return false;
    }
    PointsFilter filter = parsePointsFilter(rawValue);
    int comparison = snapshot.totalPoints().compareTo(filter.value());
    return switch (filter.operator()) {
      case GT -> comparison > 0;
      case GTE -> comparison >= 0;
      case LT -> comparison < 0;
      case LTE -> comparison <= 0;
      case EQ -> comparison == 0;
    };
  }

  private PointsFilter parsePointsFilter(String rawValue) {
    if (rawValue == null || rawValue.isBlank()) {
      throw new BadRequestException("Points filter requires a numeric value");
    }
    String trimmed = rawValue.trim();
    PointsOperator operator = PointsOperator.EQ;
    String numeric = trimmed;
    if (trimmed.startsWith(">=")) {
      operator = PointsOperator.GTE;
      numeric = trimmed.substring(2).trim();
    } else if (trimmed.startsWith("<=")) {
      operator = PointsOperator.LTE;
      numeric = trimmed.substring(2).trim();
    } else if (trimmed.startsWith(">")) {
      operator = PointsOperator.GT;
      numeric = trimmed.substring(1).trim();
    } else if (trimmed.startsWith("<")) {
      operator = PointsOperator.LT;
      numeric = trimmed.substring(1).trim();
    } else if (trimmed.startsWith("=")) {
      numeric = trimmed.substring(1).trim();
    }

    try {
      return new PointsFilter(operator, new BigDecimal(numeric));
    } catch (NumberFormatException ex) {
      throw new BadRequestException("Points filter requires a numeric value");
    }
  }

  private String formatPoints(BigDecimal value) {
    return value == null ? null : value.stripTrailingZeros().toPlainString();
  }

  private record PointsFilter(PointsOperator operator, BigDecimal value) {}

  private enum PointsOperator {
    GT,
    GTE,
    LT,
    LTE,
    EQ
  }
}
