package nl.sol.vampiredatabase.point.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import jakarta.enterprise.context.ApplicationScoped;
import nl.sol.vampiredatabase.point.model.PersonPointsSnapshot;
import nl.sol.vampiredatabase.point.model.PointsBreakdown;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.SQLDataType;

import static nl.sol.vampiredatabase.jooq.Tables.*;
import static org.jooq.impl.DSL.*;

@ApplicationScoped
public class PointsRepository {

    private static final Table<?> TAG_METADATA = table(name("metadata")).as("tag_metadata");
    private static final Table<?> EVENT_PARTICIPANT_METADATA = table(name("metadata")).as("event_participant_metadata");
    private static final Table<?> EVENT_METADATA = table(name("metadata")).as("event_metadata");
    private static final Field<UUID> TAG_ENTITY_ID_FIELD = field(name("tag", "entity_id"), SQLDataType.UUID);
    private static final Field<UUID> TAG_PERSON_ENTITY_ID_FIELD = field(name("tag", "person_entity_id"), SQLDataType.UUID);
    private static final Field<Boolean> TAG_STATUS_CURRENT_IND_FIELD =
            field(name("tag", "status_current_ind"), SQLDataType.BOOLEAN);
    private static final Field<UUID> EVENT_ENTITY_ID_FIELD = field(name("event", "entity_id"), SQLDataType.UUID);
    private static final Field<UUID> EVENT_PARTICIPANT_EVENT_ENTITY_ID_FIELD =
            field(name("event_participant", "event_entity_id"), SQLDataType.UUID);
    private static final Field<UUID> EVENT_PARTICIPANT_PARTICIPANT_ENTITY_ID_FIELD =
            field(name("event_participant", "participant_entity_id"), SQLDataType.UUID);
    private static final Field<String> TAG_METADATA_ITEM_TYPE_FIELD =
            field(name("tag_metadata", "item_type"), SQLDataType.VARCHAR);
    private static final Field<UUID> TAG_METADATA_ITEM_ID_FIELD =
            field(name("tag_metadata", "item_id"), SQLDataType.UUID);
    private static final Field<OffsetDateTime> TAG_METADATA_SEEN_FROM_FIELD =
            field(name("tag_metadata", "seen_from"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<OffsetDateTime> TAG_METADATA_SEEN_UNTIL_FIELD =
            field(name("tag_metadata", "seen_until"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<String> EVENT_PARTICIPANT_METADATA_ITEM_TYPE_FIELD =
            field(name("event_participant_metadata", "item_type"), SQLDataType.VARCHAR);
    private static final Field<UUID> EVENT_PARTICIPANT_METADATA_ITEM_ID_FIELD =
            field(name("event_participant_metadata", "item_id"), SQLDataType.UUID);
    private static final Field<OffsetDateTime> EVENT_PARTICIPANT_METADATA_SEEN_FROM_FIELD =
            field(name("event_participant_metadata", "seen_from"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<OffsetDateTime> EVENT_PARTICIPANT_METADATA_SEEN_UNTIL_FIELD =
            field(name("event_participant_metadata", "seen_until"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<String> EVENT_METADATA_ITEM_TYPE_FIELD =
            field(name("event_metadata", "item_type"), SQLDataType.VARCHAR);
    private static final Field<UUID> EVENT_METADATA_ITEM_ID_FIELD =
            field(name("event_metadata", "item_id"), SQLDataType.UUID);
    private static final Field<OffsetDateTime> EVENT_METADATA_SEEN_FROM_FIELD =
            field(name("event_metadata", "seen_from"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<OffsetDateTime> EVENT_METADATA_SEEN_UNTIL_FIELD =
            field(name("event_metadata", "seen_until"), SQLDataType.TIMESTAMPWITHTIMEZONE);
    private static final Field<String> INDEX_INFO_COMPUTED_KIND_FIELD =
            field(name("index_info", "computed_kind"), SQLDataType.VARCHAR);

    public Optional<Long> getTagPointsForPersonAt(DSLContext dsl, UUID personEntityId, OffsetDateTime snapshot) {
        return Optional.ofNullable(dsl
                .select(sum(INDEX_TAG.RANK_POINTS))
                .from(TAG)
                .join(TAG_METADATA)
                .on(TAG_METADATA_ITEM_TYPE_FIELD.eq("tag"))
                .and(TAG_METADATA_ITEM_ID_FIELD.eq(TAG.ID))
                .and(TAG_METADATA_SEEN_FROM_FIELD.le(snapshot))
                .and(TAG_METADATA_SEEN_UNTIL_FIELD.gt(snapshot))
                .leftJoin(INDEX_TAG)
                .on(TAG.INDEX_ID.eq(INDEX_TAG.ID))
                .where(TAG_PERSON_ENTITY_ID_FIELD.eq(personEntityId))
                .and(TAG.CURRENT_IND.eq(true))
                .and(TAG_STATUS_CURRENT_IND_FIELD.eq(true))
                .fetchOne(0, Long.class));
    }

    public Optional<BigDecimal> getEventPointsForPersonAt(DSLContext dsl, UUID personEntityId, OffsetDateTime snapshot) {
        LocalDate snapshotDate = snapshot.toLocalDate();
        LocalDate cutoff = snapshotDate.minusMonths(12);

        return Optional.ofNullable(dsl
                .select(
                        round(count(EVENT.ID).div(3.0), 0)
                )
                .from(EVENT_PARTICIPANT)
                .join(EVENT_PARTICIPANT_METADATA)
                .on(EVENT_PARTICIPANT_METADATA_ITEM_TYPE_FIELD.eq("event_participant"))
                .and(EVENT_PARTICIPANT_METADATA_ITEM_ID_FIELD.eq(EVENT_PARTICIPANT.ID))
                .and(EVENT_PARTICIPANT_METADATA_SEEN_FROM_FIELD.le(snapshot))
                .and(EVENT_PARTICIPANT_METADATA_SEEN_UNTIL_FIELD.gt(snapshot))
                .join(EVENT)
                .on(EVENT_PARTICIPANT_EVENT_ENTITY_ID_FIELD.eq(EVENT_ENTITY_ID_FIELD))
                .join(EVENT_METADATA)
                .on(EVENT_METADATA_ITEM_TYPE_FIELD.eq("event"))
                .and(EVENT_METADATA_ITEM_ID_FIELD.eq(EVENT.ID))
                .and(EVENT_METADATA_SEEN_FROM_FIELD.le(snapshot))
                .and(EVENT_METADATA_SEEN_UNTIL_FIELD.gt(snapshot))
                .where(EVENT_PARTICIPANT_PARTICIPANT_ENTITY_ID_FIELD.eq(personEntityId)
                        .and(EVENT.EVENT_DATE.ge(cutoff).and(EVENT.EVENT_DATE.le(snapshotDate))))
                .fetchOne(0, BigDecimal.class));
    }

    public PointsBreakdown getPointsBreakdownForPersonAt(DSLContext dsl, UUID personEntityId, OffsetDateTime snapshot) {
        long tagPoints = getTagPointsForPersonAt(dsl, personEntityId, snapshot).orElse(0L);
        BigDecimal eventPoints = getEventPointsForPersonAt(dsl, personEntityId, snapshot).orElse(BigDecimal.ZERO);
        return new PointsBreakdown(tagPoints, eventPoints);
    }

    public PersonPointsSnapshot getPointsForPersonAt(DSLContext dsl, UUID personEntityId, OffsetDateTime snapshot) {
        PointsBreakdown breakdown = getPointsBreakdownForPersonAt(dsl, personEntityId, snapshot);
        return new PersonPointsSnapshot(
                personEntityId,
                snapshot,
                breakdown.tagPoints(),
                breakdown.eventPoints(),
                breakdown.totalPoints());
    }

    public Optional<UUID> getPointsIndexId(DSLContext dsl) {
        return Optional.ofNullable(
                dsl.select(INDEX_INFO.ID)
                        .from(INDEX_INFO)
                        .where(INDEX_INFO_COMPUTED_KIND_FIELD.eq("points"))
                        .fetchOne(INDEX_INFO.ID));
    }
}
