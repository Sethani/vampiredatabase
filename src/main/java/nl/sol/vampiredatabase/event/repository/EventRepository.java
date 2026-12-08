package nl.sol.vampiredatabase.event.repository;

import static nl.sol.vampiredatabase.jooq.Tables.EVENT;
import static nl.sol.vampiredatabase.jooq.Tables.METADATA;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.common.versioning.AbstractSecuredVersionedTableRepository;
import nl.sol.vampiredatabase.common.versioning.VersionedInsertSpec;
import nl.sol.vampiredatabase.event.model.EventVersion;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;

@ApplicationScoped
public class EventRepository
    extends AbstractSecuredVersionedTableRepository<EventVersion, EventWriteRequest> {

  private static final Field<UUID> ENTITY_ID_FIELD = EVENT.ENTITY_ID;
  private static final Field<UUID> HOST_ENTITY_ID_FIELD = EVENT.HOST_ENTITY_ID;

  public EventRepository(VersionedMetadataQuery versionedMetadataQuery) {
    super(
        versionedMetadataQuery,
        "event",
        EVENT,
        EVENT.ID,
        ENTITY_ID_FIELD,
        EVENT.CURRENT_IND,
        EVENT.PRIVACY_IND);
  }

  @Override
  protected VersionedInsertSpec insertSpec(
      UUID versionId, UUID entityId, EventWriteRequest request) {
    return new VersionedInsertSpec(
        EVENT,
        new Field<?>[] {
          EVENT.ID,
          EVENT.ENTITY_ID,
          EVENT.NAME,
          EVENT.ADDRESS,
          EVENT.EVENT_DATE,
          EVENT.START_TIME,
          EVENT.END_TIME,
          EVENT.DOMAIN_ID,
          HOST_ENTITY_ID_FIELD,
          EVENT.DESCRIPTION,
          EVENT.URL_EN,
          EVENT.URL_DE,
          EVENT.URL_NL,
          EVENT.INDEX_DATA_SECURITY_ID,
          EVENT.PRIVACY_IND,
          EVENT.CURRENT_IND
        },
        new Object[] {
          versionId,
          entityId,
          request.name(),
          request.address(),
          request.eventDate(),
          request.startTime(),
          request.endTime(),
          request.domainId(),
          request.hostId(),
          request.description(),
          request.urlEn(),
          request.urlDe(),
          request.urlNl(),
          request.indexDataSecurityId(),
          request.privacyInd(),
          true
        });
  }

  @Override
  protected Field<?>[] selectFields() {
    return versionedSelectFields(
        EVENT.ID,
        ENTITY_ID_FIELD,
        EVENT.NAME,
        EVENT.ADDRESS,
        EVENT.EVENT_DATE,
        EVENT.START_TIME,
        EVENT.END_TIME,
        EVENT.DOMAIN_ID,
        HOST_ENTITY_ID_FIELD,
        EVENT.DESCRIPTION,
        EVENT.URL_EN,
        EVENT.URL_DE,
        EVENT.URL_NL,
        EVENT.INDEX_DATA_SECURITY_ID,
        EVENT.PRIVACY_IND,
        EVENT.CURRENT_IND);
  }

  @Override
  protected EventVersion mapRecord(Record record) {
    var lastEdit = lastEdit(record);
    return new EventVersion(
        record.get(EVENT.ID),
        record.get(ENTITY_ID_FIELD),
        lastEdit,
        nextEdit(record),
        isFirst(record),
        record.get(EVENT.NAME),
        record.get(EVENT.ADDRESS),
        record.get(EVENT.EVENT_DATE),
        record.get(EVENT.START_TIME),
        record.get(EVENT.END_TIME),
        record.get(EVENT.DOMAIN_ID),
        record.get(HOST_ENTITY_ID_FIELD),
        record.get(EVENT.DESCRIPTION),
        record.get(EVENT.URL_EN),
        record.get(EVENT.URL_DE),
        record.get(EVENT.URL_NL),
        record.get(EVENT.INDEX_DATA_SECURITY_ID),
        Boolean.TRUE.equals(record.get(EVENT.PRIVACY_IND)),
        Boolean.TRUE.equals(record.get(EVENT.CURRENT_IND)));
  }

  public List<EventVersion> findCurrentByHostEntityId(
      DSLContext dsl, UUID hostEntityId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(EVENT)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("event"))
        .and(METADATA.ITEM_ID.eq(EVENT.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(HOST_ENTITY_ID_FIELD.eq(hostEntityId))
        .and(EVENT.CURRENT_IND.eq(true))
        .orderBy(EVENT.EVENT_DATE.desc().nullsLast(), METADATA.SEEN_FROM.desc(), EVENT.ID.asc())
        .fetch(this::mapRecord);
  }

  public List<EventVersion> findAllCurrentAnyAccess(DSLContext dsl) {
    return dsl.select(selectFields())
        .from(EVENT)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("event"))
        .and(METADATA.ITEM_ID.eq(EVENT.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(EVENT.CURRENT_IND.eq(true))
        .orderBy(EVENT.EVENT_DATE.desc().nullsLast(), METADATA.SEEN_FROM.desc(), EVENT.ID.asc())
        .fetch(this::mapRecord);
  }

  public Optional<EventVersion> findCurrentByEntityIdAnyAccess(DSLContext dsl, UUID entityId) {
    Record record =
        dsl.select(selectFields())
            .from(EVENT)
            .join(METADATA)
            .on(METADATA.ITEM_TYPE.eq("event"))
            .and(METADATA.ITEM_ID.eq(EVENT.ID))
            .and(METADATA.SEEN_UNTIL.eq(openEnded()))
            .leftJoin(lastEditUser())
            .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
            .leftJoin(nextEditUser())
            .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
            .where(ENTITY_ID_FIELD.eq(entityId))
            .and(EVENT.CURRENT_IND.eq(true))
            .fetchOne();

    return Optional.ofNullable(record).map(this::mapRecord);
  }

  public Optional<EventVersion> findByEntityIdAtAnyAccess(
      DSLContext dsl, UUID entityId, OffsetDateTime timestamp) {
    Record record =
        dsl.select(selectFields())
            .from(EVENT)
            .join(METADATA)
            .on(METADATA.ITEM_TYPE.eq("event"))
            .and(METADATA.ITEM_ID.eq(EVENT.ID))
            .and(METADATA.SEEN_FROM.le(timestamp))
            .and(METADATA.SEEN_UNTIL.gt(timestamp))
            .leftJoin(lastEditUser())
            .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
            .leftJoin(nextEditUser())
            .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
            .where(ENTITY_ID_FIELD.eq(entityId))
            .fetchOne();

    return Optional.ofNullable(record).map(this::mapRecord);
  }

  public List<EventVersion> findVersionsBetweenAnyAccess(
      DSLContext dsl, UUID entityId, OffsetDateTime from, OffsetDateTime until) {
    return dsl.select(selectFields())
        .from(EVENT)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("event"))
        .and(METADATA.ITEM_ID.eq(EVENT.ID))
        .and(METADATA.SEEN_FROM.lt(until))
        .and(METADATA.SEEN_UNTIL.gt(from))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(ENTITY_ID_FIELD.eq(entityId))
        .orderBy(METADATA.SEEN_FROM.asc(), EVENT.ID.asc())
        .fetch(this::mapRecord);
  }

  public Optional<UUID> findEntityIdByVersionId(DSLContext dsl, UUID versionId) {
    return Optional.ofNullable(
        dsl.select(ENTITY_ID_FIELD)
            .from(EVENT)
            .where(EVENT.ID.eq(versionId))
            .fetchOne(ENTITY_ID_FIELD));
  }

  public boolean existsCurrentByEntityId(DSLContext dsl, UUID entityId) {
    return dsl.fetchExists(EVENT, ENTITY_ID_FIELD.eq(entityId).and(EVENT.CURRENT_IND.eq(true)));
  }
}
