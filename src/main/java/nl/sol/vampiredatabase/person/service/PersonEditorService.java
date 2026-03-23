package nl.sol.vampiredatabase.person.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.HistoryGroupContext;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.metadata.VersioningContext;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.generated.model.InfoWriteRequest;
import nl.sol.vampiredatabase.generated.model.PersonWriteRequest;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.repository.IndexInfoRepository;
import nl.sol.vampiredatabase.indextag.model.IndexTagDefinition;
import nl.sol.vampiredatabase.indextag.repository.IndexTagRepository;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.repository.InfoRepository;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.repository.TagRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class PersonEditorService {

  private final DSLContext dsl;
  private final ChangeSetRepository changeSetRepository;
  private final MetadataRepository metadataRepository;
  private final SecurityTagAccessService securityTagAccessService;
  private final PersonRepository personRepository;
  private final InfoRepository infoRepository;
  private final TagRepository tagRepository;
  private final IndexInfoRepository indexInfoRepository;
  private final IndexTagRepository indexTagRepository;

  public PersonEditorService(
      DSLContext dsl,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService,
      PersonRepository personRepository,
      InfoRepository infoRepository,
      TagRepository tagRepository,
      IndexInfoRepository indexInfoRepository,
      IndexTagRepository indexTagRepository) {
    this.dsl = dsl;
    this.changeSetRepository = changeSetRepository;
    this.metadataRepository = metadataRepository;
    this.securityTagAccessService = securityTagAccessService;
    this.personRepository = personRepository;
    this.infoRepository = infoRepository;
    this.tagRepository = tagRepository;
    this.indexInfoRepository = indexInfoRepository;
    this.indexTagRepository = indexTagRepository;
  }

  public UUID create(AuthenticatedUser actor, PersonWriteRequest request) {
    requireWritePermission(actor);
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          UUID personEntityId = UUID.randomUUID();
          Set<UUID> grantedTags = personRepository.findGrantedSecurityTags(tx, actor.id());
          HistoryGroupHolder historyGroup = new HistoryGroupHolder();

          createPersonVersion(tx, actor, historyGroup, personEntityId);
          syncInfos(tx, actor, grantedTags, historyGroup, personEntityId, List.of(), safeInfos(request));
          syncTags(tx, actor, grantedTags, historyGroup, personEntityId, List.of(), safeTags(request));

          return personEntityId;
        });
  }

  public UUID update(AuthenticatedUser actor, UUID personEntityId, PersonWriteRequest request) {
    requireWritePermission(actor);
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = personRepository.findGrantedSecurityTags(tx, actor.id());
          PersonVersion currentPerson =
              personRepository
                  .findCurrentByEntityId(tx, personEntityId, actor.id())
                  .orElseThrow(() -> new NoSuchElementException("Person not found"));

          securityTagAccessService.requireAccess(
              actor,
              currentPerson.lastEdit().userId(),
              currentPerson.indexDataSecurityId(),
              currentPerson.privacyInd(),
              grantedTags);

          HistoryGroupHolder historyGroup = new HistoryGroupHolder();
          syncInfos(
              tx,
              actor,
              grantedTags,
              historyGroup,
              personEntityId,
              infoRepository.findCurrentByPersonId(tx, personEntityId, actor.id()),
              safeInfos(request));
          syncTags(
              tx,
              actor,
              grantedTags,
              historyGroup,
              personEntityId,
              tagRepository.findCurrentByPersonId(tx, personEntityId, actor.id()),
              safeTags(request));

          return personEntityId;
        });
  }

  private void createPersonVersion(
      DSLContext tx, AuthenticatedUser actor, HistoryGroupHolder historyGroup, UUID personEntityId) {
    AggregateTarget personTarget = new AggregateTarget("person", personEntityId);
    VersioningContext context =
        changeSetRepository.create(tx, historyGroup.ensure(tx, actor.id()), Set.of(personTarget), personTarget);
    UUID personVersionId =
        personRepository.insertVersion(
            tx, personEntityId, new nl.sol.vampiredatabase.person.model.PersonWriteRequest(null, false));
    metadataRepository.create(tx, "person", personVersionId, context);
  }

  private void syncInfos(
      DSLContext tx,
      AuthenticatedUser actor,
      Set<UUID> grantedTags,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      List<InfoVersion> currentInfos,
      List<InfoWriteRequest> requestedInfos) {
    Map<UUID, InfoVersion> remainingCurrent = new LinkedHashMap<>();
    currentInfos.forEach(info -> remainingCurrent.put(info.entityId(), info));
    Set<UUID> seenIds = new LinkedHashSet<>();

    for (InfoWriteRequest requestedInfo : requestedInfos) {
      nl.sol.vampiredatabase.info.model.InfoWriteRequest normalized =
          normalizeInfo(tx, actor, grantedTags, personEntityId, requestedInfo);
      UUID requestedId = requestedInfo.getId();

      if (requestedId == null) {
        createInfoVersion(tx, actor, historyGroup, personEntityId, normalized);
        continue;
      }

      if (!seenIds.add(requestedId)) {
        throw new IllegalArgumentException("Duplicate info id in request");
      }

      InfoVersion current = remainingCurrent.remove(requestedId);
      if (current == null) {
        throw new NoSuchElementException("Info not found");
      }

      securityTagAccessService.requireAccess(
          actor,
          current.lastEdit().userId(),
          current.indexDataSecurityId(),
          current.privacyInd(),
          grantedTags);

      if (!isUnchanged(current, normalized)) {
        updateInfoVersion(tx, actor, historyGroup, personEntityId, current, normalized);
      }
    }

    for (InfoVersion current : remainingCurrent.values()) {
      deleteInfoVersion(tx, actor, historyGroup, personEntityId, current, grantedTags);
    }
  }

  private void syncTags(
      DSLContext tx,
      AuthenticatedUser actor,
      Set<UUID> grantedTags,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      List<TagVersion> currentTags,
      List<nl.sol.vampiredatabase.generated.model.TagWriteRequest> requestedTags) {
    Map<UUID, TagVersion> remainingCurrent = new LinkedHashMap<>();
    currentTags.forEach(tag -> remainingCurrent.put(tag.entityId(), tag));
    Set<UUID> seenIds = new LinkedHashSet<>();

    for (nl.sol.vampiredatabase.generated.model.TagWriteRequest requestedTag : requestedTags) {
      nl.sol.vampiredatabase.tag.model.TagWriteRequest normalized =
          normalizeTag(tx, actor, grantedTags, historyGroup, personEntityId, requestedTag);
      UUID requestedId = requestedTag.getId();

      if (requestedId == null) {
        createTagVersion(tx, actor, historyGroup, personEntityId, normalized);
        continue;
      }

      if (!seenIds.add(requestedId)) {
        throw new IllegalArgumentException("Duplicate tag id in request");
      }

      TagVersion current = remainingCurrent.remove(requestedId);
      if (current == null) {
        throw new NoSuchElementException("Tag not found");
      }

      securityTagAccessService.requireAccess(
          actor,
          current.lastEdit().userId(),
          current.indexDataSecurityId(),
          current.privacyInd(),
          grantedTags);

      if (!isUnchanged(current, normalized)) {
        updateTagVersion(tx, actor, historyGroup, personEntityId, current, normalized);
      }
    }

    for (TagVersion current : remainingCurrent.values()) {
      deleteTagVersion(tx, actor, historyGroup, personEntityId, current, grantedTags);
    }
  }

  private nl.sol.vampiredatabase.info.model.InfoWriteRequest normalizeInfo(
      DSLContext tx,
      AuthenticatedUser actor,
      Set<UUID> grantedTags,
      UUID personEntityId,
      InfoWriteRequest requestedInfo) {
    if (requestedInfo.getIndexId() == null) {
      throw new IllegalArgumentException("Info indexId is required");
    }

    IndexInfo indexInfo =
        indexInfoRepository
            .findById(tx, requestedInfo.getIndexId())
            .orElseThrow(() -> new NoSuchElementException("Index info not found"));
    securityTagAccessService.requireAccess(
        actor, indexInfo.indexDataSecurityId(), false, grantedTags);

    return new nl.sol.vampiredatabase.info.model.InfoWriteRequest(
        indexInfo.id(),
        requestedInfo.getValue(),
        personEntityId,
        indexInfo.indexDataSecurityId(),
        false);
  }

  private nl.sol.vampiredatabase.tag.model.TagWriteRequest normalizeTag(
      DSLContext tx,
      AuthenticatedUser actor,
      Set<UUID> grantedTags,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      nl.sol.vampiredatabase.generated.model.TagWriteRequest requestedTag) {
    if (requestedTag.getIndexId() == null) {
      throw new IllegalArgumentException("Tag indexId is required");
    }
    if (requestedTag.getRelatedPersonIds() != null && !requestedTag.getRelatedPersonIds().isEmpty()) {
      throw new IllegalArgumentException("Bulk related-person tags are not supported in the editor");
    }

    IndexTagDefinition indexTag =
        indexTagRepository
            .findById(tx, requestedTag.getIndexId())
            .orElseThrow(() -> new NoSuchElementException("Index tag not found"));
    securityTagAccessService.requireAccess(
        actor, indexTag.indexDataSecurityId(), false, grantedTags);

    UUID relatedTagEntityId = null;
    UUID relatedIndexTagId = null;

    if (indexTag.relatedCategoryId() != null) {
      if (requestedTag.getRelatedPersonId() != null || requestedTag.getRelatedTagId() != null) {
        throw new IllegalArgumentException("Selected tag accepts only a related tag reference");
      }
      if (requestedTag.getRelatedIndexTagId() != null) {
        IndexTagDefinition relatedIndexTag =
            indexTagRepository
                .findById(tx, requestedTag.getRelatedIndexTagId())
                .orElseThrow(() -> new NoSuchElementException("Related index tag not found"));
        if (!Objects.equals(indexTag.relatedCategoryId(), relatedIndexTag.categoryId())) {
          throw new IllegalArgumentException("Selected related tag is not in the configured category");
        }
        securityTagAccessService.requireAccess(
            actor, relatedIndexTag.indexDataSecurityId(), false, grantedTags);
        relatedIndexTagId = relatedIndexTag.id();
      }
    } else if (indexTag.relatedIndexTagId() != null) {
      if (requestedTag.getRelatedIndexTagId() != null) {
        throw new IllegalArgumentException("Selected tag expects a related person or a concrete related tag");
      }
      if (requestedTag.getRelatedTagId() != null && requestedTag.getRelatedPersonId() != null) {
        throw new IllegalArgumentException("Select either a related tag or a related person");
      }
      if (requestedTag.getRelatedTagId() != null) {
        relatedTagEntityId =
            resolveTagEntityId(tx, requestedTag.getRelatedTagId())
                .orElseThrow(() -> new NoSuchElementException("Related tag not found"));
        TagVersion relatedTag =
            tagRepository
                .findCurrentByEntityId(tx, relatedTagEntityId, actor.id())
                .orElseThrow(() -> new NoSuchElementException("Related tag not found"));
        if (!Objects.equals(indexTag.relatedIndexTagId(), relatedTag.indexId())) {
          throw new IllegalArgumentException("Selected related tag does not match the configured index");
        }
      } else if (requestedTag.getRelatedPersonId() != null) {
        UUID relatedPersonEntityId =
            resolvePersonEntityId(tx, requestedTag.getRelatedPersonId())
                .orElseThrow(() -> new NoSuchElementException("Related person not found"));
        personRepository
            .findCurrentByEntityId(tx, relatedPersonEntityId, actor.id())
            .orElseThrow(() -> new NoSuchElementException("Related person not found"));
        relatedTagEntityId =
            tagRepository
                .findCurrentByPersonEntityAndIndexId(tx, relatedPersonEntityId, indexTag.relatedIndexTagId())
                .map(TagVersion::entityId)
                .orElseGet(
                    () ->
                        createImplicitParentTag(
                            tx,
                            actor,
                            historyGroup,
                            relatedPersonEntityId,
                            indexTag.relatedIndexTagId(),
                            indexTag.indexDataSecurityId()));
      }
    } else if (requestedTag.getRelatedPersonId() != null
        || requestedTag.getRelatedTagId() != null
        || requestedTag.getRelatedIndexTagId() != null) {
      throw new IllegalArgumentException("Selected tag does not accept a relation");
    }

    return new nl.sol.vampiredatabase.tag.model.TagWriteRequest(
        indexTag.id(),
        personEntityId,
        relatedTagEntityId,
        relatedIndexTagId,
        null,
        indexTag.indexDataSecurityId(),
        false);
  }

  private UUID createImplicitParentTag(
      DSLContext tx,
      AuthenticatedUser actor,
      HistoryGroupHolder historyGroup,
      UUID relatedPersonEntityId,
      UUID parentIndexId,
      UUID indexDataSecurityId) {
    nl.sol.vampiredatabase.tag.model.TagWriteRequest parentRequest =
        new nl.sol.vampiredatabase.tag.model.TagWriteRequest(
            parentIndexId, relatedPersonEntityId, null, null, null, indexDataSecurityId, false);
    AggregateTarget parentTarget = new AggregateTarget("person", relatedPersonEntityId);
    VersioningContext context =
        changeSetRepository.create(tx, historyGroup.ensure(tx, actor.id()), Set.of(parentTarget), parentTarget);
    UUID entityId = UUID.randomUUID();
    UUID versionId = tagRepository.insertVersion(tx, entityId, parentRequest);
    metadataRepository.create(tx, "tag", versionId, context);
    return entityId;
  }

  private void createInfoVersion(
      DSLContext tx,
      AuthenticatedUser actor,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      nl.sol.vampiredatabase.info.model.InfoWriteRequest request) {
    AggregateTarget personTarget = new AggregateTarget("person", personEntityId);
    VersioningContext context =
        changeSetRepository.create(tx, historyGroup.ensure(tx, actor.id()), Set.of(personTarget), personTarget);
    UUID entityId = UUID.randomUUID();
    UUID versionId = infoRepository.insertVersion(tx, entityId, request);
    metadataRepository.create(tx, "info", versionId, context);
  }

  private void updateInfoVersion(
      DSLContext tx,
      AuthenticatedUser actor,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      InfoVersion current,
      nl.sol.vampiredatabase.info.model.InfoWriteRequest request) {
    AggregateTarget personTarget = new AggregateTarget("person", personEntityId);
    VersioningContext context =
        changeSetRepository.create(tx, historyGroup.ensure(tx, actor.id()), Set.of(personTarget), personTarget);
    infoRepository.markNotCurrent(tx, current.id());
    metadataRepository.closeActive(tx, "info", current.id(), context);
    UUID versionId = infoRepository.insertVersion(tx, current.entityId(), request);
    metadataRepository.create(tx, "info", versionId, context);
  }

  private void deleteInfoVersion(
      DSLContext tx,
      AuthenticatedUser actor,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      InfoVersion current,
      Set<UUID> grantedTags) {
    securityTagAccessService.requireAccess(
        actor,
        current.lastEdit().userId(),
        current.indexDataSecurityId(),
        current.privacyInd(),
        grantedTags);
    AggregateTarget personTarget = new AggregateTarget("person", personEntityId);
    VersioningContext context =
        changeSetRepository.create(tx, historyGroup.ensure(tx, actor.id()), Set.of(personTarget), personTarget);
    infoRepository.markNotCurrent(tx, current.id());
    metadataRepository.closeActive(tx, "info", current.id(), context);
  }

  private void createTagVersion(
      DSLContext tx,
      AuthenticatedUser actor,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      nl.sol.vampiredatabase.tag.model.TagWriteRequest request) {
    VersioningContext context =
        changeSetRepository.create(
            tx,
            historyGroup.ensure(tx, actor.id()),
            tagRollbackTargets(tx, personEntityId, null, request),
            new AggregateTarget("person", personEntityId));
    UUID entityId = UUID.randomUUID();
    UUID versionId = tagRepository.insertVersion(tx, entityId, request);
    metadataRepository.create(tx, "tag", versionId, context);
  }

  private void updateTagVersion(
      DSLContext tx,
      AuthenticatedUser actor,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      TagVersion current,
      nl.sol.vampiredatabase.tag.model.TagWriteRequest request) {
    VersioningContext context =
        changeSetRepository.create(
            tx,
            historyGroup.ensure(tx, actor.id()),
            tagRollbackTargets(tx, personEntityId, current, request),
            new AggregateTarget("person", personEntityId));
    tagRepository.markNotCurrent(tx, current.id());
    metadataRepository.closeActive(tx, "tag", current.id(), context);
    UUID versionId = tagRepository.insertVersion(tx, current.entityId(), request);
    metadataRepository.create(tx, "tag", versionId, context);
  }

  private void deleteTagVersion(
      DSLContext tx,
      AuthenticatedUser actor,
      HistoryGroupHolder historyGroup,
      UUID personEntityId,
      TagVersion current,
      Set<UUID> grantedTags) {
    securityTagAccessService.requireAccess(
        actor,
        current.lastEdit().userId(),
        current.indexDataSecurityId(),
        current.privacyInd(),
        grantedTags);
    VersioningContext context =
        changeSetRepository.create(
            tx,
            historyGroup.ensure(tx, actor.id()),
            tagRollbackTargets(tx, personEntityId, current, null),
            new AggregateTarget("person", personEntityId));
    tagRepository.markNotCurrent(tx, current.id());
    metadataRepository.closeActive(tx, "tag", current.id(), context);
  }

  private Set<AggregateTarget> tagRollbackTargets(
      DSLContext tx,
      UUID personEntityId,
      TagVersion current,
      nl.sol.vampiredatabase.tag.model.TagWriteRequest request) {
    LinkedHashSet<AggregateTarget> rollbackTargets = new LinkedHashSet<>();
    rollbackTargets.add(new AggregateTarget("person", personEntityId));

    if (current != null && current.relatedTagId() != null) {
      tagRepository
          .findRelatedPersonEntityId(tx, current.relatedTagId())
          .ifPresent(relatedPerson -> rollbackTargets.add(new AggregateTarget("person", relatedPerson)));
    }
    if (request != null && request.relatedTagId() != null) {
      tagRepository
          .findRelatedPersonEntityId(tx, request.relatedTagId())
          .ifPresent(relatedPerson -> rollbackTargets.add(new AggregateTarget("person", relatedPerson)));
    }

    return rollbackTargets;
  }

  private boolean isUnchanged(
      InfoVersion current, nl.sol.vampiredatabase.info.model.InfoWriteRequest request) {
    return Objects.equals(current.indexId(), request.indexId())
        && Objects.equals(current.value(), request.value())
        && Objects.equals(current.personId(), request.personId())
        && Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd();
  }

  private boolean isUnchanged(
      TagVersion current, nl.sol.vampiredatabase.tag.model.TagWriteRequest request) {
    return Objects.equals(current.indexId(), request.indexId())
        && Objects.equals(current.personId(), request.personId())
        && Objects.equals(current.relatedTagId(), request.relatedTagId())
        && Objects.equals(current.relatedIndexTagId(), request.relatedIndexTagId())
        && Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd();
  }

  private List<InfoWriteRequest> safeInfos(PersonWriteRequest request) {
    if (request == null || request.getInfos() == null) {
      return List.of();
    }
    return new ArrayList<>(request.getInfos());
  }

  private List<nl.sol.vampiredatabase.generated.model.TagWriteRequest> safeTags(PersonWriteRequest request) {
    if (request == null || request.getTags() == null) {
      return List.of();
    }
    return new ArrayList<>(request.getTags());
  }

  private java.util.Optional<UUID> resolvePersonEntityId(DSLContext tx, UUID personReference) {
    if (personReference == null) {
      return java.util.Optional.empty();
    }
    if (personRepository.existsCurrentByEntityId(tx, personReference)) {
      return java.util.Optional.of(personReference);
    }
    return personRepository.findEntityIdByVersionId(tx, personReference);
  }

  private java.util.Optional<UUID> resolveTagEntityId(DSLContext tx, UUID tagReference) {
    if (tagReference == null) {
      return java.util.Optional.empty();
    }
    if (tagRepository.existsCurrentByEntityId(tx, tagReference)) {
      return java.util.Optional.of(tagReference);
    }
    return tagRepository.findEntityIdByVersionId(tx, tagReference);
  }

  private void requireWritePermission(AuthenticatedUser actor) {
    if (!securityTagAccessService.hasAnyPermission(actor, "Write", "Admin")) {
      throw new SecurityException("User cannot edit people");
    }
  }

  private final class HistoryGroupHolder {
    private HistoryGroupContext context;

    private HistoryGroupContext ensure(DSLContext tx, UUID actorUserId) {
      if (context == null) {
        context = changeSetRepository.createHistoryGroup(tx, actorUserId);
      }
      return context;
    }
  }
}
