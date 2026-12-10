package nl.sol.vampiredatabase.indexinfo.model;

import java.util.UUID;

public record IndexInfo(
    UUID id,
    String name,
    UUID indexDataSecurityId,
    Integer viewOrder,
    boolean baseInfo,
    String computedKind) {

  public IndexInfo(
      UUID id, String name, UUID indexDataSecurityId, Integer viewOrder, boolean baseInfo) {
    this(id, name, indexDataSecurityId, viewOrder, baseInfo, null);
  }

  public boolean editable() {
    return computedKind == null || computedKind.isBlank();
  }

  public boolean computed() {
    return !editable();
  }
}
