package nl.sol.vampiredatabase.indexinfo.model;

import java.util.UUID;

public record IndexInfoWriteRequest(
    String name, UUID indexDataSecurityId, boolean baseInfo, Integer viewOrder) {

  public IndexInfoWriteRequest(String name, UUID indexDataSecurityId) {
    this(name, indexDataSecurityId, false, null);
  }

  public IndexInfoWriteRequest(String name, UUID indexDataSecurityId, boolean baseInfo) {
    this(name, indexDataSecurityId, baseInfo, null);
  }
}
