package nl.sol.vampiredatabase.boon.model;

import java.util.Optional;
import nl.sol.vampiredatabase.indexboon.model.IndexBoon;
import nl.sol.vampiredatabase.person.model.PersonView;

public record EnrichedBoon(
    Boon boon,
    IndexBoon indexBoon,
    Optional<PersonView> debtor,
    Optional<PersonView> creditor) {}
