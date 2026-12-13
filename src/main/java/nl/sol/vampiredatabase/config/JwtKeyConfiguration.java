package nl.sol.vampiredatabase.config;

import io.quarkus.runtime.StartupEvent;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Fail before accepting requests; no classpath key or generated production fallback. */
@ApplicationScoped
public class JwtKeyConfiguration {
  @ConfigProperty(name = "mp.jwt.verify.publickey.location")
  String publicLocation;

  @ConfigProperty(name = "smallrye.jwt.sign.key.location")
  String privateLocation;

  void onStart(@Observes @Priority(1) StartupEvent event) {
    validate(publicLocation, privateLocation);
  }

  static void validate(String publicLocation, String privateLocation) {
    try {
      KeyFactory factory = KeyFactory.getInstance("RSA");
      var publicKey =
          (RSAPublicKey)
              factory.generatePublic(new X509EncodedKeySpec(readPem(publicLocation, "PUBLIC KEY")));
      var privateKey =
          (RSAPrivateKey)
              factory.generatePrivate(
                  new PKCS8EncodedKeySpec(readPem(privateLocation, "PRIVATE KEY")));
      if (publicKey.getModulus().bitLength() < 2048) {
        throw new IllegalArgumentException();
      }
      byte[] challenge =
          "vampiredatabase-key-pair-check".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
      Signature signature = Signature.getInstance("SHA256withRSA");
      signature.initSign(privateKey);
      signature.update(challenge);
      byte[] signed = signature.sign();
      signature.initVerify(publicKey);
      signature.update(challenge);
      if (!signature.verify(signed)) {
        throw new IllegalArgumentException();
      }
    } catch (Exception exception) {
      // Do not leak key material, filesystem paths or parsing diagnostics in startup logs.
      throw new IllegalStateException(
          "JWT requires readable, matching external RSA keys (2048 bits or stronger)");
    }
  }

  private static byte[] readPem(String location, String type) throws Exception {
    if (location == null || !location.startsWith("file:")) {
      throw new IllegalArgumentException();
    }
    Path path = Path.of(location.substring("file:".length()));
    if (!Files.isRegularFile(path) || Files.size(path) > 16384) {
      throw new IllegalArgumentException();
    }
    String pem = Files.readString(path).trim();
    String begin = "-----BEGIN " + type + "-----";
    String end = "-----END " + type + "-----";
    if (!pem.startsWith(begin) || !pem.endsWith(end)) {
      throw new IllegalArgumentException();
    }
    return Base64.getDecoder()
        .decode(pem.substring(begin.length(), pem.length() - end.length()).replaceAll("\\s", ""));
  }
}
