package nl.sol.vampiredatabase.boon.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.boon.model.Boon;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import nl.sol.vampiredatabase.boon.model.EnrichedBoon;
import nl.sol.vampiredatabase.boon.repository.BoonRepository;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.metadata.VersioningContext;
import nl.sol.vampiredatabase.common.model.PageResult;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.indexboon.service.IndexBoonService;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.person.model.PersonView;
import nl.sol.vampiredatabase.person.model.ReferencedPerson;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import nl.sol.vampiredatabase.person.service.EnrichedPersonService;
import nl.sol.vampiredatabase.person.service.PersonDisplayNameService;
import nl.sol.vampiredatabase.person.service.PersonService;
import org.jooq.DSLContext;

@ApplicationScoped
public class BoonService extends AbstractVersionedService<Boon, BoonWriteRequest> {

  private final DSLContext dsl;
  private final BoonRepository repository;
  private final IndexBoonService indexBoonService;
  private final PersonService personService;
  private final PersonRepository personRepository;
  private final EnrichedPersonService enrichedPersonService;
  private final InfoRepository infoRepository;
  private final IndexInfoRepository indexInfoRepository;
  private final PersonDisplayNameService personDisplayNameService;
  private final SecurityTagAccessService securityTagAccessService;

  public BoonService(
      DSLContext dsl,
      BoonRepository repository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService,
      IndexBoonService indexBoonService,
      PersonService personService,
      PersonRepository personRepository,
      EnrichedPersonService enrichedPersonService,
      InfoRepository infoRepository,
      IndexInfoRepository indexInfoRepository,
      PersonDisplayNameService personDisplayNameService) {
    super(dsl, repository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.dsl = dsl;
    this.repository = repository;
    this.indexBoonService = indexBoonService;
    this.personService = personService;
    this.personRepository = personRepository;
    this.enrichedPersonService = enrichedPersonService;
    this.infoRepository = infoRepository;
    this.indexInfoRepository = indexInfoRepository;
    this.personDisplayNameService = personDisplayNameService;
    this.securityTagAccessService = securityTagAccessService;
  }

  public EnrichedBoon getById(AuthenticatedUser actor, UUID id) {
    UUID entityId = resolveEntityId(id);
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    Boon boon =
        repository
            .findCurrentByEntityIdAnyAccess(dsl, entityId)
            .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
    if (!canAccess(actor, boon, grantedTags)) {
      throw new SecurityException("User cannot access entity");
    }
    return enrich(actor, boon);
  }

  public EnrichedBoon getByIdAt(AuthenticatedUser actor, UUID id, OffsetDateTime at) {
    UUID entityId = resolveEntityId(id);
    Boon boon = getVersionAt(actor, entityId, at);
    return enrich(actor, boon);
  }

  public List<EnrichedBoon> listByPerson(AuthenticatedUser actor, UUID personEntityId) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findCurrentByPersonEntityId(dsl, personEntityId, actor.id()).stream()
        .filter(boon -> canAccess(actor, boon, grantedTags))
        .map(boon -> enrich(actor, boon))
        .toList();
  }

  public List<EnrichedBoon> listVisible(AuthenticatedUser actor) {
    Set<UUID> grantedTags = repository.findGrantedSecurityTags(dsl, actor.id());
    return repository.findAllCurrentAnyAccess(dsl).stream()
        .filter(boon -> canAccess(actor, boon, grantedTags))
        .map(boon -> enrich(actor, boon))
        .toList();
  }

  public List<EnrichedBoon> listVisible(AuthenticatedUser actor, String sortMode) {
    return listVisible(actor).stream().sorted(comparatorFor(sortMode)).toList();
  }

  public PageResult<EnrichedBoon> listVisiblePage(
      AuthenticatedUser actor, int page, int size, String sortMode) {
    validatePageRequest(page, size);
    List<EnrichedBoon> sorted = listVisible(actor, sortMode);
    return page(sorted, page, size);
  }

  public List<EnrichedBoon> listVersionsBetweenEnriched(
      AuthenticatedUser actor, UUID id, OffsetDateTime from, OffsetDateTime until) {
    UUID entityId = resolveEntityId(id);
    return listVersionsBetween(actor, entityId, from, until).stream()
        .map(boon -> enrich(actor, boon))
        .toList();
  }

  @Override
  public Boon create(AuthenticatedUser actor, BoonWriteRequest request) {
    requireEditPermission(actor);
    validateRequest(request);
    personService.getCurrent(actor, request.debtorId());
    personService.getCurrent(actor, request.creditorId());
    return super.create(actor, request);
  }

  public EnrichedBoon createEnriched(AuthenticatedUser actor, BoonWriteRequest request) {
    return enrich(actor, create(actor, request));
  }

  @Override
  public Boon update(AuthenticatedUser actor, UUID id, BoonWriteRequest request) {
    requireEditPermission(actor);
    validateRequest(request);
    personService.getCurrent(actor, request.debtorId());
    personService.getCurrent(actor, request.creditorId());
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          UUID entityId = resolveEntityId(id);
          Boon current =
              repository
                  .findCurrentByEntityIdAnyAccess(tx, entityId)
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          securityTagAccessService.requireAccess(
              actor,
              current.lastEdit().userId(),
              current.indexDataSecurityId(),
              current.privacyInd(),
              grantedTags);
          requireTargetAccess(actor, request, grantedTags);

          if (isUnchanged(current, request)) {
            return current;
          }

          VersioningContext context =
              createVersioningContext(tx, actor.id(), current.entityId(), current, request);
          repository.markNotCurrent(tx, current.id());
          metadataRepository().closeActive(tx, itemType(), current.id(), context);

          UUID versionId = repository.insertVersion(tx, current.entityId(), request);
          metadataRepository().create(tx, itemType(), versionId, context);
          return repository.findCurrentByEntityIdAnyAccess(tx, current.entityId()).orElseThrow();
        });
  }

  public EnrichedBoon updateEnriched(AuthenticatedUser actor, UUID id, BoonWriteRequest request) {
    return enrich(actor, update(actor, id, request));
  }

  @Override
  public void delete(AuthenticatedUser actor, UUID entityId) {
    requireEditPermission(actor);
    dsl.transaction(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = repository.findGrantedSecurityTags(tx, actor.id());
          UUID resolvedEntityId = resolveEntityId(entityId);
          Boon current =
              repository
                  .findCurrentByEntityIdAnyAccess(tx, resolvedEntityId)
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          securityTagAccessService.requireAccess(
              actor,
              current.lastEdit().userId(),
              current.indexDataSecurityId(),
              current.privacyInd(),
              grantedTags);

          VersioningContext context =
              createVersioningContext(tx, actor.id(), current.entityId(), current, null);
          repository.markNotCurrent(tx, current.id());
          metadataRepository().closeActive(tx, itemType(), current.id(), context);
        });
  }

  @Override
  protected String itemType() {
    return "boon";
  }

  @Override
  protected String notFoundMessage() {
    return "Boon not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write boon with requested security";
  }

  @Override
  protected boolean isUnchanged(Boon current, BoonWriteRequest request) {
    return java.util.Objects.equals(current.debtorId(), request.debtorId())
        && java.util.Objects.equals(current.creditorId(), request.creditorId())
        && java.util.Objects.equals(current.indexId(), request.indexId())
        && java.util.Objects.equals(current.grantedAt(), request.grantedAt())
        && java.util.Objects.equals(current.fulfilledAt(), request.fulfilledAt())
        && java.util.Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd();
  }

  @Override
  protected Set<AggregateTarget> rollbackTargets(
      DSLContext dsl, UUID entityId, Boon current, BoonWriteRequest request) {
    Set<AggregateTarget> rollbackTargets = new LinkedHashSet<>();
    addPersonTarget(rollbackTargets, current == null ? null : current.debtorId());
    addPersonTarget(rollbackTargets, current == null ? null : current.creditorId());
    addPersonTarget(rollbackTargets, request == null ? null : request.debtorId());
    addPersonTarget(rollbackTargets, request == null ? null : request.creditorId());
    return rollbackTargets;
  }

  @Override
  protected AggregateTarget changeSetOwner(
      DSLContext dsl, UUID entityId, Boon current, BoonWriteRequest request) {
    if (entityId != null) {
      return new AggregateTarget("boon", entityId);
    }
    if (current != null) {
      return new AggregateTarget("boon", current.entityId());
    }
    return null;
  }

  private EnrichedBoon enrich(AuthenticatedUser actor, Boon boon) {
    IndexBoon indexBoon = indexBoonService.getById(boon.indexId(), languageId(actor));
    return new EnrichedBoon(
        boon,
        indexBoon,
        resolvePerson(actor, boon.debtorId()),
        resolvePerson(actor, boon.creditorId()));
  }

  private Optional<PersonView> resolvePerson(AuthenticatedUser actor, UUID personEntityId) {
    try {
      return Optional.of(enrichedPersonService.getCurrent(actor, personEntityId));
    } catch (NoSuchElementException | SecurityException exception) {
      return personRepository
          .findCurrentByEntityIdAnyAccess(dsl, personEntityId)
          .map(
              person ->
                  new ReferencedPerson(
                      person,
                      personDisplayNameService.displayName(
                          infoRepository.findCurrentByPersonIdAnyAccess(dsl, personEntityId),
                          indexInfoRepository.findAll(dsl).stream()
                              .collect(Collectors.toMap(IndexInfo::id, Function.identity())))));
    }
  }

  private boolean canAccess(AuthenticatedUser actor, Boon boon, Set<UUID> grantedTags) {
    return actor.personEntityId() != null
            && (actor.personEntityId().equals(boon.debtorId())
                || actor.personEntityId().equals(boon.creditorId()))
        || securityTagAccessService.canAccess(
            actor,
            boon.lastEdit().userId(),
            boon.indexDataSecurityId(),
            boon.privacyInd(),
            grantedTags);
  }

  private UUID resolveEntityId(UUID reference) {
    if (repository.existsCurrentByEntityId(dsl, reference)) {
      return reference;
    }
    return repository
        .findEntityIdByVersionId(dsl, reference)
        .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));
  }

  private void addPersonTarget(Set<AggregateTarget> rollbackTargets, UUID personEntityId) {
    if (personEntityId != null) {
      rollbackTargets.add(new AggregateTarget("person", personEntityId));
    }
  }

  private void requireTargetAccess(
      AuthenticatedUser actor, BoonWriteRequest request, Set<UUID> grantedTags) {
    if (!securityTagAccessService.canAccess(
        actor, actor.id(), request.indexDataSecurityId(), request.privacyInd(), grantedTags)) {
      throw new SecurityException(writeDeniedMessage());
    }
  }

  private void requireEditPermission(AuthenticatedUser actor) {
    if (!securityTagAccessService.hasAnyPermission(actor, "Keeper", "Admin")) {
      throw new SecurityException("User cannot edit boons");
    }
  }

  private void validateRequest(BoonWriteRequest request) {
    if (request.fulfilledAt() != null && request.fulfilledAt().isBefore(request.grantedAt())) {
      throw new IllegalArgumentException("Fulfilled time cannot be before granted time");
    }
  }

  private void validatePageRequest(int page, int size) {
    if (page < 0) {
      throw new BadRequestException("Page must be 0 or greater");
    }
    if (size < 1 || size > 100) {
      throw new BadRequestException("Size must be between 1 and 100");
    }
  }

  private PageResult<EnrichedBoon> page(List<EnrichedBoon> items, int page, int size) {
    int totalElements = items.size();
    int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
    int fromIndex = Math.min(page * size, totalElements);
    int toIndex = Math.min(fromIndex + size, totalElements);
    return new PageResult<>(
        items.subList(fromIndex, toIndex), page, size, totalElements, totalPages);
  }

  private Comparator<EnrichedBoon> comparatorFor(String sortMode) {
    String effectiveSort =
        (sortMode == null || sortMode.isBlank())
            ? "status:asc,grantedAt:desc,debtor:asc"
            : sortMode;
    if (!effectiveSort.contains(":")) {
      return legacyComparatorFor(effectiveSort);
    }

    List<Comparator<EnrichedBoon>> comparators = new ArrayList<>();
    for (String rawRule : effectiveSort.split(",")) {
      String rule = rawRule == null ? "" : rawRule.trim();
      if (rule.isBlank()) {
        continue;
      }

      String[] parts = rule.split(":", 2);
      if (parts.length != 2) {
        throw new BadRequestException("Unsupported boon sort mode");
      }

      comparators.add(comparatorForRule(parts[0].trim(), parts[1].trim()));
    }

    if (comparators.isEmpty()) {
      throw new BadRequestException("Unsupported boon sort mode");
    }

    return compareChain(comparators.toArray(Comparator[]::new));
  }

  private Comparator<EnrichedBoon> legacyComparatorFor(String effectiveSort) {
    return switch (effectiveSort) {
      case "granted-newest" ->
          compareChain(this::compareGrantedAtDesc, this::compareTypeAsc, this::comparePeopleAsc);
      case "granted-oldest" ->
          compareChain(this::compareGrantedAtAsc, this::compareTypeAsc, this::comparePeopleAsc);
      case "size-largest" ->
          compareChain(
              this::compareSizeDesc,
              this::compareTypeAsc,
              this::compareGrantedAtDesc,
              this::comparePeopleAsc);
      case "size-smallest" ->
          compareChain(
              this::compareSizeAsc,
              this::compareTypeAsc,
              this::compareGrantedAtDesc,
              this::comparePeopleAsc);
      case "type-za" ->
          compareChain(
              this::compareTypeDesc,
              this::compareSizeDesc,
              this::compareGrantedAtDesc,
              this::comparePeopleAsc);
      case "fulfilled-recent" ->
          compareChain(
              this::compareFulfillmentRecent,
              this::compareSizeDesc,
              this::compareGrantedAtDesc,
              this::compareTypeAsc,
              this::comparePeopleAsc);
      case "type-az" ->
          compareChain(
              this::compareTypeAsc,
              this::compareSizeDesc,
              this::compareGrantedAtDesc,
              this::comparePeopleAsc);
      case "open-size-date" ->
          compareChain(
              this::compareOpenFirst,
              this::compareSizeDesc,
              this::compareTypeAsc,
              this::compareGrantedAtDesc,
              this::comparePeopleAsc);
      default -> throw new BadRequestException("Unsupported boon sort mode");
    };
  }

  private Comparator<EnrichedBoon> comparatorForRule(String rawField, String rawDirection) {
    SortField field = SortField.from(rawField);
    boolean descending = "desc".equalsIgnoreCase(rawDirection);
    if (!descending && !"asc".equalsIgnoreCase(rawDirection)) {
      throw new BadRequestException("Unsupported boon sort mode");
    }

    Comparator<EnrichedBoon> comparator =
        switch (field) {
          case STATUS -> this::compareStatusAsc;
          case TYPE -> this::compareTypeAsc;
          case DEBTOR -> this::compareDebtorAsc;
          case CREDITOR -> this::compareCreditorAsc;
          case GRANTED_AT -> this::compareGrantedAtAsc;
          case FULFILLED_AT -> this::compareFulfilledAtAsc;
          case SIZE -> this::compareSizeAsc;
        };

    return descending ? comparator.reversed() : comparator;
  }

  @SafeVarargs
  private Comparator<EnrichedBoon> compareChain(Comparator<EnrichedBoon>... comparators) {
    return (left, right) -> {
      for (Comparator<EnrichedBoon> comparator : comparators) {
        int result = comparator.compare(left, right);
        if (result != 0) {
          return result;
        }
      }
      return 0;
    };
  }

  private int compareOpenFirst(EnrichedBoon left, EnrichedBoon right) {
    return Integer.compare(fulfillmentRank(left), fulfillmentRank(right));
  }

  private int compareFulfillmentRecent(EnrichedBoon left, EnrichedBoon right) {
    int fulfilledComparison = Integer.compare(fulfillmentRank(right), fulfillmentRank(left));
    if (fulfilledComparison != 0) {
      return fulfilledComparison;
    }
    return compareDateDesc(left.boon().fulfilledAt(), right.boon().fulfilledAt());
  }

  private int compareSizeDesc(EnrichedBoon left, EnrichedBoon right) {
    return Integer.compare(numberValue(right), numberValue(left));
  }

  private int compareSizeAsc(EnrichedBoon left, EnrichedBoon right) {
    return Integer.compare(numberValue(left), numberValue(right));
  }

  private int compareTypeAsc(EnrichedBoon left, EnrichedBoon right) {
    return typeLabel(left).compareToIgnoreCase(typeLabel(right));
  }

  private int compareTypeDesc(EnrichedBoon left, EnrichedBoon right) {
    return typeLabel(right).compareToIgnoreCase(typeLabel(left));
  }

  private int compareGrantedAtDesc(EnrichedBoon left, EnrichedBoon right) {
    return compareDateDesc(left.boon().grantedAt(), right.boon().grantedAt());
  }

  private int compareGrantedAtAsc(EnrichedBoon left, EnrichedBoon right) {
    return compareDateAsc(left.boon().grantedAt(), right.boon().grantedAt());
  }

  private int comparePeopleAsc(EnrichedBoon left, EnrichedBoon right) {
    int debtorComparison =
        personLabel(left.debtor()).compareToIgnoreCase(personLabel(right.debtor()));
    if (debtorComparison != 0) {
      return debtorComparison;
    }
    return personLabel(left.creditor()).compareToIgnoreCase(personLabel(right.creditor()));
  }

  private int compareStatusAsc(EnrichedBoon left, EnrichedBoon right) {
    return Integer.compare(fulfillmentRank(left), fulfillmentRank(right));
  }

  private int compareDebtorAsc(EnrichedBoon left, EnrichedBoon right) {
    return personLabel(left.debtor()).compareToIgnoreCase(personLabel(right.debtor()));
  }

  private int compareCreditorAsc(EnrichedBoon left, EnrichedBoon right) {
    return personLabel(left.creditor()).compareToIgnoreCase(personLabel(right.creditor()));
  }

  private int compareFulfilledAtAsc(EnrichedBoon left, EnrichedBoon right) {
    return compareDateAsc(left.boon().fulfilledAt(), right.boon().fulfilledAt());
  }

  private int compareDateDesc(OffsetDateTime left, OffsetDateTime right) {
    return Long.compare(epochValue(right), epochValue(left));
  }

  private int compareDateAsc(OffsetDateTime left, OffsetDateTime right) {
    return Long.compare(epochValue(left), epochValue(right));
  }

  private int fulfillmentRank(EnrichedBoon boon) {
    return boon.boon().fulfilledAt() == null ? 0 : 1;
  }

  private int numberValue(EnrichedBoon boon) {
    return boon.indexBoon().size() == null ? 0 : boon.indexBoon().size();
  }

  private long epochValue(OffsetDateTime value) {
    return value == null ? 0L : value.toInstant().toEpochMilli();
  }

  private String typeLabel(EnrichedBoon boon) {
    return boon.indexBoon().name() == null ? "" : boon.indexBoon().name();
  }

  private String personLabel(Optional<PersonView> person) {
    return person.map(personDisplayNameService::displayName).orElse("Person");
  }

  private String languageId(AuthenticatedUser actor) {
    return actor.languageId() == null ? "EN" : actor.languageId();
  }

  private enum SortField {
    STATUS,
    TYPE,
    DEBTOR,
    CREDITOR,
    GRANTED_AT,
    FULFILLED_AT,
    SIZE;

    private static SortField from(String value) {
      return switch (value == null ? "" : value.trim().toLowerCase(Locale.ROOT)) {
        case "status" -> STATUS;
        case "type" -> TYPE;
        case "debtor" -> DEBTOR;
        case "creditor" -> CREDITOR;
        case "grantedat" -> GRANTED_AT;
        case "fulfilledat" -> FULFILLED_AT;
        case "size" -> SIZE;
        default -> throw new BadRequestException("Unsupported boon sort mode");
      };
    }
  }
}
