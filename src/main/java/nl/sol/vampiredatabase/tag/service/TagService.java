package nl.sol.vampiredatabase.tag.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.AggregateTarget;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.HistoryGroupContext;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.metadata.VersioningContext;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.indextag.model.IndexTagDefinition;
import nl.sol.vampiredatabase.indextag.repository.IndexTagRepository;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.model.TagWriteRequest;
import nl.sol.vampiredatabase.tag.repository.TagRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class TagService extends AbstractVersionedService<TagVersion, TagWriteRequest> {

  private final DSLContext dsl;
  private final TagRepository tagRepository;
  private final MetadataRepository metadataRepository;
  private final SecurityTagAccessService securityTagAccessService;
  private final IndexTagRepository indexTagRepository;
  private final PersonRepository personRepository;

  public TagService(
      DSLContext dsl,
      TagRepository tagRepository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService,
      IndexTagRepository indexTagRepository,
      PersonRepository personRepository) {
    super(dsl, tagRepository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.dsl = dsl;
    this.tagRepository = tagRepository;
    this.metadataRepository = metadataRepository;
    this.securityTagAccessService = securityTagAccessService;
    this.indexTagRepository = indexTagRepository;
    this.personRepository = personRepository;
  }

  @Override
  protected String itemType() {
    return "tag";
  }

  @Override
  protected String notFoundMessage() {
    return "Tag not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write tag with requested security";
  }

  @Override
  protected boolean isUnchanged(TagVersion current, TagWriteRequest request) {
    return java.util.Objects.equals(current.indexId(), request.indexId())
        && java.util.Objects.equals(current.personId(), request.personId())
        && java.util.Objects.equals(current.relatedTagId(), request.relatedTagId())
        && java.util.Objects.equals(current.relatedIndexTagId(), request.relatedIndexTagId())
        && java.util.Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd()
        && current.statusCurrentInd() == request.currentInd()
        && request.relatedPersonIds().isEmpty();
  }

  @Override
  public TagVersion create(AuthenticatedUser actor, TagWriteRequest request) {
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = tagRepository.findGrantedSecurityTags(tx, actor.id());
          requireWriteAccess(actor, request, grantedTags);
          HistoryGroupContext historyGroup = createHistoryGroupContext(tx, actor.id());
          if (!request.relatedPersonIds().isEmpty()) {
            return createWithRelatedPeople(tx, actor, request, historyGroup);
          }
          TagWriteRequest normalized = normalizeRequest(tx, actor, request, true, historyGroup);
          VersioningContext context = createTagContext(tx, historyGroup, null, normalized);
          return persist(tx, actor, null, normalized, context);
        });
  }

  @Override
  public TagVersion update(AuthenticatedUser actor, UUID entityId, TagWriteRequest request) {
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          Set<UUID> grantedTags = tagRepository.findGrantedSecurityTags(tx, actor.id());
          TagVersion current =
              tagRepository
                  .findCurrentByEntityId(tx, entityId, actor.id())
                  .orElseThrow(() -> new NoSuchElementException(notFoundMessage()));

          securityTagAccessService.requireAccess(
              actor,
              current.lastEdit().userId(),
              current.indexDataSecurityId(),
              current.privacyInd(),
              grantedTags);
          requireWriteAccess(actor, request, grantedTags);
          if (!request.relatedPersonIds().isEmpty()) {
            throw new IllegalArgumentException(
                "Bulk related-person creation is only supported during tag creation");
          }
          HistoryGroupContext historyGroup = createHistoryGroupContext(tx, actor.id());
          TagWriteRequest normalized = normalizeRequest(tx, actor, request, true, historyGroup);
          VersioningContext context = createTagContext(tx, historyGroup, current, normalized);
          return persist(tx, actor, current, normalized, context);
        });
  }

  private TagVersion createWithRelatedPeople(
      DSLContext tx,
      AuthenticatedUser actor,
      TagWriteRequest request,
      HistoryGroupContext historyGroup) {
    if (request.relatedPersonId() != null
        || request.relatedTagId() != null
        || request.relatedIndexTagId() != null) {
      throw new IllegalArgumentException(
          "Bulk related-person creation cannot be combined with direct relation fields");
    }

    IndexTagDefinition indexTag =
        indexTagRepository
            .findById(tx, request.indexId())
            .orElseThrow(() -> new NoSuchElementException("Index tag not found"));
    if (indexTag.relatedIndexTagId() == null) {
      throw new IllegalArgumentException(
          "Bulk related-person creation is only supported for tags with a related tag counterpart");
    }

    UUID ownerPersonEntityId =
        resolvePersonEntityId(tx, request.personId())
            .orElseThrow(() -> new NoSuchElementException("Person not found"));
    TagWriteRequest ownerRequest =
        new TagWriteRequest(
            request.indexId(),
            ownerPersonEntityId,
            null,
            null,
            null,
            request.indexDataSecurityId(),
            request.privacyInd(),
            request.currentInd());
    VersioningContext ownerContext =
        createVersioningContext(
            tx,
            historyGroup,
            Set.of(new AggregateTarget("person", ownerPersonEntityId)),
            new AggregateTarget("person", ownerPersonEntityId));
    TagVersion ownerCurrent =
        tagRepository
            .findCurrentByPersonEntityAndIndexId(tx, ownerPersonEntityId, request.indexId())
            .orElse(null);
    TagVersion ownerTag = persist(tx, actor, ownerCurrent, ownerRequest, ownerContext);

    List<UUID> relatedPersonIds = List.copyOf(new LinkedHashSet<>(request.relatedPersonIds()));
    for (UUID relatedPersonId : relatedPersonIds) {
      UUID relatedPersonEntityId =
          resolvePersonEntityId(tx, relatedPersonId)
              .orElseThrow(() -> new NoSuchElementException("Related person not found"));
      TagWriteRequest childRequest =
          new TagWriteRequest(
              indexTag.relatedIndexTagId(),
              relatedPersonEntityId,
              null,
              null,
              ownerPersonEntityId,
              request.indexDataSecurityId(),
              request.privacyInd(),
              request.currentInd());
      TagWriteRequest normalizedChild =
          normalizeRequest(tx, actor, childRequest, true, historyGroup);
      VersioningContext childContext =
          createVersioningContext(
              tx,
              historyGroup,
              Set.of(
                  new AggregateTarget("person", ownerPersonEntityId),
                  new AggregateTarget("person", relatedPersonEntityId)),
              new AggregateTarget("person", relatedPersonEntityId));
      TagVersion currentChild =
          tagRepository
              .findCurrentByPersonEntityAndIndexId(
                  tx, relatedPersonEntityId, indexTag.relatedIndexTagId())
              .orElse(null);
      persist(tx, actor, currentChild, normalizedChild, childContext);
    }

    return ownerTag;
  }

  private void requireWriteAccess(
      AuthenticatedUser actor, TagWriteRequest request, Set<UUID> grantedTags) {
    if (!securityTagAccessService.canAccess(
        actor, actor.id(), request.indexDataSecurityId(), request.privacyInd(), grantedTags)) {
      throw new SecurityException(writeDeniedMessage());
    }
  }

  private TagWriteRequest normalizeRequest(
      DSLContext tx,
      AuthenticatedUser actor,
      TagWriteRequest request,
      boolean resolveRequiredRelations,
      HistoryGroupContext historyGroup) {
    if (!request.relatedPersonIds().isEmpty()) {
      throw new IllegalArgumentException(
          "Bulk related-person creation must be handled before normalization");
    }

    IndexTagDefinition indexTag =
        indexTagRepository
            .findById(tx, request.indexId())
            .orElseThrow(() -> new NoSuchElementException("Index tag not found"));
    UUID ownerPersonEntityId =
        resolvePersonEntityId(tx, request.personId())
            .orElseThrow(() -> new NoSuchElementException("Person not found"));

    if (request.relatedTagId() != null && request.relatedIndexTagId() != null) {
      throw new IllegalArgumentException(
          "A tag can point to either a related tag or a related index tag");
    }

    UUID relatedTagId = request.relatedTagId();
    UUID relatedIndexTagId = request.relatedIndexTagId();

    if (!resolveRequiredRelations) {
      return new TagWriteRequest(
          request.indexId(),
          ownerPersonEntityId,
          relatedTagId,
          relatedIndexTagId,
          null,
          request.indexDataSecurityId(),
          request.privacyInd(),
          request.currentInd(),
          List.of());
    }

    if (indexTag.relatedCategoryId() != null) {
      if (request.relatedPersonId() != null || request.relatedTagId() != null) {
        throw new IllegalArgumentException(
            "Selected tag accepts only a related index tag when a relation is provided");
      }
      if (request.relatedIndexTagId() != null) {
        IndexTagDefinition relatedIndex =
            indexTagRepository
                .findById(tx, request.relatedIndexTagId())
                .orElseThrow(() -> new NoSuchElementException("Related index tag not found"));
        if (!indexTag.relatedCategoryId().equals(relatedIndex.categoryId())) {
          throw new IllegalArgumentException(
              "Selected related index tag is not in the configured category");
        }
      }
      relatedTagId = null;
      relatedIndexTagId = request.relatedIndexTagId();
    } else if (indexTag.relatedIndexTagId() != null) {
      if (request.relatedIndexTagId() != null) {
        throw new IllegalArgumentException(
            "Selected tag accepts only a related tag when a relation is provided");
      }
      if (request.relatedTagId() != null || request.relatedPersonId() != null) {
        relatedTagId = resolveRelatedTagId(tx, actor, indexTag, request, historyGroup);
      } else {
        relatedTagId = null;
      }
      relatedIndexTagId = null;
    } else if (request.relatedPersonId() != null) {
      throw new IllegalArgumentException(
          "A related person can only be used to resolve a related tag");
    }

    return new TagWriteRequest(
        request.indexId(),
        ownerPersonEntityId,
        relatedTagId,
        relatedIndexTagId,
        null,
        request.indexDataSecurityId(),
        request.privacyInd(),
        request.currentInd(),
        List.of());
  }

  private UUID resolveRelatedTagId(
      DSLContext tx,
      AuthenticatedUser actor,
      IndexTagDefinition indexTag,
      TagWriteRequest request,
      HistoryGroupContext historyGroup) {
    if (request.relatedTagId() != null) {
      UUID relatedTagEntityId =
          resolveTagEntityId(tx, request.relatedTagId())
              .orElseThrow(() -> new NoSuchElementException("Related tag not found"));
      TagVersion relatedTag =
          tagRepository
              .findCurrentByEntityId(tx, relatedTagEntityId, actor.id())
              .orElseThrow(() -> new NoSuchElementException("Related tag not found"));
      if (!indexTag.relatedIndexTagId().equals(relatedTag.indexId())) {
        throw new IllegalArgumentException(
            "Selected related tag does not match the required index tag");
      }
      return relatedTag.entityId();
    }

    if (request.relatedPersonId() == null) {
      throw new IllegalArgumentException("A related person is required to resolve the related tag");
    }

    UUID relatedPersonEntityId =
        resolvePersonEntityId(tx, request.relatedPersonId())
            .orElseThrow(() -> new NoSuchElementException("Related person not found"));

    return tagRepository
        .findCurrentByPersonEntityAndIndexId(
            tx, relatedPersonEntityId, indexTag.relatedIndexTagId())
        .map(TagVersion::entityId)
        .orElseGet(
            () ->
                createImplicitParentTag(
                    tx,
                    actor,
                    indexTag.relatedIndexTagId(),
                    request,
                    historyGroup,
                    relatedPersonEntityId));
  }

  private UUID createImplicitParentTag(
      DSLContext tx,
      AuthenticatedUser actor,
      UUID indexId,
      TagWriteRequest request,
      HistoryGroupContext historyGroup,
      UUID relatedPersonEntityId) {
    TagWriteRequest parentRequest =
        new TagWriteRequest(
            indexId,
            relatedPersonEntityId,
            null,
            null,
            null,
            request.indexDataSecurityId(),
            request.privacyInd());
    TagWriteRequest normalizedParent =
        normalizeRequest(tx, actor, parentRequest, false, historyGroup);
    VersioningContext context =
        createVersioningContext(
            tx,
            historyGroup,
            Set.of(new AggregateTarget("person", relatedPersonEntityId)),
            new AggregateTarget("person", relatedPersonEntityId));
    UUID entityId = UUID.randomUUID();
    UUID versionId = tagRepository.insertVersion(tx, entityId, normalizedParent);
    metadataRepository.create(tx, itemType(), versionId, context);
    return entityId;
  }

  private TagVersion persist(
      DSLContext tx,
      AuthenticatedUser actor,
      TagVersion current,
      TagWriteRequest normalized,
      VersioningContext context) {
    if (current != null) {
      if (isUnchanged(current, normalized)) {
        return current;
      }

      tagRepository.markNotCurrent(tx, current.id());
      metadataRepository.closeActive(tx, itemType(), current.id(), context);

      UUID versionId = tagRepository.insertVersion(tx, current.entityId(), normalized);
      metadataRepository.create(tx, itemType(), versionId, context);
      return tagRepository.findCurrentByEntityId(tx, current.entityId(), actor.id()).orElseThrow();
    }

    UUID entityId = UUID.randomUUID();
    UUID versionId = tagRepository.insertVersion(tx, entityId, normalized);
    metadataRepository.create(tx, itemType(), versionId, context);
    return tagRepository.findCurrentByEntityId(tx, entityId, actor.id()).orElseThrow();
  }

  @Override
  protected Set<AggregateTarget> rollbackTargets(
      DSLContext tx, UUID entityId, TagVersion current, TagWriteRequest request) {
    Set<AggregateTarget> rollbackTargets = new LinkedHashSet<>();
    addOwnerPersonTarget(tx, rollbackTargets, current == null ? null : current.personId());
    addOwnerPersonTarget(
        tx,
        rollbackTargets,
        request == null ? null : resolvePersonEntityId(tx, request.personId()).orElse(null));
    addRelatedPersonTarget(tx, rollbackTargets, current == null ? null : current.relatedTagId());
    addRelatedPersonTarget(
        tx,
        rollbackTargets,
        request == null ? null : resolveTagEntityId(tx, request.relatedTagId()).orElse(null));
    addOwnerPersonTarget(
        tx,
        rollbackTargets,
        request == null ? null : resolvePersonEntityId(tx, request.relatedPersonId()).orElse(null));
    return rollbackTargets;
  }

  @Override
  protected AggregateTarget changeSetOwner(
      DSLContext tx, UUID entityId, TagVersion current, TagWriteRequest request) {
    if (request != null && request.personId() != null) {
      return resolvePersonEntityId(tx, request.personId())
          .map(personEntityId -> new AggregateTarget("person", personEntityId))
          .orElse(null);
    }
    if (current != null) {
      return new AggregateTarget("person", current.personId());
    }
    return null;
  }

  private VersioningContext createTagContext(
      DSLContext tx,
      HistoryGroupContext historyGroup,
      TagVersion current,
      TagWriteRequest normalized) {
    return createVersioningContext(
        tx,
        historyGroup,
        rollbackTargets(tx, current == null ? null : current.entityId(), current, normalized),
        changeSetOwner(tx, current == null ? null : current.entityId(), current, normalized));
  }

  private void addOwnerPersonTarget(
      DSLContext tx, Set<AggregateTarget> rollbackTargets, UUID personEntityId) {
    if (personEntityId == null) {
      return;
    }
    rollbackTargets.add(new AggregateTarget("person", personEntityId));
  }

  private void addRelatedPersonTarget(
      DSLContext tx, Set<AggregateTarget> rollbackTargets, UUID relatedTagEntityId) {
    if (relatedTagEntityId == null) {
      return;
    }
    tagRepository
        .findRelatedPersonEntityId(tx, relatedTagEntityId)
        .ifPresent(
            personEntityId -> rollbackTargets.add(new AggregateTarget("person", personEntityId)));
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
}
