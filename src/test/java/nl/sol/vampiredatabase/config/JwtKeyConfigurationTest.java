package nl.sol.vampiredatabase.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import nl.sol.vampiredatabase.testing.TestKeyPair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JwtKeyConfigurationTest {
  @TempDir Path directory;

  @Test
  void acceptsAnExternalPairAndRejectsMissingMismatchedAndClasspathKeys() throws Exception {
    Path first = Files.createDirectory(directory.resolve("first"));
    Path other = Files.createDirectory(directory.resolve("other"));
    TestKeyPair.write(first);
    TestKeyPair.write(other);
    String publicKey = "file:" + first.resolve("publicKey.pem");
    String privateKey = "file:" + first.resolve("privateKey.pem");
    assertDoesNotThrow(() -> JwtKeyConfiguration.validate(publicKey, privateKey));
    assertThrows(
        IllegalStateException.class,
        () -> JwtKeyConfiguration.validate(publicKey, "file:" + other.resolve("privateKey.pem")));
    assertThrows(
        IllegalStateException.class,
        () -> JwtKeyConfiguration.validate("keys/publicKey.pem", privateKey));
    Files.delete(first.resolve("privateKey.pem"));
    assertThrows(
        IllegalStateException.class, () -> JwtKeyConfiguration.validate(publicKey, privateKey));
  }
}
