package nl.sol.vampiredatabase.eventparticipant.repository;

import static nl.sol.vampiredatabase.jooq.Tables.EVENT_PARTICIPANT;
import static nl.sol.vampiredatabase.jooq.Tables.METADATA;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.common.versioning.AbstractRelationshipVersionedTableRepository;
import nl.sol.vampiredatabase.common.versioning.VersionedInsertSpec;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantWriteRequest;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;

@ApplicationScoped
public class EventParticipantRepository
    extends AbstractRelationshipVersionedTableRepository<
        EventParticipantVersion, EventParticipantWriteRequest> {

  private static final Field<UUID> ENTITY_ID_FIELD = EVENT_PARTICIPANT.ENTITY_ID;
  private static final Field<UUID> EVENT_ENTITY_ID_FIELD = EVENT_PARTICIPANT.EVENT_ENTITY_ID;
  private static final Field<UUID> PARTICIPANT_ENTITY_ID_FIELD =
      EVENT_PARTICIPANT.PARTICIPANT_ENTITY_ID;
  private static final Field<Boolean> HOSPITALITY_GRANTED_FIELD =
      EVENT_PARTICIPANT.HOSPITALITY_GRANTED;
  private static final Field<Boolean> CURRENT_IND_FIELD = EVENT_PARTICIPANT.CURRENT_IND;

  public EventParticipantRepository(VersionedMetadataQuery versionedMetadataQuery) {
    super(
        versionedMetadataQuery,
        "event_participant",
        EVENT_PARTICIPANT,
        EVENT_PARTICIPANT.ID,
        ENTITY_ID_FIELD,
        CURRENT_IND_FIELD,
        null);
  }

  public java.util.List<EventParticipantVersion> findCurrentByEventId(
      org.jooq.DSLContext dsl, UUID eventEntityId, UUID callerUserId) {
    return findCurrentByRelation(dsl, EVENT_ENTITY_ID_FIELD, eventEntityId, callerUserId);
  }

  public List<EventParticipantVersion> findCurrentByEventIds(
      DSLContext dsl, java.util.Collection<UUID> eventIds, UUID callerUserId) {
    if (eventIds.isEmpty()) return List.of();
    return dsl.select(selectFields())
        .from(EVENT_PARTICIPANT)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("event_participant"))
        .and(METADATA.ITEM_ID.eq(EVENT_PARTICIPANT.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(EVENT_ENTITY_ID_FIELD.in(eventIds))
        .and(CURRENT_IND_FIELD.eq(true))
        .and(visibleTo(callerUserId))
        .fetch(this::mapRecord);
  }

  public java.util.List<EventParticipantVersion> findByEventIdAt(
      org.jooq.DSLContext dsl,
      UUID eventEntityId,
      java.time.OffsetDateTime timestamp,
      UUID callerUserId) {
    return findByRelationAt(dsl, EVENT_ENTITY_ID_FIELD, eventEntityId, timestamp, callerUserId);
  }

  public java.util.List<EventParticipantVersion> findAllByEventId(
      org.jooq.DSLContext dsl, UUID eventEntityId, UUID callerUserId) {
    return findAllByRelation(dsl, EVENT_ENTITY_ID_FIELD, eventEntityId, callerUserId);
  }

  public List<EventParticipantVersion> findCurrentByParticipantId(
      DSLContext dsl, UUID participantEntityId, UUID callerUserId) {
    return findCurrentByRelation(
        dsl, PARTICIPANT_ENTITY_ID_FIELD, participantEntityId, callerUserId);
  }

  public List<EventParticipantVersion> findCurrentByParticipantIdAnyAccess(
      DSLContext dsl, UUID participantEntityId) {
    return dsl.select(selectFields())
        .from(EVENT_PARTICIPANT)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("event_participant"))
        .and(METADATA.ITEM_ID.eq(EVENT_PARTICIPANT.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(PARTICIPANT_ENTITY_ID_FIELD.eq(participantEntityId))
        .and(CURRENT_IND_FIELD.eq(true))
        .fetch(this::mapRecord);
  }

  @Override
  protected Field<?>[] selectFields() {
    return versionedSelectFields(
        EVENT_PARTICIPANT.ID,
        ENTITY_ID_FIELD,
        EVENT_ENTITY_ID_FIELD,
        PARTICIPANT_ENTITY_ID_FIELD,
        EVENT_PARTICIPANT.STATUS,
        HOSPITALITY_GRANTED_FIELD,
        EVENT_PARTICIPANT.HOSPITALITY_COMMENT,
        CURRENT_IND_FIELD);
  }

  @Override
  protected EventParticipantVersion mapRecord(Record record) {
    var lastEdit = lastEdit(record);
    return new EventParticipantVersion(
        record.get(EVENT_PARTICIPANT.ID),
        record.get(ENTITY_ID_FIELD),
        lastEdit,
        nextEdit(record),
        isFirst(record),
        record.get(EVENT_ENTITY_ID_FIELD),
        record.get(PARTICIPANT_ENTITY_ID_FIELD),
        record.get(EVENT_PARTICIPANT.STATUS),
        Boolean.TRUE.equals(record.get(HOSPITALITY_GRANTED_FIELD)),
        record.get(EVENT_PARTICIPANT.HOSPITALITY_COMMENT),
        Boolean.TRUE.equals(record.get(CURRENT_IND_FIELD)));
  }

  protected VersionedInsertSpec insertSpec(
      org.jooq.DSLContext dsl,
      UUID versionId,
      UUID entityId,
      EventParticipantWriteRequest request) {
    return new VersionedInsertSpec(
        EVENT_PARTICIPANT,
        new Field<?>[] {
          EVENT_PARTICIPANT.ID,
          EVENT_PARTICIPANT.ENTITY_ID,
          EVENT_PARTICIPANT.EVENT_ENTITY_ID,
          EVENT_PARTICIPANT.PARTICIPANT_ENTITY_ID,
          EVENT_PARTICIPANT.STATUS,
          EVENT_PARTICIPANT.HOSPITALITY_GRANTED,
          EVENT_PARTICIPANT.HOSPITALITY_COMMENT,
          EVENT_PARTICIPANT.CURRENT_IND
        },
        new Object[] {
          versionId,
          entityId,
          request.eventEntityId(),
          request.participantEntityId(),
          request.status(),
          request.hospitalityGranted(),
          request.hospitalityComment(),
          true
        });
  }
}
