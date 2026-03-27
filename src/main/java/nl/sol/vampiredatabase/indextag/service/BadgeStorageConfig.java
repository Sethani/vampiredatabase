package nl.sol.vampiredatabase.indextag.service;

import io.smallrye.config.ConfigMapping;

@ConfigMapping(prefix = "app.badges")
public interface BadgeStorageConfig {

  String directory();

  long maxSizeBytes();

  boolean allowExternalDirectory();
}
