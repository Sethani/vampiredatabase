package nl.sol.vampiredatabase.api.model;

import java.util.UUID;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

public class AdminIndexTagMultipartForm {

  @RestForm public String name;
  @RestForm public String badgeFilename;
  @RestForm("badgeFile") public FileUpload badgeFile;
  @RestForm public UUID parentTagId;
  @RestForm public UUID relatedIndexTagId;
  @RestForm public UUID relatedCategoryId;
  @RestForm public UUID categoryId;
  @RestForm public UUID indexDataSecurityId;
  @RestForm public Integer rankPoints;
}
