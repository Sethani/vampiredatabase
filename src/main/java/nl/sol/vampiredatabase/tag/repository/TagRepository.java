package nl.sol.vampiredatabase.tag.repository;

import static nl.sol.vampiredatabase.jooq.Tables.METADATA;
import static nl.sol.vampiredatabase.jooq.Tables.TAG;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.common.versioning.AbstractSecuredVersionedTableRepository;
import nl.sol.vampiredatabase.common.versioning.VersionedInsertSpec;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.model.TagWriteRequest;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class TagRepository
    extends AbstractSecuredVersionedTableRepository<TagVersion, TagWriteRequest> {

  private static final Field<UUID> ENTITY_ID_FIELD = uuidField("tag", "entity_id");
  private static final Field<UUID> PERSON_ENTITY_ID_FIELD = uuidField("tag", "person_entity_id");
  private static final Field<UUID> INDEX_ID_FIELD = uuidField("tag", "index_id");
  private static final Field<UUID> RELATED_TAG_ENTITY_ID_FIELD =
      uuidField("tag", "related_tag_entity_id");
  private static final Field<UUID> RELATED_INDEX_TAG_ID_FIELD =
      uuidField("tag", "related_index_tag_id");
  private static final Field<Boolean> STATUS_CURRENT_IND_FIELD =
      booleanField("tag", "status_current_ind");
  private static final Field<UUID> RELATED_PERSON_ENTITY_ID_FIELD =
      DSL.field(DSL.name("related_tag", "person_entity_id"), SQLDataType.UUID);

  public TagRepository(VersionedMetadataQuery versionedMetadataQuery) {
    super(
        versionedMetadataQuery,
        "tag",
        TAG,
        TAG.ID,
        ENTITY_ID_FIELD,
        TAG.CURRENT_IND,
        TAG.PRIVACY_IND);
  }

  @Override
  protected VersionedInsertSpec insertSpec(UUID versionId, UUID entityId, TagWriteRequest request) {
    return new VersionedInsertSpec(
        TAG,
        new Field<?>[] {
          TAG.ID,
          uuidField("entity_id"),
          INDEX_ID_FIELD,
          PERSON_ENTITY_ID_FIELD,
          RELATED_TAG_ENTITY_ID_FIELD,
          RELATED_INDEX_TAG_ID_FIELD,
          TAG.INDEX_DATA_SECURITY_ID,
          TAG.PRIVACY_IND,
          STATUS_CURRENT_IND_FIELD,
          TAG.CURRENT_IND
        },
        new Object[] {
          versionId,
          entityId,
          request.indexId(),
          request.personId(),
          request.relatedTagId(),
          request.relatedIndexTagId(),
          request.indexDataSecurityId(),
          request.privacyInd(),
          request.currentInd(),
          true
        });
  }

  @Override
  protected Field<?>[] selectFields() {
    return versionedSelectFields(
        TAG.ID,
        ENTITY_ID_FIELD,
        INDEX_ID_FIELD,
        PERSON_ENTITY_ID_FIELD,
        RELATED_TAG_ENTITY_ID_FIELD,
        RELATED_INDEX_TAG_ID_FIELD,
        TAG.INDEX_DATA_SECURITY_ID,
        TAG.PRIVACY_IND,
        STATUS_CURRENT_IND_FIELD,
        TAG.CURRENT_IND);
  }

  @Override
  protected TagVersion mapRecord(Record record) {
    var lastEdit = lastEdit(record);
    return new TagVersion(
        record.get(TAG.ID),
        record.get(ENTITY_ID_FIELD),
        lastEdit,
        nextEdit(record),
        isFirst(record),
        record.get(INDEX_ID_FIELD),
        record.get(PERSON_ENTITY_ID_FIELD),
        record.get(RELATED_TAG_ENTITY_ID_FIELD),
        record.get(RELATED_INDEX_TAG_ID_FIELD),
        record.get(TAG.INDEX_DATA_SECURITY_ID),
        Boolean.TRUE.equals(record.get(TAG.PRIVACY_IND)),
        Boolean.TRUE.equals(record.get(STATUS_CURRENT_IND_FIELD)),
        Boolean.TRUE.equals(record.get(TAG.CURRENT_IND)));
  }

  public List<TagVersion> findCurrentByPersonId(org.jooq.DSLContext dsl, UUID personId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(TAG)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("tag"))
        .and(METADATA.ITEM_ID.eq(TAG.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PERSON_ENTITY_ID_FIELD.eq(personId))
        .and(TAG.CURRENT_IND.eq(true))
        .and(TAG.PRIVACY_IND.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<TagVersion> findByPersonIdAt(
      org.jooq.DSLContext dsl, UUID personId, OffsetDateTime timestamp, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(TAG)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("tag"))
        .and(METADATA.ITEM_ID.eq(TAG.ID))
        .and(METADATA.SEEN_FROM.le(timestamp))
        .and(METADATA.SEEN_UNTIL.gt(timestamp))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PERSON_ENTITY_ID_FIELD.eq(personId))
        .and(TAG.PRIVACY_IND.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<TagVersion> findAllByPersonId(org.jooq.DSLContext dsl, UUID personId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(TAG)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("tag"))
        .and(METADATA.ITEM_ID.eq(TAG.ID))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PERSON_ENTITY_ID_FIELD.eq(personId))
        .and(TAG.PRIVACY_IND.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<TagVersion> findAllCurrent(org.jooq.DSLContext dsl, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(TAG)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("tag"))
        .and(METADATA.ITEM_ID.eq(TAG.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(TAG.CURRENT_IND.eq(true))
        .and(TAG.PRIVACY_IND.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(PERSON_ENTITY_ID_FIELD.asc(), METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<TagVersion> findCurrentByRelatedTagId(
      org.jooq.DSLContext dsl, UUID relatedTagId, UUID callerUserId) {
    return findCurrentByRelation(dsl, RELATED_TAG_ENTITY_ID_FIELD, relatedTagId, callerUserId);
  }

  public List<TagVersion> findCurrentByRelatedTagIdAnyAccess(org.jooq.DSLContext dsl, UUID relatedTagId) {
    return dsl.select(selectFields())
        .from(TAG)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("tag"))
        .and(METADATA.ITEM_ID.eq(TAG.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(RELATED_TAG_ENTITY_ID_FIELD.eq(relatedTagId))
        .and(TAG.CURRENT_IND.eq(true))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<TagVersion> findByRelatedTagIdAt(
      org.jooq.DSLContext dsl, UUID relatedTagId, OffsetDateTime timestamp, UUID callerUserId) {
    return findByRelationAt(dsl, RELATED_TAG_ENTITY_ID_FIELD, relatedTagId, timestamp, callerUserId);
  }

  public Optional<TagVersion> findCurrentByPersonEntityAndIndexId(
      org.jooq.DSLContext dsl, UUID personEntityId, UUID indexId) {
    Record record =
        dsl.select(selectFields())
            .from(TAG)
            .join(METADATA)
            .on(METADATA.ITEM_TYPE.eq("tag"))
            .and(METADATA.ITEM_ID.eq(TAG.ID))
            .and(METADATA.SEEN_UNTIL.eq(openEnded()))
            .leftJoin(lastEditUser())
            .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
            .leftJoin(nextEditUser())
            .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
            .where(PERSON_ENTITY_ID_FIELD.eq(personEntityId))
            .and(INDEX_ID_FIELD.eq(indexId))
            .and(TAG.CURRENT_IND.eq(true))
            .orderBy(METADATA.SEEN_FROM.desc())
            .fetchOne();

    return Optional.ofNullable(record).map(this::mapRecord);
  }

  public List<TagVersion> findCurrentByPersonIdAnyAccess(org.jooq.DSLContext dsl, UUID personId) {
    return dsl.select(selectFields())
        .from(TAG)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("tag"))
        .and(METADATA.ITEM_ID.eq(TAG.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PERSON_ENTITY_ID_FIELD.eq(personId))
        .and(TAG.CURRENT_IND.eq(true))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public Optional<TagVersion> findByVersionId(org.jooq.DSLContext dsl, UUID versionId) {
    Record record =
        dsl.select(selectFields())
            .from(TAG)
            .join(METADATA)
            .on(METADATA.ITEM_TYPE.eq("tag"))
            .and(METADATA.ITEM_ID.eq(TAG.ID))
            .leftJoin(lastEditUser())
            .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
            .leftJoin(nextEditUser())
            .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
            .where(TAG.ID.eq(versionId))
            .fetchOne();

    return Optional.ofNullable(record).map(this::mapRecord);
  }

  public Optional<UUID> findEntityIdByVersionId(org.jooq.DSLContext dsl, UUID versionId) {
    return Optional.ofNullable(
        dsl.select(ENTITY_ID_FIELD).from(TAG).where(TAG.ID.eq(versionId)).fetchOne(ENTITY_ID_FIELD));
  }

  public boolean existsCurrentByEntityId(org.jooq.DSLContext dsl, UUID entityId) {
    return dsl.fetchExists(TAG, ENTITY_ID_FIELD.eq(entityId).and(TAG.CURRENT_IND.eq(true)));
  }

  public Optional<UUID> findRelatedPersonEntityId(org.jooq.DSLContext dsl, UUID relatedTagVersionId) {
    return Optional.ofNullable(
        dsl.select(RELATED_PERSON_ENTITY_ID_FIELD)
            .from(TAG.as("related_tag"))
            .where(DSL.field(DSL.name("related_tag", "entity_id"), SQLDataType.UUID).eq(relatedTagVersionId))
            .fetchOne(RELATED_PERSON_ENTITY_ID_FIELD));
  }

  public Optional<UUID> findRelatedPersonEntityIdAt(
      org.jooq.DSLContext dsl, UUID relatedTagEntityId, OffsetDateTime timestamp) {
    Field<UUID> relatedTagEntityField = DSL.field(DSL.name("related_tag", "entity_id"), SQLDataType.UUID);
    Field<UUID> relatedTagVersionField = DSL.field(DSL.name("related_tag", "id"), SQLDataType.UUID);

    return Optional.ofNullable(
        dsl.select(RELATED_PERSON_ENTITY_ID_FIELD)
            .from(TAG.as("related_tag"))
            .join(METADATA)
            .on(METADATA.ITEM_TYPE.eq("tag"))
            .and(METADATA.ITEM_ID.eq(relatedTagVersionField))
            .and(METADATA.SEEN_FROM.le(timestamp))
            .and(METADATA.SEEN_UNTIL.gt(timestamp))
            .where(relatedTagEntityField.eq(relatedTagEntityId))
            .orderBy(METADATA.SEEN_FROM.desc())
            .fetchOne(RELATED_PERSON_ENTITY_ID_FIELD));
  }


}
