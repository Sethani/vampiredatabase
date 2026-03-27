package nl.sol.vampiredatabase.person.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import org.junit.jupiter.api.Test;

class PersonDisplayNameServiceTest {

  private final PersonDisplayNameService service = new PersonDisplayNameService();

  @Test
  void displayNameIncludesMiddleNameBetweenFirstAndLastName() {
    UUID firstNameId = UUID.randomUUID();
    UUID middleNameId = UUID.randomUUID();
    UUID lastNameId = UUID.randomUUID();
    UUID personId = UUID.randomUUID();

    List<InfoVersion> infos =
        List.of(
            info(firstNameId, "Andreas", personId),
            info(middleNameId, "Mikael", personId),
            info(lastNameId, "Backlund", personId));

    Map<UUID, IndexInfo> indexInfoById =
        Map.of(
            firstNameId, new IndexInfo(firstNameId, "first_name", null, 1, true),
            middleNameId, new IndexInfo(middleNameId, "middle_name", null, 2, true),
            lastNameId, new IndexInfo(lastNameId, "last_name", null, 3, true));

    assertEquals("Andreas Mikael Backlund", service.displayName(infos, indexInfoById));
  }

  private InfoVersion info(UUID indexId, String value, UUID personId) {
    UUID infoId = UUID.randomUUID();
    return new InfoVersion(
        infoId,
        infoId,
        null,
        Optional.empty(),
        true,
        indexId,
        value,
        personId,
        null,
        false,
        true,
        true);
  }
}
