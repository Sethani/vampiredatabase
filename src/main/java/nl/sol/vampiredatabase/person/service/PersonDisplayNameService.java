package nl.sol.vampiredatabase.person.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.model.InfoView;
import nl.sol.vampiredatabase.person.model.PersonView;

@ApplicationScoped
public class PersonDisplayNameService {

  public String displayName(PersonView person) {
    return displayName(person.infos());
  }

  public String displayName(List<? extends InfoView> infos) {
    List<BaseInfoPart> parts =
        infos.stream()
            .filter(Objects::nonNull)
            .map(
                info ->
                    new BaseInfoPart(
                        info.indexId(),
                        info.indexInfo() == null ? null : info.indexInfo().viewOrder(),
                        info.indexInfo() != null && info.indexInfo().baseInfo(),
                        info.value()))
            .toList();
    return buildDisplayName(parts);
  }

  public String displayName(Collection<InfoVersion> infos, Map<UUID, IndexInfo> indexInfoById) {
    List<BaseInfoPart> parts =
        infos.stream()
            .filter(Objects::nonNull)
            .map(
                info -> {
                  IndexInfo indexInfo = indexInfoById.get(info.indexId());
                  return new BaseInfoPart(
                      info.indexId(),
                      indexInfo == null ? null : indexInfo.viewOrder(),
                      indexInfo != null && indexInfo.baseInfo(),
                      info.value());
                })
            .toList();
    return buildDisplayName(parts);
  }

  private String buildDisplayName(List<BaseInfoPart> parts) {
    LinkedHashMap<UUID, LinkedHashSet<String>> groupedValues = new LinkedHashMap<>();

    parts.stream()
        .filter(BaseInfoPart::baseInfo)
        .filter(part -> part.value() != null && !part.value().isBlank())
        .sorted(
            Comparator.comparing(
                    BaseInfoPart::viewOrder, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(BaseInfoPart::indexId))
        .forEach(
            part ->
                groupedValues
                    .computeIfAbsent(part.indexId(), ignored -> new LinkedHashSet<>())
                    .add(part.value().trim()));

    String joined =
        groupedValues.values().stream()
            .map(values -> String.join("/", values))
            .filter(value -> !value.isBlank())
            .reduce((left, right) -> left + " " + right)
            .orElse("");

    return joined.isBlank() ? "Person" : joined;
  }

  private record BaseInfoPart(UUID indexId, Integer viewOrder, boolean baseInfo, String value) {}
}
