package nl.sol.vampiredatabase.api.mapper;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AdminUserAccess;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.model.UserProfile;
import nl.sol.vampiredatabase.generated.model.AdminIndexBoonResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexCategoryResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexEventResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexInfoResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexLanguageResponse;
import nl.sol.vampiredatabase.generated.model.AdminIndexTagResponse;
import nl.sol.vampiredatabase.generated.model.AdminPingResponse;
import nl.sol.vampiredatabase.generated.model.AdminUserAccessResponse;
import nl.sol.vampiredatabase.generated.model.AuthResponse;
import nl.sol.vampiredatabase.generated.model.CurrentUserResponse;
import nl.sol.vampiredatabase.generated.model.HealthResponse;
import nl.sol.vampiredatabase.generated.model.HistoricalInfo;
import nl.sol.vampiredatabase.generated.model.HistoricalPerson;
import nl.sol.vampiredatabase.generated.model.HistoricalPersonRelation;
import nl.sol.vampiredatabase.generated.model.HistoricalTag;
import nl.sol.vampiredatabase.generated.model.HistoricalTagTarget;
import nl.sol.vampiredatabase.generated.model.Info;
import nl.sol.vampiredatabase.generated.model.LanguageOption;
import nl.sol.vampiredatabase.generated.model.Person;
import nl.sol.vampiredatabase.generated.model.PersonRelation;
import nl.sol.vampiredatabase.generated.model.PersonSearchLayoutResponse;
import nl.sol.vampiredatabase.generated.model.PersonSort;
import nl.sol.vampiredatabase.generated.model.ReferenceOption;
import nl.sol.vampiredatabase.generated.model.SortDirection;
import nl.sol.vampiredatabase.generated.model.Tag;
import nl.sol.vampiredatabase.generated.model.TagTarget;
import nl.sol.vampiredatabase.generated.model.UserResponse;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategory;
import nl.sol.vampiredatabase.indexevent.model.IndexEvent;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexlanguage.model.IndexLanguage;
import nl.sol.vampiredatabase.indextag.model.IndexTagDefinition;
import nl.sol.vampiredatabase.info.model.EnrichedInfo;
import nl.sol.vampiredatabase.info.model.InfoView;
import nl.sol.vampiredatabase.person.model.EnrichedPerson;
import nl.sol.vampiredatabase.person.model.PersonView;
import nl.sol.vampiredatabase.person.service.PersonDisplayNameService;
import nl.sol.vampiredatabase.searchlayout.model.PersonSearchLayout;
import nl.sol.vampiredatabase.searchlayout.model.PersonSearchLayoutSort;
import nl.sol.vampiredatabase.tag.model.EnrichedTag;
import nl.sol.vampiredatabase.tag.model.TagView;

@ApplicationScoped
public class ApiModelMapper {

  private final PersonDisplayNameService personDisplayNameService;

  public ApiModelMapper(PersonDisplayNameService personDisplayNameService) {
    this.personDisplayNameService = personDisplayNameService;
  }

  public AuthResponse toAuthResponse(
      String accessToken, long expiresInSeconds, AuthenticatedUser user) {
    return new AuthResponse()
        .accessToken(accessToken)
        .tokenType("Bearer")
        .expiresInSeconds(Math.toIntExact(expiresInSeconds))
        .user(toCurrentUserResponse(user));
  }

  public CurrentUserResponse toCurrentUserResponse(AuthenticatedUser user) {
    return new CurrentUserResponse()
        .id(user.id())
        .username(user.username())
        .displayName(user.displayName())
        .languageId(user.languageId())
        .personEntityId(user.personEntityId())
        .stylesheet(user.stylesheet())
        .active(user.active())
        .permissions(user.permissions().stream().sorted().toList());
  }

  public HealthResponse toHealthResponse(String status, String service) {
    return new HealthResponse().status(status).service(service);
  }

  public UserResponse toUserResponse(UserProfile user) {
    return new UserResponse()
        .id(user.id())
        .username(user.username())
        .displayName(user.displayName())
        .email(user.email())
        .languageId(user.languageId())
        .personEntityId(user.personEntityId())
        .escapeWebsite(user.escapeWebsite())
        .stylesheet(user.stylesheet())
        .active(user.active());
  }

  public AdminUserAccessResponse toAdminUserAccessResponse(AdminUserAccess access) {
    return new AdminUserAccessResponse()
        .user(toUserResponse(access.user()))
        .permissions(access.permissions().stream().sorted().toList())
        .dataSecurityIds(access.dataSecurityIds().stream().sorted().toList());
  }

  public AdminPingResponse toAdminPingResponse(Map<String, String> values) {
    return new AdminPingResponse().message(values.get("message"));
  }

  public AdminIndexInfoResponse toAdminIndexInfoResponse(IndexInfo indexInfo) {
    return new AdminIndexInfoResponse()
        .id(indexInfo.id())
        .name(indexInfo.name())
        .indexDataSecurityId(indexInfo.indexDataSecurityId())
        .baseInfo(indexInfo.baseInfo())
        .viewOrder(indexInfo.viewOrder());
  }

  public AdminIndexCategoryResponse toAdminIndexCategoryResponse(IndexCategory category) {
    return new AdminIndexCategoryResponse()
        .id(category.id())
        .name(category.name())
        .indexDataSecurityId(category.indexDataSecurityId())
        .menu(category.menu())
        .viewOrder(category.viewOrder());
  }

  public AdminIndexTagResponse toAdminIndexTagResponse(IndexTagDefinition tag) {
    return new AdminIndexTagResponse()
        .id(tag.id())
        .name(tag.name())
        .badgeFilename(tag.badgeFilename())
        .parentTagId(tag.parentTagId())
        .relatedIndexTagId(tag.relatedIndexTagId())
        .relatedCategoryId(tag.relatedCategoryId())
        .categoryId(tag.categoryId())
        .indexDataSecurityId(tag.indexDataSecurityId())
        .rankPoints((int) tag.rankPoints())
        .viewOrder(tag.viewOrder());
  }

  public AdminIndexEventResponse toAdminIndexEventResponse(IndexEvent event) {
    return new AdminIndexEventResponse()
        .id(event.id())
        .name(event.name())
        .defaultAddress(event.defaultAddress())
        .defaultDomainId(event.defaultDomainId())
        .defaultHostTitleId(event.defaultHostTitleId())
        .xp((int) event.xp());
  }

  public AdminIndexBoonResponse toAdminIndexBoonResponse(IndexBoon boon) {
    return new AdminIndexBoonResponse()
        .id(boon.id())
        .name(boon.name())
        .size(boon.size() == null ? null : boon.size().intValue());
  }

  public AdminIndexLanguageResponse toAdminIndexLanguageResponse(IndexLanguage language) {
    return new AdminIndexLanguageResponse().id(language.id()).name(language.name());
  }

  public ReferenceOption toReferenceOption(UUID id, String displayName) {
    return new ReferenceOption().id(id).displayName(displayName);
  }

  public LanguageOption toLanguageOption(String id, String displayName) {
    return new LanguageOption().id(id).displayName(displayName);
  }

  public PersonSearchLayoutResponse toPersonSearchLayoutResponse(PersonSearchLayout layout) {
    return new PersonSearchLayoutResponse()
        .id(layout.id())
        .name(layout.name())
        .sharedLayout(layout.sharedLayout())
        .defaultLayout(layout.defaultLayout())
        .globalDefaultLayout(layout.globalDefaultLayout())
        .showBadges(layout.showBadges())
        .infoIndexIds(layout.infoIndexIds())
        .tagCategoryIds(layout.tagCategoryIds())
        .sort(toPersonSort(layout.sort()));
  }

  public Person toPerson(PersonView person) {
    return new Person()
        .id(person.entityId())
        .displayName(personDisplayNameService.displayName(person))
        .level(person.level())
        .indexDataSecurityId(person.indexDataSecurityId())
        .privacyInd(person.privacyInd())
        .infos(person.infos().stream().map(this::toInfo).toList())
        .tags(person.tags().stream().map(this::toTag).toList());
  }

  public nl.sol.vampiredatabase.generated.model.Edit toEdit(
      nl.sol.vampiredatabase.common.metadata.Edit edit) {
    if (edit == null) {
      return null;
    }
    return new nl.sol.vampiredatabase.generated.model.Edit()
        .editedAt(edit.editedAt())
        .userId(edit.userId())
        .username(edit.username())
        .displayName(edit.displayName());
  }

  public HistoricalPerson toHistoricalPerson(EnrichedPerson person) {
    return new HistoricalPerson()
        .id(person.entityId())
        .level(person.level())
        .infos(person.infos().stream().map(this::toHistoricalInfo).toList())
        .tags(person.tags().stream().map(this::toHistoricalTag).toList())
        .lastEdit(toEdit(person.lastEdit()))
        .nextEdit(person.nextEdit().map(this::toEdit).orElse(null))
        .isFirst(person.isFirst());
  }

  public HistoricalPersonRelation toHistoricalPersonRelation(PersonView person) {
    nl.sol.vampiredatabase.common.metadata.Edit lastEdit = person.lastEdit();
    java.util.Optional<nl.sol.vampiredatabase.common.metadata.Edit> nextEdit = person.nextEdit();
    boolean isFirst = person.isFirst();

    if (person instanceof EnrichedPerson enrichedPerson) {
      lastEdit = enrichedPerson.lastEdit();
      nextEdit = enrichedPerson.nextEdit();
      isFirst = enrichedPerson.isFirst();
    }

    return new HistoricalPersonRelation()
        .id(person.entityId())
        .displayName(personDisplayNameService.displayName(person))
        .level(person.level())
        .infos(person.infos().stream().map(this::toHistoricalInfo).toList())
        .tags(person.tags().stream().map(this::toHistoricalTag).toList())
        .lastEdit(toEdit(lastEdit))
        .nextEdit(nextEdit.map(this::toEdit).orElse(null))
        .isFirst(isFirst);
  }

  public HistoricalInfo toHistoricalInfo(InfoView info) {
    boolean wasEdited =
        info instanceof EnrichedInfo enrichedInfo && enrichedInfo.wasEditedInLastRevision();
    return new HistoricalInfo()
        .id(info.entityId())
        .indexId(info.indexId())
        .value(info.value())
        .currentInd(info.currentInd())
        .wasEditedInLastRevision(wasEdited);
  }

  public HistoricalTag toHistoricalTag(TagView tag) {
    boolean wasEdited =
        tag instanceof EnrichedTag enrichedTag && enrichedTag.wasEditedInLastRevision();
    return new HistoricalTag()
        .id(tag.entityId())
        .name(tag.name())
        .currentInd(tag.currentInd())
        .target(toHistoricalTagTarget(tag.target()))
        .children(tag.childTags().stream().map(this::toHistoricalTag).toList())
        .wasEditedInLastRevision(wasEdited);
  }

  public HistoricalTagTarget toHistoricalTagTarget(
      Optional<nl.sol.vampiredatabase.tag.model.TagTarget> target) {
    if (target.isEmpty()) {
      return null;
    }

    nl.sol.vampiredatabase.tag.model.TagTarget value = target.orElseThrow();
    HistoricalTagTarget mapped =
        new HistoricalTagTarget()
            .id(value.id())
            .type(HistoricalTagTarget.TypeEnum.fromValue(value.type()))
            .name(value.name().orElse(null));

    if ("person".equals(value.type())) {
      mapped.person(value.person().map(this::toHistoricalPersonRelation).orElse(null));
    }

    return mapped;
  }

  public PersonRelation toPersonRelation(PersonView person) {
    return new PersonRelation()
        .id(person.entityId())
        .displayName(personDisplayNameService.displayName(person))
        .level(person.level())
        .infos(person.infos().stream().map(this::toInfo).toList())
        .tags(person.tags().stream().map(this::toTag).toList());
  }

  public Info toInfo(InfoView info) {
    return new Info()
        .id(info.entityId())
        .indexId(info.indexId())
        .value(info.value())
        .indexDataSecurityId(info.indexDataSecurityId())
        .currentInd(info.currentInd())
        .privacyInd(info.privacyInd())
        .lastEdit(toEdit(info.lastEdit()));
  }

  public Tag toTag(TagView tag) {
    return new Tag()
        .id(tag.entityId())
        .indexId(tag.indexId())
        .name(tag.name())
        .indexDataSecurityId(tag.indexDataSecurityId())
        .currentInd(tag.currentInd())
        .privacyInd(tag.privacyInd())
        .target(toTagTarget(tag.target()))
        .lastEdit(toEdit(tag.lastEdit()))
        .children(tag.childTags().stream().map(this::toTag).toList());
  }

  public TagTarget toTagTarget(Optional<nl.sol.vampiredatabase.tag.model.TagTarget> target) {
    if (target.isEmpty()) {
      return null;
    }

    nl.sol.vampiredatabase.tag.model.TagTarget value = target.orElseThrow();
    TagTarget mapped =
        new TagTarget()
            .id(value.id())
            .type(TagTarget.TypeEnum.fromValue(value.type()))
            .name(value.name().orElse(null));

    if ("person".equals(value.type())) {
      mapped.person(
          value
              .person()
              .map(this::toPersonRelation)
              .orElseGet(
                  () ->
                      new PersonRelation()
                          .id(value.id())
                          .displayName("Person")
                          .level(0)
                          .infos(java.util.List.of())
                          .tags(java.util.List.of())));
    }

    return mapped;
  }

  private PersonSort toPersonSort(PersonSearchLayoutSort sort) {
    if (sort == null) {
      return null;
    }
    PersonSort mapped = new PersonSort().direction(SortDirection.fromValue(sort.direction()));
    if (sort.personField() != null) {
      mapped.personField(PersonSort.PersonFieldEnum.fromValue(sort.personField()));
    }
    mapped.infoIndexId(sort.infoIndexId());
    mapped.tagCategoryId(sort.tagCategoryId());
    return mapped;
  }
}
