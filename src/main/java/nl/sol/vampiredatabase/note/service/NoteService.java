package nl.sol.vampiredatabase.note.service;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.note.model.NoteVersion;
import nl.sol.vampiredatabase.note.model.NoteWriteRequest;
import nl.sol.vampiredatabase.note.repository.NoteRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class NoteService extends AbstractVersionedService<NoteVersion, NoteWriteRequest> {

  private final NoteRepository noteRepository;

  public NoteService(
      DSLContext dsl,
      NoteRepository noteRepository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService) {
    super(dsl, noteRepository, changeSetRepository, metadataRepository, securityTagAccessService);
    this.noteRepository = noteRepository;
  }

  @Override
  protected String itemType() {
    return "note";
  }

  @Override
  protected String notFoundMessage() {
    return "Note not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write note with requested security";
  }

  @Override
  protected boolean isUnchanged(NoteVersion current, NoteWriteRequest request) {
    return java.util.Objects.equals(current.itemType(), request.itemType())
        && java.util.Objects.equals(current.itemId(), request.itemId())
        && java.util.Objects.equals(current.value(), request.value())
        && java.util.Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd();
  }

  public List<NoteVersion> getCurrentForTarget(
      AuthenticatedUser actor, String itemType, UUID itemId) {
    return noteRepository.findCurrentByTarget(dsl(), itemType, itemId, actor.id());
  }

  public List<NoteVersion> getForTargetAt(
      AuthenticatedUser actor, String itemType, UUID itemId, OffsetDateTime timestamp) {
    return noteRepository.findByTargetAt(dsl(), itemType, itemId, timestamp, actor.id());
  }

  public List<NoteVersion> getAllForTarget(AuthenticatedUser actor, String itemType, UUID itemId) {
    return noteRepository.findAllByTarget(dsl(), itemType, itemId, actor.id());
  }
}
