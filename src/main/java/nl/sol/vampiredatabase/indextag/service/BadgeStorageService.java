package nl.sol.vampiredatabase.indextag.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.InternalServerErrorException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.jboss.resteasy.reactive.multipart.FileUpload;

@ApplicationScoped
public class BadgeStorageService {

  private static final Set<String> ALLOWED_EXTENSIONS =
      Set.of(".png", ".jpg", ".jpeg", ".gif", ".webp");

  private final BadgeStorageConfig config;

  public BadgeStorageService(BadgeStorageConfig config) {
    this.config = config;
  }

  public String storeUploadedBadge(FileUpload badgeFile) {
    if (badgeFile == null) {
      return null;
    }

    String originalName = badgeFile.fileName();
    if (originalName == null || originalName.isBlank()) {
      throw new BadRequestException("Badge upload must include a filename");
    }

    String extension = extractExtension(originalName);
    if (!ALLOWED_EXTENSIONS.contains(extension)) {
      throw new BadRequestException("Badge uploads must be png, jpg, jpeg, gif, or webp");
    }

    Path uploadedFile = badgeFile.uploadedFile();
    try {
      long size = Files.size(uploadedFile);
      if (size <= 0) {
        throw new BadRequestException("Badge upload is empty");
      }
      if (size > config.maxSizeBytes()) {
        throw new BadRequestException("Badge upload exceeds the maximum allowed size");
      }

      Path directory = resolveStorageDirectory();
      Files.createDirectories(directory);

      String generatedFilename = UUID.randomUUID() + extension;
      Files.copy(uploadedFile, directory.resolve(generatedFilename), StandardCopyOption.REPLACE_EXISTING);
      return generatedFilename;
    } catch (BadRequestException exception) {
      throw exception;
    } catch (IOException exception) {
      throw new InternalServerErrorException("Failed to store badge upload", exception);
    }
  }

  private Path resolveStorageDirectory() {
    Path configuredDirectory = Path.of(config.directory()).normalize();
    if (config.allowExternalDirectory()) {
      return configuredDirectory;
    }

    Path projectRoot = Path.of("").toAbsolutePath().normalize();
    Path resolvedDirectory =
        configuredDirectory.isAbsolute()
            ? configuredDirectory
            : projectRoot.resolve(configuredDirectory).normalize();
    if (!resolvedDirectory.startsWith(projectRoot)) {
      throw new InternalServerErrorException(
          "Badge storage directory must stay inside the project root");
    }
    return resolvedDirectory;
  }

  private String extractExtension(String filename) {
    int extensionStart = filename.lastIndexOf('.');
    if (extensionStart < 0 || extensionStart == filename.length() - 1) {
      throw new BadRequestException("Badge upload must include a valid file extension");
    }
    return filename.substring(extensionStart).toLowerCase(Locale.ROOT);
  }
}
