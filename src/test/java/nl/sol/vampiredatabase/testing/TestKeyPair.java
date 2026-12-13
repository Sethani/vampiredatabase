package nl.sol.vampiredatabase.testing;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;

public final class TestKeyPair {
  private TestKeyPair() {}

  public static void write(Path directory) throws Exception {
    var generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    var pair = generator.generateKeyPair();
    write(directory.resolve("publicKey.pem"), "PUBLIC KEY", pair.getPublic().getEncoded());
    write(directory.resolve("privateKey.pem"), "PRIVATE KEY", pair.getPrivate().getEncoded());
  }

  private static void write(Path file, String type, byte[] encoded) throws Exception {
    String body = Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(encoded);
    Files.writeString(
        file, "-----BEGIN " + type + "-----\n" + body + "\n-----END " + type + "-----\n");
  }
}
