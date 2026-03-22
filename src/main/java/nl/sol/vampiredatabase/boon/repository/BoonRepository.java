package nl.sol.vampiredatabase.boon.repository;

import static nl.sol.vampiredatabase.jooq.Tables.USER_DATA_SECURITY;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.boon.model.Boon;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class BoonRepository {

  private static final Table<?> BOON = DSL.table(DSL.name("boon"));
  private static final Table<?> PERSON = DSL.table(DSL.name("person"));

  private static final Field<UUID> BOON_ID = DSL.field(DSL.name("boon", "id"), SQLDataType.UUID);
  private static final Field<UUID> DEBTOR_ENTITY_ID_FIELD =
      DSL.field(DSL.name("boon", "debtor_entity_id"), SQLDataType.UUID);
  private static final Field<UUID> CREDITOR_ENTITY_ID_FIELD =
      DSL.field(DSL.name("boon", "creditor_entity_id"), SQLDataType.UUID);
  private static final Field<UUID> DEBTOR_VERSION_ID =
      DSL.field(DSL.name("boon", "debtor_id"), SQLDataType.UUID);
  private static final Field<UUID> CREDITOR_VERSION_ID =
      DSL.field(DSL.name("boon", "creditor_id"), SQLDataType.UUID);
  private static final Field<UUID> INDEX_ID = DSL.field(DSL.name("boon", "index_id"), SQLDataType.UUID);
  private static final Field<OffsetDateTime> GRANTED_AT =
      DSL.field(DSL.name("boon", "granted_at"), SQLDataType.TIMESTAMPWITHTIMEZONE);
  private static final Field<OffsetDateTime> FULFILLED_AT =
      DSL.field(DSL.name("boon", "fulfilled_at"), SQLDataType.TIMESTAMPWITHTIMEZONE);
  private static final Field<UUID> CREATED_BY =
      DSL.field(DSL.name("boon", "created_by"), SQLDataType.UUID);
  private static final Field<UUID> INDEX_DATA_SECURITY_ID =
      DSL.field(DSL.name("boon", "index_data_security_id"), SQLDataType.UUID);
  private static final Field<Boolean> PRIVACY_IND =
      DSL.field(DSL.name("boon", "privacy_ind"), SQLDataType.BOOLEAN);

  private static final Field<UUID> DEBTOR_ENTITY_ID =
      DSL.field(DSL.name("debtor_person", "entity_id"), SQLDataType.UUID);
  private static final Field<UUID> CREDITOR_ENTITY_ID =
      DSL.field(DSL.name("creditor_person", "entity_id"), SQLDataType.UUID);

  public Optional<Boon> findById(DSLContext dsl, UUID id) {
    Table<?> debtorPerson = PERSON.as("debtor_person");
    Table<?> creditorPerson = PERSON.as("creditor_person");
    return dsl.select(
            BOON_ID,
            DEBTOR_ENTITY_ID,
            CREDITOR_ENTITY_ID,
            INDEX_ID,
            GRANTED_AT,
            FULFILLED_AT,
            CREATED_BY,
            INDEX_DATA_SECURITY_ID,
            PRIVACY_IND)
        .from(BOON)
        .join(debtorPerson)
        .on(DEBTOR_ENTITY_ID_FIELD.eq(DEBTOR_ENTITY_ID))
        .join(creditorPerson)
        .on(CREDITOR_ENTITY_ID_FIELD.eq(CREDITOR_ENTITY_ID))
        .where(BOON_ID.eq(id))
        .fetchOptional(this::mapRecord);
  }

  public List<Boon> findByPersonEntityId(DSLContext dsl, UUID personEntityId) {
    Table<?> debtorPerson = PERSON.as("debtor_person");
    Table<?> creditorPerson = PERSON.as("creditor_person");
    return dsl.select(
            BOON_ID,
            DEBTOR_ENTITY_ID,
            CREDITOR_ENTITY_ID,
            INDEX_ID,
            GRANTED_AT,
            FULFILLED_AT,
            CREATED_BY,
            INDEX_DATA_SECURITY_ID,
            PRIVACY_IND)
        .from(BOON)
        .join(debtorPerson)
        .on(DEBTOR_ENTITY_ID_FIELD.eq(DEBTOR_ENTITY_ID))
        .join(creditorPerson)
        .on(CREDITOR_ENTITY_ID_FIELD.eq(CREDITOR_ENTITY_ID))
        .where(DEBTOR_ENTITY_ID.eq(personEntityId).or(CREDITOR_ENTITY_ID.eq(personEntityId)))
        .orderBy(GRANTED_AT.desc(), BOON_ID.asc())
        .fetch(this::mapRecord);
  }

  public Boon insert(
      DSLContext dsl,
      UUID debtorEntityId,
      UUID creditorEntityId,
      UUID createdByUserId,
      BoonWriteRequest request) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(BOON)
        .columns(
            BOON_ID,
            DEBTOR_VERSION_ID,
            CREDITOR_VERSION_ID,
            DEBTOR_ENTITY_ID_FIELD,
            CREDITOR_ENTITY_ID_FIELD,
            INDEX_ID,
            GRANTED_AT,
            FULFILLED_AT,
            CREATED_BY,
            INDEX_DATA_SECURITY_ID,
            PRIVACY_IND)
        .values(
            id,
            null,
            null,
            debtorEntityId,
            creditorEntityId,
            request.indexId(),
            request.grantedAt(),
            request.fulfilledAt(),
            createdByUserId,
            request.indexDataSecurityId(),
            request.privacyInd())
        .execute();
    return findById(dsl, id).orElseThrow();
  }

  public Boon update(
      DSLContext dsl, UUID id, UUID debtorEntityId, UUID creditorEntityId, BoonWriteRequest request) {
    boolean updated =
        dsl.update(BOON)
                .set(DEBTOR_VERSION_ID, (UUID) null)
                .set(CREDITOR_VERSION_ID, (UUID) null)
                .set(DEBTOR_ENTITY_ID_FIELD, debtorEntityId)
                .set(CREDITOR_ENTITY_ID_FIELD, creditorEntityId)
                .set(INDEX_ID, request.indexId())
                .set(GRANTED_AT, request.grantedAt())
                .set(FULFILLED_AT, request.fulfilledAt())
                .set(INDEX_DATA_SECURITY_ID, request.indexDataSecurityId())
                .set(PRIVACY_IND, request.privacyInd())
                .where(BOON_ID.eq(id))
                .execute()
            == 1;

    if (!updated) {
      return null;
    }

    return findById(dsl, id).orElseThrow();
  }

  public boolean delete(DSLContext dsl, UUID id) {
    return dsl.deleteFrom(BOON).where(BOON_ID.eq(id)).execute() == 1;
  }

  public Set<UUID> findGrantedSecurityTags(DSLContext dsl, UUID userId) {
    return Set.copyOf(
        dsl.select(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID)
            .from(USER_DATA_SECURITY)
            .where(USER_DATA_SECURITY.USER_ID.eq(userId))
            .fetch(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID));
  }

  private Boon mapRecord(Record record) {
    return new Boon(
        record.get(BOON_ID),
        record.get(DEBTOR_ENTITY_ID),
        record.get(CREDITOR_ENTITY_ID),
        record.get(INDEX_ID),
        record.get(GRANTED_AT),
        record.get(FULFILLED_AT),
        record.get(CREATED_BY),
        record.get(INDEX_DATA_SECURITY_ID),
        Boolean.TRUE.equals(record.get(PRIVACY_IND)));
  }
}
