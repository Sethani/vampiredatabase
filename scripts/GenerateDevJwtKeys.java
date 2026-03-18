import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

public class GenerateDevJwtKeys {
  public static void main(String[] args) throws Exception {
    if (args.length != 1) {
      throw new IllegalArgumentException("Expected output directory argument");
    }

    Path keyDir = Paths.get(args[0]);
    Path privateKeyPath = keyDir.resolve("privateKey.pem");
    Path publicKeyPath = keyDir.resolve("publicKey.pem");

    if (Files.exists(privateKeyPath) && Files.exists(publicKeyPath)) {
      return;
    }

    Files.createDirectories(keyDir);

    KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    KeyPair keyPair = generator.generateKeyPair();
    X509EncodedKeySpec publicKeySpec =
        KeyFactory.getInstance("RSA").getKeySpec(keyPair.getPublic(), X509EncodedKeySpec.class);

    writePem(privateKeyPath, "PRIVATE KEY", keyPair.getPrivate().getEncoded());
    writePem(publicKeyPath, "PUBLIC KEY", publicKeySpec.getEncoded());
  }

  private static void writePem(Path path, String type, byte[] bytes) throws IOException {
    String encoded =
        Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(bytes);
    String content = "-----BEGIN " + type + "-----\n" + encoded + "\n-----END " + type + "-----\n";
    Files.writeString(path, content, StandardCharsets.US_ASCII);
  }
}
