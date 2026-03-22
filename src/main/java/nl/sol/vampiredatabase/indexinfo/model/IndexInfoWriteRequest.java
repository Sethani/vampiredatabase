package nl.sol.vampiredatabase.indexinfo.model;

import java.util.UUID;

public record IndexInfoWriteRequest(String name, UUID indexDataSecurityId) {}
