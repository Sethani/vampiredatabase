package nl.sol.vampiredatabase.searchlayout.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.AuthConfig;
import nl.sol.vampiredatabase.generated.model.PersonSearchLayoutRequest;
import nl.sol.vampiredatabase.generated.model.PersonSort;
import nl.sol.vampiredatabase.searchlayout.model.PersonSearchLayout;
import nl.sol.vampiredatabase.searchlayout.model.PersonSearchLayoutCommand;
import nl.sol.vampiredatabase.searchlayout.model.PersonSearchLayoutSort;
import nl.sol.vampiredatabase.searchlayout.repository.PersonSearchLayoutRepository;
import org.jooq.DSLContext;
import org.jooq.exception.DataAccessException;

@ApplicationScoped
public class PersonSearchLayoutService {

  private final DSLContext dsl;
  private final PersonSearchLayoutRepository repository;
  private final AuthConfig authConfig;

  public PersonSearchLayoutService(
      DSLContext dsl, PersonSearchLayoutRepository repository, AuthConfig authConfig) {
    this.dsl = dsl;
    this.repository = repository;
    this.authConfig = authConfig;
  }

  public List<PersonSearchLayout> listForUser(AuthenticatedUser actor) {
    return repository.findAllAccessibleByUserId(dsl, actor.id());
  }

  public PersonSearchLayout getById(AuthenticatedUser actor, UUID layoutId) {
    return repository
        .findAccessibleById(dsl, actor.id(), layoutId)
        .orElseThrow(() -> new NoSuchElementException("Search layout not found"));
  }

  public PersonSearchLayout getDefault(AuthenticatedUser actor) {
    return repository
        .findDefaultByUserId(dsl, actor.id())
        .or(() -> repository.findGlobalDefault(dsl))
        .orElseThrow(() -> new NoSuchElementException("Default search layout not found"));
  }

  public PersonSearchLayout create(AuthenticatedUser actor, PersonSearchLayoutRequest request) {
    PersonSearchLayoutCommand command = validate(actor, request);
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          boolean defaultLayout =
              !command.sharedLayout()
                  && (command.defaultLayout()
                      || repository.countPersonalByUserId(tx, actor.id()) == 0);
          PersonSearchLayoutCommand normalized =
              new PersonSearchLayoutCommand(
                  command.name(),
                  command.sharedLayout(),
                  defaultLayout,
                  command.globalDefaultLayout(),
                  command.showBadges(),
                  command.infoIndexIds(),
                  command.tagCategoryIds(),
                  command.sort());
          try {
            if (normalized.defaultLayout()) {
              repository.clearDefaultForUser(tx, actor.id());
            }
            if (normalized.globalDefaultLayout()) {
              repository.clearGlobalDefault(tx);
            }
            UUID layoutId = repository.insert(tx, actor.id(), normalized);
            return repository.findAccessibleById(tx, actor.id(), layoutId).orElseThrow();
          } catch (DataAccessException exception) {
            throw new BadRequestException("Invalid or duplicate search layout");
          }
        });
  }

  public PersonSearchLayout update(
      AuthenticatedUser actor, UUID layoutId, PersonSearchLayoutRequest request) {
    PersonSearchLayoutCommand command = validate(actor, request);
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          PersonSearchLayout existing =
              repository
                  .findAccessibleById(tx, actor.id(), layoutId)
                  .orElseThrow(() -> new NoSuchElementException("Search layout not found"));
          requireCanManage(actor, existing);
          if (existing.sharedLayout() != command.sharedLayout()) {
            throw new BadRequestException("Search layout sharing cannot be changed");
          }
          try {
            if (command.defaultLayout()) {
              repository.clearDefaultForUser(tx, actor.id());
            }
            if (command.globalDefaultLayout()) {
              repository.clearGlobalDefault(tx);
            }
            boolean updated = repository.update(tx, layoutId, command);
            if (!updated) {
              throw new NoSuchElementException("Search layout not found");
            }
            return repository.findAccessibleById(tx, actor.id(), layoutId).orElseThrow();
          } catch (DataAccessException exception) {
            throw new BadRequestException("Invalid or duplicate search layout");
          }
        });
  }

  public void delete(AuthenticatedUser actor, UUID layoutId) {
    PersonSearchLayout existing =
        repository
            .findAccessibleById(dsl, actor.id(), layoutId)
            .orElseThrow(() -> new NoSuchElementException("Search layout not found"));
    requireCanManage(actor, existing);
    if (!repository.delete(dsl, layoutId)) {
      throw new NoSuchElementException("Search layout not found");
    }
  }

  private PersonSearchLayoutCommand validate(
      AuthenticatedUser actor, PersonSearchLayoutRequest request) {
    if (request == null) {
      throw new BadRequestException("Search layout payload is required");
    }

    String name = request.getName() == null ? null : request.getName().trim();
    if (name == null || name.isEmpty()) {
      throw new BadRequestException("Search layout name is required");
    }

    List<UUID> infoIndexIds = normalizeIds(request.getInfoIndexIds());
    List<UUID> tagCategoryIds = normalizeIds(request.getTagCategoryIds());
    PersonSearchLayoutSort sort = normalizeSort(request.getSort());
    boolean sharedLayout = Boolean.TRUE.equals(request.getSharedLayout());
    boolean defaultLayout = Boolean.TRUE.equals(request.getDefaultLayout());
    boolean globalDefaultLayout = Boolean.TRUE.equals(request.getGlobalDefaultLayout());
    boolean showBadges = Boolean.TRUE.equals(request.getShowBadges());

    if (sharedLayout && !isAdmin(actor)) {
      throw new ForbiddenException("Admin permission required for shared search layouts");
    }
    if (globalDefaultLayout && !sharedLayout) {
      throw new BadRequestException("Global default search layout must be shared");
    }
    if (sharedLayout && defaultLayout) {
      throw new BadRequestException("Shared search layouts cannot be personal defaults");
    }

    if (repository.countExistingInfoIndexIds(dsl, infoIndexIds) != infoIndexIds.size()) {
      throw new BadRequestException("One or more info index ids do not exist");
    }
    if (repository.countExistingTagCategoryIds(dsl, tagCategoryIds) != tagCategoryIds.size()) {
      throw new BadRequestException("One or more tag category ids do not exist");
    }
    if (sort != null && sort.infoIndexId() != null) {
      if (repository.countExistingInfoIndexIds(dsl, List.of(sort.infoIndexId())) != 1) {
        throw new BadRequestException("Sort info index does not exist");
      }
    }
    if (sort != null && sort.tagCategoryId() != null) {
      if (repository.countExistingTagCategoryIds(dsl, List.of(sort.tagCategoryId())) != 1) {
        throw new BadRequestException("Sort tag category does not exist");
      }
    }

    return new PersonSearchLayoutCommand(
        name,
        sharedLayout,
        defaultLayout,
        globalDefaultLayout,
        showBadges,
        infoIndexIds,
        tagCategoryIds,
        sort);
  }

  private void requireCanManage(AuthenticatedUser actor, PersonSearchLayout layout) {
    if (!layout.sharedLayout()) {
      return;
    }
    if (!isAdmin(actor)) {
      throw new ForbiddenException("Admin permission required for shared search layouts");
    }
  }

  private boolean isAdmin(AuthenticatedUser actor) {
    return actor.permissions().contains(authConfig.adminRole());
  }

  private List<UUID> normalizeIds(List<UUID> ids) {
    if (ids == null || ids.isEmpty()) {
      return List.of();
    }
    Set<UUID> unique = new LinkedHashSet<>(ids);
    return List.copyOf(unique);
  }

  private PersonSearchLayoutSort normalizeSort(PersonSort sort) {
    if (sort == null) {
      return null;
    }
    if (sort.getDirection() == null) {
      throw new BadRequestException("Sort direction is required when sort is provided");
    }

    int targets = 0;
    if (sort.getPersonField() != null) {
      targets++;
    }
    if (sort.getInfoIndexId() != null) {
      targets++;
    }
    if (sort.getTagCategoryId() != null) {
      targets++;
    }
    if (targets != 1) {
      throw new BadRequestException("Sort must target exactly one field");
    }

    return new PersonSearchLayoutSort(
        sort.getDirection().toString(),
        sort.getPersonField() == null ? null : sort.getPersonField().toString(),
        sort.getInfoIndexId(),
        sort.getTagCategoryId());
  }
}
