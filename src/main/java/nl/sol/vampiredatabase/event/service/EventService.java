package nl.sol.vampiredatabase.event.service;

import jakarta.enterprise.context.ApplicationScoped;
import nl.sol.vampiredatabase.common.metadata.ChangeSetRepository;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.common.versioning.AbstractVersionedService;
import nl.sol.vampiredatabase.event.model.EventVersion;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import nl.sol.vampiredatabase.event.repository.EventRepository;
import org.jooq.DSLContext;

@ApplicationScoped
public class EventService extends AbstractVersionedService<EventVersion, EventWriteRequest> {

  public EventService(
      DSLContext dsl,
      EventRepository eventRepository,
      ChangeSetRepository changeSetRepository,
      MetadataRepository metadataRepository,
      SecurityTagAccessService securityTagAccessService) {
    super(dsl, eventRepository, changeSetRepository, metadataRepository, securityTagAccessService);
  }

  @Override
  protected String itemType() {
    return "event";
  }

  @Override
  protected String notFoundMessage() {
    return "Event not found";
  }

  @Override
  protected String writeDeniedMessage() {
    return "User cannot write event with requested security";
  }

  @Override
  protected boolean isUnchanged(EventVersion current, EventWriteRequest request) {
    return java.util.Objects.equals(current.name(), request.name())
        && java.util.Objects.equals(current.address(), request.address())
        && java.util.Objects.equals(current.eventDate(), request.eventDate())
        && java.util.Objects.equals(current.startTime(), request.startTime())
        && java.util.Objects.equals(current.endTime(), request.endTime())
        && java.util.Objects.equals(current.domainId(), request.domainId())
        && java.util.Objects.equals(current.hostId(), request.hostId())
        && java.util.Objects.equals(current.description(), request.description())
        && java.util.Objects.equals(current.urlEn(), request.urlEn())
        && java.util.Objects.equals(current.urlDe(), request.urlDe())
        && java.util.Objects.equals(current.urlNl(), request.urlNl())
        && java.util.Objects.equals(current.indexDataSecurityId(), request.indexDataSecurityId())
        && current.privacyInd() == request.privacyInd();
  }
}
