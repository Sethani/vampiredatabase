package nl.sol.vampiredatabase.info.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INFO;
import static nl.sol.vampiredatabase.jooq.Tables.METADATA;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.common.versioning.AbstractSecuredVersionedTableRepository;
import nl.sol.vampiredatabase.common.versioning.VersionedInsertSpec;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.model.InfoWriteRequest;
import org.jooq.Field;
import org.jooq.Record;

@ApplicationScoped
public class InfoRepository
    extends AbstractSecuredVersionedTableRepository<InfoVersion, InfoWriteRequest> {

  private static final Field<UUID> ENTITY_ID_FIELD = uuidField("info", "entity_id");
  private static final Field<UUID> PERSON_ENTITY_ID_FIELD = uuidField("info", "person_entity_id");
  private static final Field<Boolean> STATUS_CURRENT_IND_FIELD = booleanField("info", "status_current_ind");

  public InfoRepository(VersionedMetadataQuery versionedMetadataQuery) {
    super(
        versionedMetadataQuery,
        "info",
        INFO,
        INFO.ID,
        ENTITY_ID_FIELD,
        INFO.CURRENT_IND,
        INFO.PRIVACY_IND);
  }

  @Override
  protected VersionedInsertSpec insertSpec(UUID versionId, UUID entityId, InfoWriteRequest request) {
    return new VersionedInsertSpec(
        INFO,
        new Field<?>[] {
          INFO.ID,
          uuidField("entity_id"),
          INFO.INDEX_ID,
          INFO.VALUE,
          uuidField("person_entity_id"),
          INFO.INDEX_DATA_SECURITY_ID,
          INFO.PRIVACY_IND,
          STATUS_CURRENT_IND_FIELD,
          INFO.CURRENT_IND
        },
        new Object[] {
          versionId,
          entityId,
          request.indexId(),
          request.value(),
          request.personId(),
          request.indexDataSecurityId(),
          request.privacyInd(),
          request.currentInd(),
          true
        });
  }

  @Override
  protected Field<?>[] selectFields() {
    return versionedSelectFields(
        INFO.ID,
        ENTITY_ID_FIELD,
        INFO.INDEX_ID,
        INFO.VALUE,
        PERSON_ENTITY_ID_FIELD,
        INFO.INDEX_DATA_SECURITY_ID,
        INFO.PRIVACY_IND,
        STATUS_CURRENT_IND_FIELD,
        INFO.CURRENT_IND);
  }

  @Override
  protected InfoVersion mapRecord(Record record) {
    var lastEdit = lastEdit(record);
    return new InfoVersion(
        record.get(INFO.ID),
        record.get(ENTITY_ID_FIELD),
        lastEdit,
        nextEdit(record),
        isFirst(record),
        record.get(INFO.INDEX_ID),
        record.get(INFO.VALUE),
        record.get(PERSON_ENTITY_ID_FIELD),
        record.get(INFO.INDEX_DATA_SECURITY_ID),
        Boolean.TRUE.equals(record.get(INFO.PRIVACY_IND)),
        Boolean.TRUE.equals(record.get(STATUS_CURRENT_IND_FIELD)),
        Boolean.TRUE.equals(record.get(INFO.CURRENT_IND)));
  }

  public List<InfoVersion> findCurrentByPersonId(org.jooq.DSLContext dsl, UUID personId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(INFO)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("info"))
        .and(METADATA.ITEM_ID.eq(INFO.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PERSON_ENTITY_ID_FIELD.eq(personId))
        .and(INFO.CURRENT_IND.eq(true))
        .and(INFO.PRIVACY_IND.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<InfoVersion> findByPersonIdAt(
      org.jooq.DSLContext dsl, UUID personId, OffsetDateTime timestamp, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(INFO)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("info"))
        .and(METADATA.ITEM_ID.eq(INFO.ID))
        .and(METADATA.SEEN_FROM.le(timestamp))
        .and(METADATA.SEEN_UNTIL.gt(timestamp))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PERSON_ENTITY_ID_FIELD.eq(personId))
        .and(INFO.PRIVACY_IND.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<InfoVersion> findAllByPersonId(org.jooq.DSLContext dsl, UUID personId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(INFO)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("info"))
        .and(METADATA.ITEM_ID.eq(INFO.ID))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PERSON_ENTITY_ID_FIELD.eq(personId))
        .and(INFO.PRIVACY_IND.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<InfoVersion> findAllCurrent(org.jooq.DSLContext dsl, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(INFO)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("info"))
        .and(METADATA.ITEM_ID.eq(INFO.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(INFO.CURRENT_IND.eq(true))
        .and(INFO.PRIVACY_IND.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(PERSON_ENTITY_ID_FIELD.asc(), METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  public List<InfoVersion> findCurrentByPersonIdAnyAccess(org.jooq.DSLContext dsl, UUID personId) {
    return dsl.select(selectFields())
        .from(INFO)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("info"))
        .and(METADATA.ITEM_ID.eq(INFO.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PERSON_ENTITY_ID_FIELD.eq(personId))
        .and(INFO.CURRENT_IND.eq(true))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }
}
