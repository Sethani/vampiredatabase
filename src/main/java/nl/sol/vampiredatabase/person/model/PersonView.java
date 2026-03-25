package nl.sol.vampiredatabase.person.model;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;
import nl.sol.vampiredatabase.info.model.InfoView;
import nl.sol.vampiredatabase.tag.model.TagView;

public interface PersonView extends VersionedEntity {
  PersonVersion person();

  List<? extends InfoView> infos();

  List<? extends TagView> tags();

  int level();

  default String displayName() {
    LinkedHashMap<java.util.UUID, LinkedHashSet<String>> groupedValues = new LinkedHashMap<>();

    infos().stream()
        .filter(Objects::nonNull)
        .filter(info -> info.indexInfo() != null && info.indexInfo().baseInfo())
        .filter(info -> info.value() != null && !info.value().isBlank())
        .sorted(
            Comparator.comparing(
                    (InfoView info) -> info.indexInfo().viewOrder(),
                    Comparator.nullsLast(Integer::compareTo))
                .thenComparing(InfoView::indexId))
        .forEach(
            info ->
                groupedValues
                    .computeIfAbsent(info.indexId(), ignored -> new LinkedHashSet<>())
                    .add(info.value().trim()));

    String joined =
        groupedValues.values().stream()
            .map(values -> String.join("/", values))
            .filter(value -> !value.isBlank())
            .reduce((left, right) -> left + " " + right)
            .orElse("");

    return joined.isBlank() ? "Person" : joined;
  }
}
