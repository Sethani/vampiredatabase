import { derivePersonDisplayLabel, formatDisplayLabel } from "/js/labels.js";

export function buildTagDefinitionMap(tagDefinitions) {
    return new Map((tagDefinitions || []).map((tag) => [tag.id, tag]));
}

export function categoryHasBadgeSupport(categoryId, tagDefinitionById) {
    if (!categoryId) {
        return false;
    }

    for (const definition of tagDefinitionById.values()) {
        if (definition?.categoryId === categoryId && definition?.badgeFilename) {
            return true;
        }
    }

    return false;
}

export function collectBadgeMatchesFromTags(tags, tagDefinitionById, options = {}) {
    const matches = new Map();
    const categoryId = options.categoryId || null;

    walkTags(tags, (tag) => {
        collectDefinitionChainMatches(matches, tag?.indexId || null, tag, tagDefinitionById, categoryId, "self");

        if (tag?.target?.type === "tag" && tag?.target?.id) {
            collectDefinitionChainMatches(matches, tag.target.id, tag, tagDefinitionById, categoryId, "target-tag");
        }
    });

    return [...matches.values()];
}

export function createBadgeStrip(badges, className = "badge-strip") {
    const wrapper = document.createElement("div");
    wrapper.className = className;

    (badges || []).forEach((badge) => {
        const item = document.createElement("figure");
        item.className = "badge-item";
        item.title = [badge.displayName, badge.contextLabel].filter(Boolean).join(" - ");

        const content = badge.href
            ? document.createElement("a")
            : document.createElement("div");
        content.className = "badge-link";

        if (badge.href) {
            content.href = badge.href;
        }

        const image = document.createElement("img");
        image.className = "badge-image";
        image.src = `/badges/${encodeURIComponent(badge.badgeFilename)}`;
        image.alt = badge.displayName || "Badge";
        image.loading = "lazy";
        content.appendChild(image);

        if (badge.displayName) {
            const label = document.createElement("div");
            label.className = "badge-label";
            label.textContent = badge.displayName;
            content.appendChild(label);
        }

        if (badge.contextLabel) {
            const context = badge.contextHref
                ? document.createElement("a")
                : document.createElement("div");
            context.className = "badge-context";
            context.textContent = badge.contextLabel;
            if (badge.contextHref) {
                context.href = badge.contextHref;
            }
            content.appendChild(context);
        }

        item.appendChild(content);
        wrapper.appendChild(item);
    });

    return wrapper;
}

function collectDefinitionChainMatches(matches, startId, sourceTag, tagDefinitionById, categoryId, origin) {
    let currentId = startId;
    const seen = new Set();

    while (currentId && !seen.has(currentId)) {
        seen.add(currentId);
        const definition = tagDefinitionById.get(currentId);
        if (!definition) {
            break;
        }

        if ((!categoryId || definition.categoryId === categoryId) && definition.badgeFilename && !matches.has(definition.id)) {
            matches.set(definition.id, buildBadgeMatch(definition, sourceTag, origin, tagDefinitionById));
        }

        currentId = definition.parentTagId || null;
    }
}

function buildBadgeMatch(definition, sourceTag, origin, tagDefinitionById) {
    const displayName = formatDisplayLabel(definition.displayName || definition.name || "");
    const target = sourceTag?.target || null;
    const href = buildTagHref(definition.id, definition.categoryId);
    let contextLabel = "";
    let contextHref = "";

    if (target?.type === "person" && target?.id) {
        contextLabel = derivePersonDisplayLabel(target.person || target, "Person");
        contextHref = `/person.html?id=${encodeURIComponent(target.id)}`;
    } else if (origin === "target-tag" && sourceTag?.name) {
        contextLabel = `via ${formatDisplayLabel(sourceTag.name)}`;
    } else if (target?.type === "tag" && target?.id) {
        const targetDefinition = tagDefinitionById.get(target.id);
        contextLabel = formatDisplayLabel(target.name || "");
        contextHref = buildTagHref(target.id, targetDefinition?.categoryId || "");
    }

    return {
        id: definition.id,
        categoryId: definition.categoryId,
        displayName,
        badgeFilename: definition.badgeFilename,
        href,
        contextLabel,
        contextHref
    };
}

function buildTagHref(tagId, categoryId) {
    if (!tagId || !categoryId) {
        return "";
    }
    return `/?categoryId=${encodeURIComponent(categoryId)}&tagIndexId=${encodeURIComponent(tagId)}`;
}

function walkTags(tags, visitor) {
    (tags || []).forEach((tag) => {
        visitor(tag);
        walkTags(tag.children || [], visitor);
    });
}
