package nl.sol.vampiredatabase.point.service;

import jakarta.enterprise.context.ApplicationScoped;
import nl.sol.vampiredatabase.point.model.PersonPointsSnapshot;
import nl.sol.vampiredatabase.point.repository.PointsRepository;
import org.jooq.DSLContext;

import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
public class PointsService {

    private final DSLContext dsl;
    private final PointsRepository pointsRepository;

    public PointsService(DSLContext dsl, PointsRepository pointsRepository) {
        this.dsl = dsl;
        this.pointsRepository = pointsRepository;
    }

    public PersonPointsSnapshot getPointsForPerson(UUID personEntityId) {
        return getPointsForPersonAt(personEntityId, OffsetDateTime.now());
    }

    public PersonPointsSnapshot getPointsForPersonAt(UUID personEntityId, OffsetDateTime snapshot) {
        return pointsRepository.getPointsForPersonAt(dsl, personEntityId, snapshot);
    }

    public UUID getPointsIndexId() {
        return pointsRepository.getPointsIndexId(dsl)
            .orElseThrow(() -> new IllegalStateException("Points index info is not configured"));
    }

}
