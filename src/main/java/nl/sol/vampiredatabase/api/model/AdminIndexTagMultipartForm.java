package nl.sol.vampiredatabase.api.model;

import java.util.UUID;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

public record AdminIndexTagMultipartForm(
    @RestForm String name,
    @RestForm String badgeFilename,
    @RestForm FileUpload badgeFile,
    @RestForm UUID parentTagId,
    @RestForm UUID relatedIndexTagId,
    @RestForm UUID relatedCategoryId,
    @RestForm UUID categoryId,
    @RestForm UUID indexDataSecurityId,
    @RestForm short rankPoints) {}
