package nl.sol.vampiredatabase.event.repository;

import static nl.sol.vampiredatabase.jooq.Tables.EVENT;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.common.versioning.AbstractSecuredVersionedTableRepository;
import nl.sol.vampiredatabase.common.versioning.VersionedInsertSpec;
import nl.sol.vampiredatabase.event.model.EventVersion;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import org.jooq.Field;
import org.jooq.Record;

@ApplicationScoped
public class EventRepository
    extends AbstractSecuredVersionedTableRepository<EventVersion, EventWriteRequest> {

  private static final Field<UUID> ENTITY_ID_FIELD = uuidField("event", "entity_id");
  private static final Field<UUID> HOST_ENTITY_ID_FIELD = uuidField("event", "host_entity_id");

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
  protected VersionedInsertSpec insertSpec(UUID versionId, UUID entityId, EventWriteRequest request) {
    return new VersionedInsertSpec(
        EVENT,
        new Field<?>[] {
          EVENT.ID,
          uuidField("entity_id"),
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
}
