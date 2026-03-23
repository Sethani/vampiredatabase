package nl.sol.vampiredatabase.indexinfo.model;

import java.util.UUID;

public record IndexInfoWriteRequest(String name, UUID indexDataSecurityId, boolean baseInfo) {

  public IndexInfoWriteRequest(String name, UUID indexDataSecurityId) {
    this(name, indexDataSecurityId, false);
  }
}
