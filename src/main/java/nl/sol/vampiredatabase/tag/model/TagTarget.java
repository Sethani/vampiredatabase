package nl.sol.vampiredatabase.tag.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.person.model.PersonView;

public record TagTarget(
    UUID id, String type, Optional<PersonView> person, Optional<String> name) {

  public static TagTarget person(UUID id, Optional<PersonView> person) {
    return new TagTarget(id, "person", person, Optional.empty());
  }

  public static TagTarget tag(UUID id, String name) {
    return new TagTarget(id, "tag", Optional.empty(), Optional.ofNullable(name));
  }
}
