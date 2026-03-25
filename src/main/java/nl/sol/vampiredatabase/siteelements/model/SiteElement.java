package nl.sol.vampiredatabase.siteelements.model;

import java.util.UUID;

public record SiteElement(UUID id, String translationKey, String page, String description) {
}
