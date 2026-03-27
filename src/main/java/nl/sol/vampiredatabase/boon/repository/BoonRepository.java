package nl.sol.vampiredatabase.boon.repository;

import static nl.sol.vampiredatabase.jooq.Tables.METADATA;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.boon.model.Boon;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.common.versioning.AbstractSecuredVersionedTableRepository;
import nl.sol.vampiredatabase.common.versioning.VersionedInsertSpec;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class BoonRepository extends AbstractSecuredVersionedTableRepository<Boon, BoonWriteRequest> {

  private static final Table<?> BOON = DSL.table(DSL.name("boon"));

  private static final Field<UUID> ID = uuidField("boon", "id");
  private static final Field<UUID> ENTITY_ID = uuidField("boon", "entity_id");
  private static final Field<UUID> DEBTOR_ENTITY_ID = uuidField("boon", "debtor_entity_id");
  private static final Field<UUID> CREDITOR_ENTITY_ID = uuidField("boon", "creditor_entity_id");
  private static final Field<UUID> INDEX_ID = uuidField("boon", "index_id");
  private static final Field<OffsetDateTime> GRANTED_AT =
      DSL.field(DSL.name("boon", "granted_at"), SQLDataType.TIMESTAMPWITHTIMEZONE);
  private static final Field<OffsetDateTime> FULFILLED_AT =
      DSL.field(DSL.name("boon", "fulfilled_at"), SQLDataType.TIMESTAMPWITHTIMEZONE);
  private static final Field<UUID> CREATED_BY = uuidField("boon", "created_by");
  private static final Field<UUID> INDEX_DATA_SECURITY_ID =
      uuidField("boon", "index_data_security_id");
  private static final Field<Boolean> PRIVACY_IND = booleanField("boon", "privacy_ind");
  private static final Field<Boolean> CURRENT_IND = booleanField("boon", "current_ind");

  public BoonRepository(VersionedMetadataQuery versionedMetadataQuery) {
    super(versionedMetadataQuery, "boon", BOON, ID, ENTITY_ID, CURRENT_IND, PRIVACY_IND);
  }

  @Override
  protected VersionedInsertSpec insertSpec(UUID versionId, UUID entityId, BoonWriteRequest request) {
    return new VersionedInsertSpec(
        BOON,
        new Field<?>[] {
          ID,
          ENTITY_ID,
          DEBTOR_ENTITY_ID,
          CREDITOR_ENTITY_ID,
          INDEX_ID,
          GRANTED_AT,
          FULFILLED_AT,
          CREATED_BY,
          INDEX_DATA_SECURITY_ID,
          PRIVACY_IND,
          CURRENT_IND
        },
        new Object[] {
          versionId,
          entityId,
          request.debtorId(),
          request.creditorId(),
          request.indexId(),
          request.grantedAt(),
          request.fulfilledAt(),
          null,
          request.indexDataSecurityId(),
          request.privacyInd(),
          true
        });
  }

  @Override
  protected Field<?>[] selectFields() {
    return versionedSelectFields(
        ID,
        ENTITY_ID,
        DEBTOR_ENTITY_ID,
        CREDITOR_ENTITY_ID,
        INDEX_ID,
        GRANTED_AT,
        FULFILLED_AT,
        CREATED_BY,
        INDEX_DATA_SECURITY_ID,
        PRIVACY_IND,
        CURRENT_IND);
  }

  @Override
  protected Boon mapRecord(Record record) {
    var lastEdit = lastEdit(record);
    UUID createdByUserId = record.get(CREATED_BY) != null ? record.get(CREATED_BY) : lastEdit.userId();
    return new Boon(
        record.get(ID),
        record.get(ENTITY_ID),
        lastEdit,
        nextEdit(record),
        isFirst(record),
        record.get(DEBTOR_ENTITY_ID),
        record.get(CREDITOR_ENTITY_ID),
        record.get(INDEX_ID),
        record.get(GRANTED_AT),
        record.get(FULFILLED_AT),
        createdByUserId,
        record.get(INDEX_DATA_SECURITY_ID),
        Boolean.TRUE.equals(record.get(PRIVACY_IND)),
        Boolean.TRUE.equals(record.get(CURRENT_IND)));
  }

  public List<Boon> findCurrentByPersonEntityId(DSLContext dsl, UUID personEntityId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(BOON)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("boon"))
        .and(METADATA.ITEM_ID.eq(ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(DEBTOR_ENTITY_ID.eq(personEntityId).or(CREDITOR_ENTITY_ID.eq(personEntityId)))
        .and(CURRENT_IND.eq(true))
        .orderBy(GRANTED_AT.desc(), METADATA.SEEN_FROM.desc(), ID.asc())
        .fetch(this::mapRecord);
  }

  public List<Boon> findCurrentByPersonEntityIdAnyAccess(DSLContext dsl, UUID personEntityId) {
    return dsl.select(selectFields())
        .from(BOON)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("boon"))
        .and(METADATA.ITEM_ID.eq(ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(DEBTOR_ENTITY_ID.eq(personEntityId).or(CREDITOR_ENTITY_ID.eq(personEntityId)))
        .and(CURRENT_IND.eq(true))
        .orderBy(GRANTED_AT.desc(), METADATA.SEEN_FROM.desc(), ID.asc())
        .fetch(this::mapRecord);
  }

  public List<Boon> findAllCurrentAnyAccess(DSLContext dsl) {
    return dsl.select(selectFields())
        .from(BOON)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("boon"))
        .and(METADATA.ITEM_ID.eq(ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(CURRENT_IND.eq(true))
        .orderBy(GRANTED_AT.desc(), METADATA.SEEN_FROM.desc(), ID.asc())
        .fetch(this::mapRecord);
  }

  public Optional<Boon> findCurrentByEntityIdAnyAccess(DSLContext dsl, UUID entityId) {
    Record record =
        dsl.select(selectFields())
            .from(BOON)
            .join(METADATA)
            .on(METADATA.ITEM_TYPE.eq("boon"))
            .and(METADATA.ITEM_ID.eq(ID))
            .and(METADATA.SEEN_UNTIL.eq(openEnded()))
            .leftJoin(lastEditUser())
            .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
            .leftJoin(nextEditUser())
            .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
            .where(ENTITY_ID.eq(entityId))
            .and(CURRENT_IND.eq(true))
            .fetchOne();

    return Optional.ofNullable(record).map(this::mapRecord);
  }

  public Optional<UUID> findEntityIdByVersionId(DSLContext dsl, UUID versionId) {
    return Optional.ofNullable(
        dsl.select(ENTITY_ID).from(BOON).where(ID.eq(versionId)).fetchOne(ENTITY_ID));
  }

  public boolean existsCurrentByEntityId(DSLContext dsl, UUID entityId) {
    return dsl.fetchExists(BOON, ENTITY_ID.eq(entityId).and(CURRENT_IND.eq(true)));
  }
}
