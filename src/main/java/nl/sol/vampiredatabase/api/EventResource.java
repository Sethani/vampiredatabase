package nl.sol.vampiredatabase.api;

import io.quarkus.security.Authenticated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.validation.Valid;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.AuthService;
import nl.sol.vampiredatabase.common.model.PageResult;
import nl.sol.vampiredatabase.common.security.SecurityTagAccessService;
import nl.sol.vampiredatabase.event.model.EnrichedEventParticipant;
import nl.sol.vampiredatabase.event.model.EventAttendanceWriteRequest;
import nl.sol.vampiredatabase.event.model.EventParticipantEntryWriteRequest;
import nl.sol.vampiredatabase.event.model.EventParticipantsWriteRequest;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import nl.sol.vampiredatabase.event.service.EnrichedEventService;
import nl.sol.vampiredatabase.event.service.EventService;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantWriteRequest;
import nl.sol.vampiredatabase.eventparticipant.repository.EventParticipantRepository;
import nl.sol.vampiredatabase.eventparticipant.service.EventParticipantService;
import nl.sol.vampiredatabase.indextag.repository.IndexTagRepository;
import nl.sol.vampiredatabase.person.repository.PersonRepository;
import nl.sol.vampiredatabase.person.service.PersonSearchService;
import nl.sol.vampiredatabase.person.service.PersonService;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.repository.TagRepository;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;

@ApplicationScoped
@Path("/api/event")
@Produces(MediaType.APPLICATION_JSON)
public class EventResource {

  private final PersonService personService;
  private final EventParticipantRepository eventParticipantRepository;
  private final AuthService authService;
  private final EventService eventService;
  private final EnrichedEventService enrichedEventService;
  private final EventParticipantService eventParticipantService;
  private final PersonSearchService personSearchService;
  private final TagRepository tagRepository;
  private final IndexTagRepository indexTagRepository;
  private final PersonRepository personRepository;
  private final SecurityTagAccessService securityTagAccessService;
  private final DSLContext dsl;
  private final JsonWebToken jsonWebToken;

  public EventResource(
      AuthService authService,
      PersonService personService,
      EventParticipantRepository eventParticipantRepository,
      EventService eventService,
      EnrichedEventService enrichedEventService,
      EventParticipantService eventParticipantService,
      PersonSearchService personSearchService,
      TagRepository tagRepository,
      IndexTagRepository indexTagRepository,
      PersonRepository personRepository,
      SecurityTagAccessService securityTagAccessService,
      DSLContext dsl,
      JsonWebToken jsonWebToken) {
    this.authService = authService;
    this.personService = personService;
    this.eventParticipantRepository = eventParticipantRepository;
    this.eventService = eventService;
    this.enrichedEventService = enrichedEventService;
    this.eventParticipantService = eventParticipantService;
    this.personSearchService = personSearchService;
    this.tagRepository = tagRepository;
    this.indexTagRepository = indexTagRepository;
    this.personRepository = personRepository;
    this.securityTagAccessService = securityTagAccessService;
    this.dsl = dsl;
    this.jsonWebToken = jsonWebToken;
  }

  @GET
  @Authenticated
  @Tag(name = "Event")
  public Response listEvents(@QueryParam("page") Integer page, @QueryParam("size") Integer size) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      if (page != null || size != null) {
        return Response.ok(listVisiblePage(actor, page, size)).build();
      }
      return Response.ok(
              eventService.listVisible(actor).stream()
                  .map(event -> enrichedEventService.getCurrent(actor, event.entityId()))
                  .toList())
          .build();
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @GET
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Event")
  public Response getEvent(@PathParam("id") UUID id) {
    try {
      return Response.ok(
              enrichedEventService.getCurrent(
                  authService.activeAuthenticatedUser(jsonWebToken), id))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @GET
  @Path("/person/{personId}")
  @Authenticated
  @Tag(name = "Event")
  public Response listEventsForPerson(@PathParam("personId") UUID personId) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      personService.getCurrent(actor, personId);
      Set<UUID> attendedEvents =
          eventParticipantRepository.findCurrentByParticipantId(dsl, personId, actor.id()).stream()
              .map(row -> row.eventEntityId())
              .collect(java.util.stream.Collectors.toSet());
      return Response.ok(
              eventService.listVisible(actor).stream()
                  .filter(
                      event ->
                          personId.equals(event.hostId())
                              || attendedEvents.contains(event.entityId()))
                  .map(event -> enrichedEventService.getCurrent(actor, event.entityId()))
                  .toList())
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @PUT
  @Path("/{id}/attendance/{personId}")
  @Authenticated
  @Tag(name = "Event")
  public Response saveAttendance(
      @PathParam("id") UUID id,
      @PathParam("personId") UUID personId,
      @Valid EventAttendanceWriteRequest request) {
    if (request == null) throw new BadRequestException("Attendance is required");
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      UUID eventId = eventParticipantService.saveAttendance(actor, id, personId, request);
      return Response.ok(enrichedEventService.getCurrent(actor, eventId)).build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @GET
  @Path("/host/{personId}")
  @Authenticated
  @Tag(name = "Event")
  public Response listEventsForHost(@PathParam("personId") UUID personId) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      return Response.ok(
              eventService.listByHost(actor, personId).stream()
                  .map(event -> enrichedEventService.getCurrent(actor, event.entityId()))
                  .toList())
          .build();
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @GET
  @Path("/{id}/participants")
  @Authenticated
  @Tag(name = "Event")
  public Response listEventParticipants(@PathParam("id") UUID id) {
    try {
      return Response.ok(
              enrichedEventService
                  .getCurrent(authService.activeAuthenticatedUser(jsonWebToken), id)
                  .participants())
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @PUT
  @Path("/{id}/participants")
  @Authenticated
  @Tag(name = "Event")
  public Response replaceEventParticipants(
      @PathParam("id") UUID id, EventParticipantsWriteRequest request) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      UUID eventEntityId = eventService.getById(actor, id).entityId();
      LinkedHashMap<UUID, EventParticipantEntryWriteRequest> desiredParticipants =
          new LinkedHashMap<>();
      for (EventParticipantEntryWriteRequest participant :
          request == null || request.participants() == null
              ? List.<EventParticipantEntryWriteRequest>of()
              : request.participants()) {
        if (participant == null || participant.participantId() == null) {
          throw new IllegalArgumentException("Participant id is required");
        }
        requireCurrentPersonExists(participant.participantId());
        desiredParticipants.put(participant.participantId(), participant);
      }
      return Response.ok(
              replaceParticipants(
                  actor, eventEntityId, new ArrayList<>(desiredParticipants.values())))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @POST
  @Path("/{id}/participants/domain/{domainId}")
  @Authenticated
  @Tag(name = "Event")
  public Response addEventParticipantsFromDomain(
      @PathParam("id") UUID id, @PathParam("domainId") UUID domainId) {
    try {
      var actor = authService.activeAuthenticatedUser(jsonWebToken);
      UUID eventEntityId = eventService.getById(actor, id).entityId();
      LinkedHashMap<UUID, EventParticipantEntryWriteRequest> participantRequests =
          new LinkedHashMap<>();
      enrichedEventService.getCurrent(actor, eventEntityId).participants().stream()
          .forEach(
              entry ->
                  participantRequests.put(
                      entry.participant().participantEntityId(),
                      new EventParticipantEntryWriteRequest(
                          entry.participant().participantEntityId(),
                          entry.participant().hospitalityGranted(),
                          entry.participant().hospitalityComment())));
      findParticipantIdsForDomain(actor, domainId)
          .forEach(
              participantId ->
                  participantRequests.putIfAbsent(
                      participantId,
                      new EventParticipantEntryWriteRequest(participantId, true, null)));
      participantRequests.keySet().forEach(this::requireCurrentPersonExists);
      return Response.ok(
              replaceParticipants(
                  actor, eventEntityId, new ArrayList<>(participantRequests.values())))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  private List<EnrichedEventParticipant> replaceParticipants(
      nl.sol.vampiredatabase.auth.model.AuthenticatedUser actor,
      UUID eventEntityId,
      List<EventParticipantEntryWriteRequest> desiredParticipants) {
    var currentParticipants = enrichedEventService.getCurrent(actor, eventEntityId).participants();
    var currentByParticipantId =
        currentParticipants.stream()
            .collect(
                java.util.stream.Collectors.toMap(
                    entry -> entry.participant().participantEntityId(),
                    entry -> entry,
                    (left, right) -> left,
                    java.util.LinkedHashMap::new));

    currentParticipants.stream()
        .filter(
            entry ->
                desiredParticipants.stream()
                    .noneMatch(
                        desired ->
                            desired
                                .participantId()
                                .equals(entry.participant().participantEntityId())))
        .forEach(entry -> eventParticipantService.delete(actor, entry.participant().entityId()));

    desiredParticipants.forEach(
        desired -> {
          var current = currentByParticipantId.get(desired.participantId());
          if (current == null) {
            eventParticipantService.create(
                actor,
                new EventParticipantWriteRequest(
                    eventEntityId,
                    desired.participantId(),
                    "guest",
                    desired.hospitalityGranted(),
                    desired.hospitalityComment()));
            return;
          }

          eventParticipantService.update(
              actor,
              current.participant().entityId(),
              new EventParticipantWriteRequest(
                  eventEntityId,
                  desired.participantId(),
                  current.participant().status(),
                  desired.hospitalityGranted(),
                  desired.hospitalityComment()));
        });

    return enrichedEventService.getCurrent(actor, eventEntityId).participants();
  }

  private LinkedHashSet<UUID> findParticipantIdsForDomain(
      nl.sol.vampiredatabase.auth.model.AuthenticatedUser actor, UUID domainId) {
    LinkedHashSet<UUID> participantIds = new LinkedHashSet<>();
    Set<UUID> grantedTags = personRepository.findGrantedSecurityTags(dsl, actor.id());
    List<TagVersion> visibleCurrentTags =
        tagRepository.findAllCurrent(dsl, actor.id()).stream()
            .filter(
                tag ->
                    securityTagAccessService.canAccess(
                        actor,
                        tag.lastEdit().userId(),
                        tag.indexDataSecurityId(),
                        tag.privacyInd(),
                        grantedTags))
            .filter(TagVersion::statusCurrentInd)
            .toList();
    Set<UUID> inactiveTagIds = indexTagRepository.findInactiveCharacterTagIds(dsl);
    Set<UUID> inactivePersonIds =
        visibleCurrentTags.stream()
            .filter(tag -> inactiveTagIds.contains(tag.indexId()))
            .map(TagVersion::personId)
            .filter(java.util.Objects::nonNull)
            .collect(java.util.stream.Collectors.toSet());
    visibleCurrentTags.stream()
        .filter(tag -> domainId.equals(tag.indexId()) || domainId.equals(tag.relatedIndexTagId()))
        .map(TagVersion::personId)
        .filter(java.util.Objects::nonNull)
        .filter(personId -> !inactivePersonIds.contains(personId))
        .forEach(participantIds::add);
    return participantIds;
  }

  private void requireCurrentPersonExists(UUID personEntityId) {
    boolean exists =
        dsl.fetchExists(
            DSL.table(DSL.name("person")),
            DSL.field(DSL.name("person", "entity_id"), UUID.class)
                .eq(personEntityId)
                .and(DSL.field(DSL.name("person", "current_ind"), Boolean.class).eq(true)));
    if (!exists) {
      throw new NoSuchElementException("Person not found");
    }
  }

  private PageResult<nl.sol.vampiredatabase.event.model.EnrichedEvent> listVisiblePage(
      nl.sol.vampiredatabase.auth.model.AuthenticatedUser actor, Integer page, Integer size) {
    int effectivePage = page == null ? 0 : page;
    int effectiveSize = size == null ? 25 : size;
    if (effectivePage < 0) {
      throw new BadRequestException("Page must be 0 or greater");
    }
    if (effectiveSize < 1 || effectiveSize > 100) {
      throw new BadRequestException("Size must be between 1 and 100");
    }

    List<nl.sol.vampiredatabase.event.model.EnrichedEvent> events =
        eventService.listVisible(actor).stream()
            .map(event -> enrichedEventService.getCurrent(actor, event.entityId()))
            .toList();

    int totalElements = events.size();
    int totalPages =
        totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / effectiveSize);
    int fromIndex = Math.min(effectivePage * effectiveSize, totalElements);
    int toIndex = Math.min(fromIndex + effectiveSize, totalElements);
    return new PageResult<>(
        events.subList(fromIndex, toIndex),
        effectivePage,
        effectiveSize,
        totalElements,
        totalPages);
  }

  @POST
  @Authenticated
  @Tag(name = "Event")
  public Response createEvent(@Valid EventWriteRequest request) {
    try {
      return Response.ok(
              enrichedEventService.getCurrent(
                  authService.activeAuthenticatedUser(jsonWebToken),
                  eventService
                      .create(authService.activeAuthenticatedUser(jsonWebToken), request)
                      .entityId()))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @PUT
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Event")
  public Response updateEvent(@PathParam("id") UUID id, @Valid EventWriteRequest request) {
    try {
      return Response.ok(
              enrichedEventService.getCurrent(
                  authService.activeAuthenticatedUser(jsonWebToken),
                  eventService
                      .update(authService.activeAuthenticatedUser(jsonWebToken), id, request)
                      .entityId()))
          .build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (IllegalArgumentException exception) {
      throw new BadRequestException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }

  @DELETE
  @Path("/{id}")
  @Authenticated
  @Tag(name = "Event")
  public Response deleteEvent(@PathParam("id") UUID id) {
    try {
      eventService.delete(authService.activeAuthenticatedUser(jsonWebToken), id);
      return Response.noContent().build();
    } catch (NoSuchElementException exception) {
      throw new NotFoundException(exception.getMessage());
    } catch (SecurityException exception) {
      throw new ForbiddenException(exception.getMessage());
    }
  }
}
