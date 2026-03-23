package nl.sol.vampiredatabase.searchlayout.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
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

  public PersonSearchLayoutService(DSLContext dsl, PersonSearchLayoutRepository repository) {
    this.dsl = dsl;
    this.repository = repository;
  }

  public List<PersonSearchLayout> listForUser(UUID userId) {
    return repository.findAllByUserId(dsl, userId);
  }

  public PersonSearchLayout getById(UUID userId, UUID layoutId) {
    return repository
        .findById(dsl, userId, layoutId)
        .orElseThrow(() -> new NoSuchElementException("Search layout not found"));
  }

  public PersonSearchLayout getDefault(UUID userId) {
    return repository
        .findDefaultByUserId(dsl, userId)
        .orElseThrow(() -> new NoSuchElementException("Default search layout not found"));
  }

  public PersonSearchLayout create(UUID userId, PersonSearchLayoutRequest request) {
    PersonSearchLayoutCommand command = validate(request);
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          boolean defaultLayout =
              command.defaultLayout() || repository.countByUserId(tx, userId) == 0;
          PersonSearchLayoutCommand normalized =
              new PersonSearchLayoutCommand(
                  command.name(),
                  defaultLayout,
                  command.infoIndexIds(),
                  command.tagCategoryIds(),
                  command.sort());
          try {
            if (normalized.defaultLayout()) {
              repository.clearDefaultForUser(tx, userId);
            }
            UUID layoutId = repository.insert(tx, userId, normalized);
            return repository.findById(tx, userId, layoutId).orElseThrow();
          } catch (DataAccessException exception) {
            throw new BadRequestException("Invalid or duplicate search layout");
          }
        });
  }

  public PersonSearchLayout update(UUID userId, UUID layoutId, PersonSearchLayoutRequest request) {
    PersonSearchLayoutCommand command = validate(request);
    return dsl.transactionResult(
        configuration -> {
          DSLContext tx = configuration.dsl();
          repository
              .findById(tx, userId, layoutId)
              .orElseThrow(() -> new NoSuchElementException("Search layout not found"));
          try {
            if (command.defaultLayout()) {
              repository.clearDefaultForUser(tx, userId);
            }
            boolean updated = repository.update(tx, userId, layoutId, command);
            if (!updated) {
              throw new NoSuchElementException("Search layout not found");
            }
            return repository.findById(tx, userId, layoutId).orElseThrow();
          } catch (DataAccessException exception) {
            throw new BadRequestException("Invalid or duplicate search layout");
          }
        });
  }

  public void delete(UUID userId, UUID layoutId) {
    if (!repository.delete(dsl, userId, layoutId)) {
      throw new NoSuchElementException("Search layout not found");
    }
  }

  private PersonSearchLayoutCommand validate(PersonSearchLayoutRequest request) {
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
        Boolean.TRUE.equals(request.getDefaultLayout()),
        infoIndexIds,
        tagCategoryIds,
        sort);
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
