package nl.sol.vampiredatabase.person.repository;

import static nl.sol.vampiredatabase.jooq.Tables.PERSON;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.common.versioning.AbstractSecuredVersionedTableRepository;
import nl.sol.vampiredatabase.common.versioning.VersionedInsertSpec;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import org.jooq.Field;
import org.jooq.Record;

@ApplicationScoped
public class PersonRepository
    extends AbstractSecuredVersionedTableRepository<PersonVersion, PersonWriteRequest> {

  private static final Field<UUID> ENTITY_ID_FIELD = PERSON.ENTITY_ID;

  public PersonRepository(VersionedMetadataQuery versionedMetadataQuery) {
    super(
        versionedMetadataQuery,
        "person",
        PERSON,
        PERSON.ID,
        ENTITY_ID_FIELD,
        PERSON.CURRENT_IND,
        PERSON.PRIVACY_IND);
  }

  @Override
  protected VersionedInsertSpec insertSpec(
      UUID versionId, UUID entityId, PersonWriteRequest request) {
    return new VersionedInsertSpec(
        PERSON,
        new Field<?>[] {
          PERSON.ID,
          PERSON.ENTITY_ID,
          PERSON.INDEX_DATA_SECURITY_ID,
          PERSON.PRIVACY_IND,
          PERSON.CURRENT_IND
        },
        new Object[] {
          versionId, entityId, request.indexDataSecurityId(), request.privacyInd(), true
        });
  }

  @Override
  protected Field<?>[] selectFields() {
    return versionedSelectFields(
        PERSON.ID,
        ENTITY_ID_FIELD,
        PERSON.INDEX_DATA_SECURITY_ID,
        PERSON.PRIVACY_IND,
        PERSON.CURRENT_IND);
  }

  @Override
  protected PersonVersion mapRecord(Record record) {
    var lastEdit = lastEdit(record);
    return new PersonVersion(
        record.get(PERSON.ID),
        record.get(ENTITY_ID_FIELD),
        lastEdit,
        nextEdit(record),
        isFirst(record),
        record.get(PERSON.INDEX_DATA_SECURITY_ID),
        Boolean.TRUE.equals(record.get(PERSON.PRIVACY_IND)),
        Boolean.TRUE.equals(record.get(PERSON.CURRENT_IND)));
  }

  public List<PersonVersion> findAllByEntityId(
      org.jooq.DSLContext dsl, UUID entityId, UUID callerUserId) {
    return findAllByRelation(dsl, ENTITY_ID_FIELD, entityId, callerUserId);
  }

  public List<PersonVersion> findAllCurrent(org.jooq.DSLContext dsl, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(PERSON)
        .join(nl.sol.vampiredatabase.jooq.Tables.METADATA)
        .on(
            nl.sol.vampiredatabase.jooq.Tables.METADATA
                .ITEM_TYPE
                .eq("person")
                .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.ITEM_ID.eq(PERSON.ID))
                .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.SEEN_UNTIL.eq(openEnded())))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(nl.sol.vampiredatabase.jooq.Tables.METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(nl.sol.vampiredatabase.jooq.Tables.METADATA.DELETED_BY))
        .where(PERSON.CURRENT_IND.eq(true))
        .and(
            PERSON
                .PRIVACY_IND
                .eq(false)
                .or(nl.sol.vampiredatabase.jooq.Tables.METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(ENTITY_ID_FIELD.asc())
        .fetch(this::mapRecord);
  }

  public Optional<UUID> findEntityIdByVersionId(org.jooq.DSLContext dsl, UUID versionId) {
    return Optional.ofNullable(
        dsl.select(ENTITY_ID_FIELD)
            .from(PERSON)
            .where(PERSON.ID.eq(versionId))
            .fetchOne(ENTITY_ID_FIELD));
  }

  public boolean existsCurrentByEntityId(org.jooq.DSLContext dsl, UUID entityId) {
    return dsl.fetchExists(PERSON, ENTITY_ID_FIELD.eq(entityId).and(PERSON.CURRENT_IND.eq(true)));
  }

  public Optional<PersonVersion> findCurrentByEntityIdAnyAccess(
      org.jooq.DSLContext dsl, UUID entityId) {
    Record record =
        dsl.select(selectFields())
            .from(PERSON)
            .join(nl.sol.vampiredatabase.jooq.Tables.METADATA)
            .on(
                nl.sol.vampiredatabase.jooq.Tables.METADATA
                    .ITEM_TYPE
                    .eq("person")
                    .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.ITEM_ID.eq(PERSON.ID))
                    .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.SEEN_UNTIL.eq(openEnded())))
            .leftJoin(lastEditUser())
            .on(lastEditUserIdField().eq(nl.sol.vampiredatabase.jooq.Tables.METADATA.CREATED_BY))
            .leftJoin(nextEditUser())
            .on(nextEditUserIdField().eq(nl.sol.vampiredatabase.jooq.Tables.METADATA.DELETED_BY))
            .where(ENTITY_ID_FIELD.eq(entityId))
            .and(PERSON.CURRENT_IND.eq(true))
            .fetchOne();
    return Optional.ofNullable(record).map(this::mapRecord);
  }

  public Optional<PersonVersion> findByEntityIdAtAnyAccess(
      org.jooq.DSLContext dsl, UUID entityId, OffsetDateTime timestamp) {
    Record record =
        dsl.select(selectFields())
            .from(PERSON)
            .join(nl.sol.vampiredatabase.jooq.Tables.METADATA)
            .on(
                nl.sol.vampiredatabase.jooq.Tables.METADATA
                    .ITEM_TYPE
                    .eq("person")
                    .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.ITEM_ID.eq(PERSON.ID))
                    .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.SEEN_FROM.le(timestamp))
                    .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.SEEN_UNTIL.gt(timestamp)))
            .leftJoin(lastEditUser())
            .on(lastEditUserIdField().eq(nl.sol.vampiredatabase.jooq.Tables.METADATA.CREATED_BY))
            .leftJoin(nextEditUser())
            .on(nextEditUserIdField().eq(nl.sol.vampiredatabase.jooq.Tables.METADATA.DELETED_BY))
            .where(ENTITY_ID_FIELD.eq(entityId))
            .fetchOne();
    return Optional.ofNullable(record).map(this::mapRecord);
  }

  public List<PersonVersion> findVersionsBetweenAnyAccess(
      org.jooq.DSLContext dsl, UUID entityId, OffsetDateTime from, OffsetDateTime until) {
    return dsl.select(selectFields())
        .from(PERSON)
        .join(nl.sol.vampiredatabase.jooq.Tables.METADATA)
        .on(
            nl.sol.vampiredatabase.jooq.Tables.METADATA
                .ITEM_TYPE
                .eq("person")
                .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.ITEM_ID.eq(PERSON.ID))
                .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.SEEN_FROM.lt(until))
                .and(nl.sol.vampiredatabase.jooq.Tables.METADATA.SEEN_UNTIL.gt(from)))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(nl.sol.vampiredatabase.jooq.Tables.METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(nl.sol.vampiredatabase.jooq.Tables.METADATA.DELETED_BY))
        .where(ENTITY_ID_FIELD.eq(entityId))
        .orderBy(nl.sol.vampiredatabase.jooq.Tables.METADATA.SEEN_FROM.asc(), PERSON.ID.asc())
        .fetch(this::mapRecord);
  }
}
