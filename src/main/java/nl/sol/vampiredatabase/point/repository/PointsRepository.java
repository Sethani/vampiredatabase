package nl.sol.vampiredatabase.point.repository;

import static nl.sol.vampiredatabase.jooq.Tables.EVENT;
import static nl.sol.vampiredatabase.jooq.Tables.EVENT_PARTICIPANT;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_INFO;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_TAG;
import static nl.sol.vampiredatabase.jooq.Tables.METADATA;
import static nl.sol.vampiredatabase.jooq.Tables.TAG;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.round;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.sum;

import jakarta.enterprise.context.ApplicationScoped;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.point.model.PersonPointsSnapshot;
import nl.sol.vampiredatabase.point.model.PointsBreakdown;
import org.jooq.DSLContext;

@ApplicationScoped
public class PointsRepository {

    private final nl.sol.vampiredatabase.jooq.tables.Metadata tagMetadata = METADATA.as("tag_metadata");
    private final nl.sol.vampiredatabase.jooq.tables.Metadata eventParticipantMetadata =
            METADATA.as("event_participant_metadata");
    private final nl.sol.vampiredatabase.jooq.tables.Metadata eventMetadata = METADATA.as("event_metadata");

    public Optional<Long> getTagPointsForPersonAt(DSLContext dsl, UUID personEntityId, OffsetDateTime snapshot) {
        return Optional.ofNullable(dsl
                .select(sum(INDEX_TAG.RANK_POINTS))
                .from(TAG)
                .join(tagMetadata)
                .on(tagMetadata.ITEM_TYPE.eq("tag"))
                .and(tagMetadata.ITEM_ID.eq(TAG.ID))
                .and(tagMetadata.SEEN_FROM.le(snapshot))
                .and(tagMetadata.SEEN_UNTIL.gt(snapshot))
                .leftJoin(INDEX_TAG)
                .on(TAG.INDEX_ID.eq(INDEX_TAG.ID))
                .where(TAG.PERSON_ENTITY_ID.eq(personEntityId))
                .and(TAG.CURRENT_IND.eq(true))
                .and(TAG.STATUS_CURRENT_IND.eq(true))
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
                .join(eventParticipantMetadata)
                .on(eventParticipantMetadata.ITEM_TYPE.eq("event_participant"))
                .and(eventParticipantMetadata.ITEM_ID.eq(EVENT_PARTICIPANT.ID))
                .and(eventParticipantMetadata.SEEN_FROM.le(snapshot))
                .and(eventParticipantMetadata.SEEN_UNTIL.gt(snapshot))
                .join(EVENT)
                .on(EVENT_PARTICIPANT.EVENT_ENTITY_ID.eq(EVENT.ENTITY_ID))
                .join(eventMetadata)
                .on(eventMetadata.ITEM_TYPE.eq("event"))
                .and(eventMetadata.ITEM_ID.eq(EVENT.ID))
                .and(eventMetadata.SEEN_FROM.le(snapshot))
                .and(eventMetadata.SEEN_UNTIL.gt(snapshot))
                .where(EVENT_PARTICIPANT.PARTICIPANT_ENTITY_ID.eq(personEntityId))
                .and(EVENT.EVENT_DATE.ge(cutoff))
                .and(EVENT.EVENT_DATE.le(snapshotDate))
                .and(exists(
                        selectOne()
                                .from(TAG)
                                .join(tagMetadata)
                                .on(tagMetadata.ITEM_TYPE.eq("tag"))
                                .and(tagMetadata.ITEM_ID.eq(TAG.ID))
                                .and(tagMetadata.SEEN_FROM.le(snapshot))
                                .and(tagMetadata.SEEN_UNTIL.gt(snapshot))
                                .where(TAG.PERSON_ENTITY_ID.eq(EVENT_PARTICIPANT.PARTICIPANT_ENTITY_ID))
                                .and(TAG.CURRENT_IND.eq(true))
                                .and(TAG.STATUS_CURRENT_IND.eq(true))
                                .and(
                                        TAG.INDEX_ID.eq(EVENT.DOMAIN_ID)
                                                .or(TAG.RELATED_INDEX_TAG_ID.eq(EVENT.DOMAIN_ID)))))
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
                        .where(INDEX_INFO.COMPUTED_KIND.eq("points"))
                        .fetchOne(INDEX_INFO.ID));
    }
}
