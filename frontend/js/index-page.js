import { initializeShell, setDocumentTitle } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { buildTagDefinitionMap, categoryHasBadgeSupport, collectBadgeMatchesFromTags, createBadgeStrip } from "/js/badges.js";
import { formatDisplayLabel } from "/js/labels.js";
import { noteApi, personSearchApi, personSearchLayoutApi, referenceApi } from "/js/resources.js";
import { renderTable } from "/js/ui/table.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";

const STORAGE_KEY = "vd.personSearch.state.v2";
const CUSTOM_LAYOUT_ID = "__custom__";
const PANEL_FIELDS = "fields";
const PANEL_FILTERS = "filters";
const PANEL_SORTING = "sorting";
const MIN_PAGE_SIZE = 10;
const MAX_PAGE_SIZE = 100;

const PAGE = document.body.dataset.page || "home";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}
const isAdmin = Array.isArray(user?.permissions) && user.permissions.includes("Admin");

const t = await loadTranslationsMap(PAGE, true);

const routeParams = new URLSearchParams(window.location.search);
const lockedPersonId = routeParams.get("personId");
const lockedCategoryId = routeParams.get("categoryId");
const lockedTagIndexId = routeParams.get("tagIndexId");

const searchForm = document.getElementById("search-form");
const searchText = document.getElementById("search-text");
const layoutSelect = document.getElementById("layout-select");
const layoutNameInput = document.getElementById("layout-name-input");
const layoutGeneralUseField = document.getElementById("layout-general-use-field");
const layoutGeneralUseCheckbox = document.getElementById("layout-general-use");
const layoutDefaultCheckbox = document.getElementById("layout-default");
const layoutSaveButton = document.getElementById("layout-save");
const layoutUpdateButton = document.getElementById("layout-update");
const layoutDeleteButton = document.getElementById("layout-delete");
const layoutStatus = document.getElementById("layout-status");
const resetButton = document.getElementById("search-reset");
const searchAdvancedToggle = document.getElementById("toggle-search-advanced");
const searchAdvancedPanel = document.getElementById("search-advanced-panel");
const searchStatus = document.getElementById("search-status");
const resultCount = document.getElementById("result-count");
const resultActions = document.getElementById("result-actions");
const searchScope = document.getElementById("search-scope");
const searchPageTitle = document.getElementById("search-page-title");
const resultsRoot = document.getElementById("search-results");
const paginationControls = [...document.querySelectorAll(".js-pagination-controls")].map((form) => ({
    form,
    firstButton: form.querySelector('[data-page-action="first"]'),
    previousButton: form.querySelector('[data-page-action="previous"]'),
    input: form.querySelector("[data-page-input]"),
    sizeInput: form.querySelector("[data-page-size-input]"),
    total: form.querySelector("[data-page-total]"),
    goButton: form.querySelector('[data-page-action="go"]'),
    nextButton: form.querySelector('[data-page-action="next"]'),
    lastButton: form.querySelector('[data-page-action="last"]')
}));
const tagContextCard = document.getElementById("tag-context-card");
const tagContextTitle = document.getElementById("tag-context-title");
const tagContextNotes = document.getElementById("tag-context-notes");

const fieldsToggle = document.getElementById("toggle-fields");
const filtersToggle = document.getElementById("toggle-filters");
const sortingToggle = document.getElementById("toggle-sorting");
const badgesToggle = document.getElementById("toggle-badges");
const fieldsCount = document.getElementById("fields-count");
const filtersCount = document.getElementById("filters-count");
const sortingCount = document.getElementById("sorting-count");

const fieldsPanel = document.getElementById("fields-panel");
const filtersPanel = document.getElementById("filters-panel");
const sortingPanel = document.getElementById("sorting-panel");
const panelCloseButtons = document.querySelectorAll("[data-close-panel]");

const fieldsList = document.getElementById("fields-list");
const addInfoFieldSelect = document.getElementById("add-info-field-select");
const addTagFieldSelect = document.getElementById("add-tag-field-select");
const addInfoFieldButton = document.getElementById("add-info-field-button");
const addTagFieldButton = document.getElementById("add-tag-field-button");

const activeFiltersRoot = document.getElementById("active-filters");
const filterCategorySelect = document.getElementById("filter-category-select");
const filterTagSelect = document.getElementById("filter-tag-select");
const filterInfoSelect = document.getElementById("filter-info-select");
const filterInfoValue = document.getElementById("filter-info-value");
const filterTagNegated = document.getElementById("filter-tag-negated");
const filterInfoNegated = document.getElementById("filter-info-negated");
const addTagFilterButton = document.getElementById("add-tag-filter-button");
const addInfoFilterButton = document.getElementById("add-info-filter-button");

const sortList = document.getElementById("sort-list");
const sortFieldSelect = document.getElementById("sort-field-select");
const addSortFieldButton = document.getElementById("add-sort-field-button");

const [infoTypes, categories, tagDefinitions] = await Promise.all([
    referenceApi.infoTypes().catch(() => []),
    referenceApi.categories().catch(() => []),
    referenceApi.tagDefinitions().catch(() => [])
]);

const categoryTagsById = new Map(
    await Promise.all(
        categories.map(async (category) => [
            category.id,
            await referenceApi.categoryTags(category.id).catch(() => [])
        ])
    )
);

const visibleInfoIds = new Set(infoTypes.map((item) => item.id));
const visibleCategoryIds = new Set(categories.map((item) => item.id));
const visibleTagIdsByCategory = new Map(
    [...categoryTagsById.entries()].map(([categoryId, tags]) => [categoryId, new Set(tags.map((tag) => tag.id))])
);
const effectiveLockedCategoryId = lockedCategoryId || findCategoryIdForTagIndex(lockedTagIndexId);
const infoNameById = new Map(infoTypes.map((item) => [item.id, formatDisplayLabel(item.displayName)]));
const categoryNameById = new Map(categories.map((item) => [item.id, formatDisplayLabel(item.displayName)]));
const tagNameById = new Map(
    [...categoryTagsById.values()].flat().map((tag) => [tag.id, formatDisplayLabel(tag.displayName)])
);
const tagDefinitionById = buildTagDefinitionMap(tagDefinitions);
const filterCategories = categories.filter((category) => {
    const visibleTags = categoryTagsById.get(category.id) || [];
    return visibleTags.length > 0 || category.id === effectiveLockedCategoryId;
});
let layouts = [];
let defaultLayout = null;
let layoutById = new Map();

let openPanel = null;
let advancedFiltersOpen = false;
let activeDragState = null;
let activeTouchDragState = null;
let lastSearchResponse = null;
let selectedTagDetails = await loadSelectedTagContext();
await reloadLayouts();
let selectedLayoutId = resolveInitialLayoutId();
let currentState = resolveInitialState();
prefillLayoutEditor(layoutById.get(selectedLayoutId) || null);

renderAll();
renderResultActions();
updateScopeText(selectedTagDetails);
await runSearch();

searchForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    commitAnyData();
    currentState.page = 0;
    renderAll();
    await runSearch();
});

layoutSelect.addEventListener("change", async () => {
    if (layoutSelect.value === CUSTOM_LAYOUT_ID) {
        renderLayoutSelect();
        return;
    }

    selectedLayoutId = layoutSelect.value || "";
    currentState = profileStateFor(selectedLayoutId);
    prefillLayoutEditor(layoutById.get(selectedLayoutId) || null);
    renderAll();
    await runSearch();
});

layoutSaveButton?.addEventListener("click", async () => {
    await saveCurrentLayout();
});

layoutUpdateButton?.addEventListener("click", async () => {
    await updateSelectedLayout();
});

layoutDeleteButton?.addEventListener("click", async () => {
    await deleteSelectedLayout();
});

resetButton.addEventListener("click", async () => {
    currentState = profileStateFor(selectedLayoutId);
    renderAll();
    await runSearch();
});

searchAdvancedToggle?.addEventListener("click", () => {
    if (advancedFiltersOpen || openPanel !== null) {
        closeAdvancedControls();
        return;
    }
    advancedFiltersOpen = true;
    renderAdvancedControls();
});

fieldsToggle.addEventListener("click", () => togglePanel(PANEL_FIELDS));
filtersToggle.addEventListener("click", () => togglePanel(PANEL_FILTERS));
sortingToggle.addEventListener("click", () => togglePanel(PANEL_SORTING));
badgesToggle?.addEventListener("click", () => {
    currentState.showBadges = !currentState.showBadges;
    renderAll();
    if (lastSearchResponse) {
        renderResults(lastSearchResponse);
    }
});
panelCloseButtons.forEach((button) => {
    button.addEventListener("click", () => {
        openPanel = null;
        renderAll();
    });
});

addInfoFieldButton.addEventListener("click", async () => {
    const infoIndexId = addInfoFieldSelect.value;
    if (!infoIndexId) {
        return;
    }

    commitAnyData();
    if (!currentState.displayColumns.some((column) => column.type === "info" && column.id === infoIndexId)) {
        currentState.displayColumns.push({ type: "info", id: infoIndexId });
    }
    normalizeCurrentState();
    currentState.page = 0;
    renderAll();
    await runSearch();
});

addTagFieldButton.addEventListener("click", async () => {
    const categoryId = addTagFieldSelect.value;
    if (!categoryId) {
        return;
    }

    commitAnyData();
    if (!currentState.displayColumns.some((column) => column.type === "tag" && column.id === categoryId)) {
        currentState.displayColumns.push({ type: "tag", id: categoryId });
    }
    normalizeCurrentState();
    currentState.page = 0;
    renderAll();
    await runSearch();
});

filterCategorySelect.addEventListener("change", () => {
    renderTagFilterOptions();
});

addTagFilterButton.addEventListener("click", async () => {
    const categoryId = filterCategorySelect.value;
    const tagIndexId = filterTagSelect.value;
    if (!categoryId || !tagIndexId) {
        return;
    }

    commitAnyData();
    currentState.filters.tags = currentState.filters.tags.filter((item) => item.categoryId !== categoryId);
    currentState.filters.tags.push({
        categoryId,
        indexId: tagIndexId,
        negated: Boolean(filterTagNegated?.checked)
    });
    if (filterTagNegated) {
        filterTagNegated.checked = false;
    }
    normalizeCurrentState();
    currentState.page = 0;
    renderAll();
    await runSearch();
});

addInfoFilterButton.addEventListener("click", async () => {
    const infoIndexId = filterInfoSelect.value;
    const value = filterInfoValue.value.trim();
    if (!infoIndexId || !value) {
        return;
    }

    commitAnyData();
    currentState.filters.infos = currentState.filters.infos.filter((item) => item.indexId !== infoIndexId);
    currentState.filters.infos.push({
        indexId: infoIndexId,
        value,
        negated: Boolean(filterInfoNegated?.checked)
    });
    filterInfoValue.value = "";
    if (filterInfoNegated) {
        filterInfoNegated.checked = false;
    }
    normalizeCurrentState();
    currentState.page = 0;
    renderAll();
    await runSearch();
});

addSortFieldButton.addEventListener("click", async () => {
    const descriptor = decodeSortTarget(sortFieldSelect.value);
    if (!descriptor) {
        return;
    }

    commitAnyData();
    upsertSortRule(descriptor, "desc");
    currentState.page = 0;
    renderAll();
    await runSearch();
});

paginationControls.forEach((control) => {
    control.form.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (await applyTypedPageSize(control.sizeInput)) {
            return;
        }
        await goToTypedPage(control.input);
    });
    control.firstButton?.addEventListener("click", async () => {
        await goToPage(0);
    });
    control.previousButton?.addEventListener("click", async () => {
        await goToPage(currentState.page - 1);
    });
    control.nextButton?.addEventListener("click", async () => {
        await goToPage(currentState.page + 1);
    });
    control.lastButton?.addEventListener("click", async () => {
        await goToPage(effectiveTotalPages(lastSearchResponse) - 1);
    });
});

function resolveInitialLayoutId() {
    const stored = readStoredState();
    if (stored?.selectedLayoutId && layoutById.has(stored.selectedLayoutId)) {
        return stored.selectedLayoutId;
    }
    if (defaultLayout?.id) {
        return defaultLayout.id;
    }
    return "";
}

function resolveInitialState() {
    const stored = readStoredState();
    if (stored?.currentState) {
        return normalizeEditableState(stored.currentState);
    }
    return profileStateFor(selectedLayoutId);
}

function profileStateFor(layoutId) {
    const layout = layoutById.get(layoutId);
    if (!layout) {
        return emptyEditableState();
    }
    return normalizeEditableState({
        page: 0,
        size: 25,
        showBadges: Boolean(layout.showBadges),
        filters: {},
        projection: {
            infoIndexIds: [...(layout.infoIndexIds || [])],
            tagCategoryIds: [...(layout.tagCategoryIds || [])]
        },
        displayColumns: buildDefaultDisplayColumns({
            infoIndexIds: layout.infoIndexIds || [],
            tagCategoryIds: layout.tagCategoryIds || []
        }),
        sort: layout.sort ? [layout.sort] : []
    });
}

function emptyEditableState() {
    return {
        page: 0,
        size: 25,
        showBadges: false,
        filters: {
            anyData: "",
            infos: [],
            tags: []
        },
        projection: {
            infoIndexIds: [],
            tagCategoryIds: []
        },
        displayColumns: [],
        sort: []
    };
}

function normalizeEditableState(nextState) {
    const state = nextState || {};
    const projection = sanitizeProjection(state.projection);
    const displayColumns = sanitizeDisplayColumns(state.displayColumns, projection);
    return {
        page: Number.isInteger(state.page) && state.page >= 0 ? state.page : 0,
        size: clampPageSize(state.size),
        showBadges: Boolean(state.showBadges),
        filters: sanitizeFilters(state.filters),
        projection: projectionFromDisplayColumns(displayColumns),
        displayColumns,
        sort: sanitizeSort(state.sort)
    };
}

function normalizeCurrentState() {
    currentState = normalizeEditableState(currentState);
}

function sanitizeProjection(projection) {
    return {
        infoIndexIds: uniqueIds(projection?.infoIndexIds).filter((id) => visibleInfoIds.has(id)),
        tagCategoryIds: uniqueIds(projection?.tagCategoryIds).filter((id) => visibleCategoryIds.has(id))
    };
}

function buildDefaultDisplayColumns(projection) {
    return [
        ...projection.infoIndexIds.map((id) => ({ type: "info", id })),
        ...projection.tagCategoryIds.map((id) => ({ type: "tag", id }))
    ];
}

function sanitizeDisplayColumns(displayColumns, projection) {
    const source = Array.isArray(displayColumns) && displayColumns.length > 0
        ? displayColumns
        : buildDefaultDisplayColumns(projection);

    const sanitized = [];
    const seen = new Set();

    source.forEach((column) => {
        const type = column?.type;
        const id = column?.id;
        if (type === "info" && visibleInfoIds.has(id)) {
            const key = `info:${id}`;
            if (!seen.has(key)) {
                seen.add(key);
                sanitized.push({ type, id });
            }
        }
        if (type === "tag" && visibleCategoryIds.has(id)) {
            const key = `tag:${id}`;
            if (!seen.has(key)) {
                seen.add(key);
                sanitized.push({ type, id });
            }
        }
    });

    return sanitized;
}

function projectionFromDisplayColumns(displayColumns) {
    return {
        infoIndexIds: displayColumns.filter((column) => column.type === "info").map((column) => column.id),
        tagCategoryIds: displayColumns.filter((column) => column.type === "tag").map((column) => column.id)
    };
}

function sanitizeFilters(filters) {
    return {
        anyData: String(filters?.anyData || "").trim(),
        infos: uniqueBy(
            (filters?.infos || [])
                .filter((item) => visibleInfoIds.has(item?.indexId))
                .map((item) => ({
                    indexId: item.indexId,
                    value: String(item.value || "").trim(),
                    negated: Boolean(item.negated)
                }))
                .filter((item) => item.value.length > 0),
            (item) => `${item.indexId}:${item.negated}`
        ),
        tags: uniqueBy(
            (filters?.tags || [])
                .filter((item) => visibleCategoryIds.has(item?.categoryId))
                .filter((item) => !item.indexId || visibleTagIdsByCategory.get(item.categoryId)?.has(item.indexId))
                .map((item) => ({
                    categoryId: item.categoryId,
                    indexId: item.indexId || "",
                    negated: Boolean(item.negated)
                }))
                .filter((item) => item.indexId),
            (item) => `${item.categoryId}:${item.indexId}:${item.negated}`
        )
    };
}

function sanitizeSort(sortRules) {
    return uniqueBy(
        (Array.isArray(sortRules) ? sortRules : [])
            .map(normalizeSortRule)
            .filter(Boolean),
        sortRuleKey
    );
}

function normalizeSortRule(rule) {
    if (!rule) {
        return null;
    }

    if (rule.infoIndexId && visibleInfoIds.has(rule.infoIndexId)) {
        return {
            direction: normalizeDirection(rule.direction),
            infoIndexId: rule.infoIndexId
        };
    }

    if (rule.tagCategoryId && visibleCategoryIds.has(rule.tagCategoryId)) {
        return {
            direction: normalizeDirection(rule.direction),
            tagCategoryId: rule.tagCategoryId
        };
    }

    if (rule.personField) {
        return {
            direction: normalizeDirection(rule.direction),
            personField: rule.personField
        };
    }

    return null;
}

function sanitizeLayout(layout) {
    if (!layout) {
        return null;
    }

    return {
        ...layout,
        sharedLayout: Boolean(layout.sharedLayout),
        defaultLayout: Boolean(layout.defaultLayout),
        globalDefaultLayout: Boolean(layout.globalDefaultLayout),
        showBadges: Boolean(layout.showBadges),
        infoIndexIds: sanitizeProjection(layout).infoIndexIds,
        tagCategoryIds: sanitizeProjection(layout).tagCategoryIds,
        sort: sanitizeSort(layout.sort ? [layout.sort] : [])[0] || null
    };
}

function normalizeDirection(value) {
    return String(value || "asc").toLowerCase() === "desc" ? "desc" : "asc";
}

function commitAnyData() {
    currentState.filters.anyData = searchText.value.trim();
    normalizeCurrentState();
}

function togglePanel(panel) {
    const closingCurrentPanel = openPanel === panel;
    openPanel = closingCurrentPanel ? null : panel;
    if (openPanel) {
        advancedFiltersOpen = true;
    } else if (closingCurrentPanel) {
        advancedFiltersOpen = false;
    }
    renderAll();
}

function closeAdvancedControls() {
    advancedFiltersOpen = false;
    openPanel = null;
    renderAll();
}

function renderAll() {
    normalizeCurrentState();
    renderLayoutSelect();
    renderLayoutActions();
    syncSearchBar();
    renderAdvancedControls();
    renderPanelToggles();
    renderFieldsPanel();
    renderFiltersPanel();
    renderSortingPanel();
    renderPagination(lastSearchResponse);
}

function renderLayoutSelect() {
    const isCustom = currentIsCustom();
    const currentValue = isCustom ? CUSTOM_LAYOUT_ID : selectedLayoutId;

    layoutSelect.replaceChildren();

    if (isCustom) {
        layoutSelect.appendChild(createOption(CUSTOM_LAYOUT_ID, translateLabel(t, "custom", "Custom")));
    }

    layoutSelect.appendChild(createOption("", translateLabel(t, "no-saved-profile", "No saved profile")));

    for (const layout of layouts) {
        layoutSelect.appendChild(createOption(layout.id, formatLayoutLabel(layout)));
    }

    layoutSelect.value = currentValue || "";
}

function renderLayoutActions() {
    const selectedLayout = layoutById.get(selectedLayoutId);
    if (layoutUpdateButton) {
        layoutUpdateButton.disabled = !canManageLayout(selectedLayout);
    }
    if (layoutDeleteButton) {
        layoutDeleteButton.disabled = !canManageLayout(selectedLayout);
    }
    if (layoutGeneralUseField) {
        layoutGeneralUseField.hidden = !isAdmin;
    }
    if (layoutGeneralUseCheckbox) {
        layoutGeneralUseCheckbox.disabled = !isAdmin;
    }
}

function syncSearchBar() {
    searchText.value = currentState.filters.anyData || "";
}

function renderAdvancedControls() {
    if (!searchAdvancedToggle || !searchAdvancedPanel) {
        return;
    }

    const activeCount = activeFieldCount() + activeFilterCount() + currentState.sort.length;
    const open = advancedFiltersOpen || openPanel !== null;
    searchAdvancedToggle.textContent = activeCount > 0
        ? `${translateLabel(t, "filters", "Filters")} ${formatActiveCount(activeCount)}`
        : translateLabel(t, "filters", "Filters");
    setToggleState(searchAdvancedToggle, open);
    searchAdvancedPanel.classList.toggle("hidden", !open);
}

function renderPanelToggles() {
    setToggleState(fieldsToggle, openPanel === PANEL_FIELDS);
    setToggleState(filtersToggle, openPanel === PANEL_FILTERS);
    setToggleState(sortingToggle, openPanel === PANEL_SORTING);
    setPressedState(badgesToggle, currentState.showBadges);

    fieldsCount.textContent = formatActiveCount(activeFieldCount());
    filtersCount.textContent = formatActiveCount(activeFilterCount());
    sortingCount.textContent = formatActiveCount(currentState.sort.length);

    fieldsPanel.classList.toggle("hidden", openPanel !== PANEL_FIELDS);
    filtersPanel.classList.toggle("hidden", openPanel !== PANEL_FILTERS);
    sortingPanel.classList.toggle("hidden", openPanel !== PANEL_SORTING);
}

function setToggleState(button, open) {
    if (!button) {
        return;
    }
    button.classList.toggle("is-open", open);
    button.setAttribute("aria-expanded", String(open));
}

function setPressedState(button, pressed) {
    if (!button) {
        return;
    }
    button.classList.toggle("is-open", pressed);
    button.setAttribute("aria-pressed", String(pressed));
}

function canManageLayout(layout) {
    if (!layout) {
        return false;
    }
    if (!layout.sharedLayout) {
        return true;
    }
    return isAdmin;
}

function formatLayoutLabel(layout) {
    const markers = [];
    if (layout.sharedLayout) {
        markers.push(translateLabel(t, "general-use-layout", "General use"));
    }
    if (layout.globalDefaultLayout) {
        markers.push(translateLabel(t, "general-use-default-layout", "General-use default"));
    } else if (layout.defaultLayout) {
        markers.push(translateLabel(t, "default", "Default"));
    }
    if (markers.length === 0) {
        return layout.name;
    }
    return `${layout.name} (${markers.join(", ")})`;
}

function renderFieldsPanel() {
    renderDisplayColumns();

    populateSelect(
        addInfoFieldSelect,
        availableInfoFieldOptions(),
        translateLabel(t, "add-info-field", "Add an info field")
    );
    populateSelect(
        addTagFieldSelect,
        availableTagFieldOptions(),
        translateLabel(t, "add-tag-field", "Add a tag field")
    );
}

function renderDisplayColumns() {
    fieldsList.replaceChildren();
    if (currentState.displayColumns.length === 0) {
        fieldsList.appendChild(createEmptyEditorMessage(translateLabel(t, "no-fields-selected", "No fields selected.")));
        return;
    }

    currentState.displayColumns.forEach((column, index) => {
        const label = column.type === "info"
            ? infoNameById.get(column.id) || translateLabel(t, "info", "Info")
            : categoryNameById.get(column.id) || translateLabel(t, "category", "Category");
        const meta = column.type === "info"
            ? translateLabel(t, "info-field", "Info field")
            : translateLabel(t, "tag-field", "Tag field");
        fieldsList.appendChild(
            createDraggableEditorRow({
                label,
                meta,
                index,
                onMove: async (targetIndex, placement, sourceIndex) => {
                    moveItem(currentState.displayColumns, sourceIndex, targetIndex, placement);
                    normalizeCurrentState();
                    currentState.page = 0;
                    renderAll();
                    await runSearch();
                },
                onRemove: async () => {
                    currentState.displayColumns.splice(index, 1);
                    normalizeCurrentState();
                    currentState.page = 0;
                    renderAll();
                    await runSearch();
                }
            })
        );
    });
}

function renderFiltersPanel() {
    activeFiltersRoot.replaceChildren();
    const chips = [...editableFilterChips(), ...lockedFilterChips()];

    if (chips.length === 0) {
        activeFiltersRoot.appendChild(
            createEmptyEditorMessage(translateLabel(t, "no-extra-filters-active", "No extra filters active."))
        );
    } else {
        chips.forEach((chip) => activeFiltersRoot.appendChild(chip));
    }

    populateSelect(
        filterCategorySelect,
        filterCategories.map((category) => ({
            value: category.id,
            label: categoryNameById.get(category.id) || translateLabel(t, "category", "Category")
        })),
        translateLabel(t, "choose-category", "Choose a category")
    );

    renderTagFilterOptions();

    populateSelect(
        filterInfoSelect,
        infoTypes.map((infoType) => ({
            value: infoType.id,
            label: infoNameById.get(infoType.id) || translateLabel(t, "info", "Info")
        })),
        translateLabel(t, "choose-info-field", "Choose an info field")
    );
}

function editableFilterChips() {
    const chips = [];

    currentState.filters.infos.forEach((filter) => {
        chips.push(
            createFilterChip(
                `${formatNegatedLabel(filter.negated)}${infoNameById.get(filter.indexId) || "Info"}: ${filter.value}`,
                async () => {
                    currentState.filters.infos = currentState.filters.infos.filter(
                        (item) => !(item.indexId === filter.indexId && Boolean(item.negated) === Boolean(filter.negated))
                    );
                    normalizeCurrentState();
                    currentState.page = 0;
                    renderAll();
                    await runSearch();
                }
            )
        );
    });

    currentState.filters.tags.forEach((filter) => {
        chips.push(
            createFilterChip(
                `${formatNegatedLabel(filter.negated)}${categoryNameById.get(filter.categoryId) || "Category"}: ${tagNameById.get(filter.indexId) || ""}`,
                async () => {
                    currentState.filters.tags = currentState.filters.tags.filter(
                        (item) => !(
                            item.categoryId === filter.categoryId
                            && item.indexId === filter.indexId
                            && Boolean(item.negated) === Boolean(filter.negated)
                        )
                    );
                    normalizeCurrentState();
                    currentState.page = 0;
                    renderAll();
                    await runSearch();
                }
            )
        );
    });

    return chips;
}

function lockedFilterChips() {
    const chips = [];

    if (lockedPersonId) {
        const label = user?.personEntityId === lockedPersonId
            ? `${translateLabel(t, "person", "Person")}: ${translateLabel(t, "my-person", "My person")}`
            : `${translateLabel(t, "person", "Person")}: ${lockedPersonId}`;
        chips.push(createLockedFilterChip(label));
    }

    if (lockedTagIndexId && effectiveLockedCategoryId) {
        const categoryLabel = categoryNameById.get(effectiveLockedCategoryId) || translateLabel(t, "category", "Category");
        const tagLabel =
            formatDisplayLabel(selectedTagDetails?.displayName || tagNameById.get(lockedTagIndexId) || lockedTagIndexId);
        chips.push(createLockedFilterChip(`${categoryLabel}: ${tagLabel}`));
    }

    return chips;
}

function formatNegatedLabel(negated) {
    return negated ? `${translateLabel(t, "not", "NOT")} ` : "";
}

function renderTagFilterOptions() {
    const categoryId =
        filterCategorySelect.value ||
        currentState.filters.tags.find((item) => visibleCategoryIds.has(item.categoryId))?.categoryId ||
        filterCategories[0]?.id ||
        "";

    if (categoryId) {
        filterCategorySelect.value = categoryId;
    }

    const options = (categoryTagsById.get(categoryId) || []).map((tag) => ({
        value: tag.id,
        label: formatDisplayLabel(tag.displayName)
    }));
    populateSelect(filterTagSelect, options, translateLabel(t, "choose-tag", "Choose a tag"));
}

function renderSortingPanel() {
    sortList.replaceChildren();
    if (currentState.sort.length === 0) {
        sortList.appendChild(
            createEmptyEditorMessage(
                translateLabel(
                    t,
                    "no-explicit-sorting",
                    "No explicit sorting. Click a column header or add one below."
                )
            )
        );
    } else {
        currentState.sort.forEach((sortRule, index) => {
            sortList.appendChild(
                createDraggableEditorRow({
                    label: sortRuleLabel(sortRule),
                    index,
                    meta: index === 0
                        ? translateLabel(t, "primary-sort", "Primary sort")
                        : `${translateLabel(t, "priority", "Priority")} ${index + 1}`,
                    leadingControl: createSortLeadingControls(sortRule, async () => {
                        sortRule.direction = sortRule.direction === "desc" ? "asc" : "desc";
                        normalizeCurrentState();
                        currentState.page = 0;
                        renderAll();
                        await runSearch();
                    }),
                    onMove: async (targetIndex, placement, sourceIndex) => {
                        moveItem(currentState.sort, sourceIndex, targetIndex, placement);
                        normalizeCurrentState();
                        currentState.page = 0;
                        renderAll();
                        await runSearch();
                    },
                    onRemove: async () => {
                        currentState.sort.splice(index, 1);
                        normalizeCurrentState();
                        currentState.page = 0;
                        renderAll();
                        await runSearch();
                    }
                })
            );
        });
    }

    populateSelect(
        sortFieldSelect,
        availableSortFieldOptions(),
        translateLabel(t, "choose-sort-field", "Choose a sort field")
    );
}

function renderResults(response) {
    renderPagination(response);
    const rows = response?.content || [];
    resultCount.textContent = `${translateLabel(t, "result", "Result")}: ${response?.totalElements || 0} ${translateLabel(t, "people", "people")}`;
    const columns = buildColumns();

    if (columns.length === 0) {
        const message = document.createElement("p");
        message.className = "hint search-results-message";
        message.textContent = translateLabel(
            t,
            "use-show-fields",
            "Use Show fields to choose which columns appear in the result table."
        );
        resultsRoot.replaceChildren(message);
        return;
    }

    if (rows.length === 0) {
        const emptyState = document.createElement("div");
        emptyState.className = "stack search-results-message";

        const message = document.createElement("p");
        message.className = "hint";
        message.textContent = translateLabel(t, "no-people-match-search", "No people match the current search.");
        emptyState.appendChild(message);

        resultsRoot.replaceChildren(emptyState);
        return;
    }

    renderTable(resultsRoot, {
        caption: translateLabel(t, "current-search-result", "Current search result"),
        columns,
        rows,
        onRowClick: (row) => {
            window.location.href = `/person.html?id=${encodeURIComponent(row.id)}`;
        }
    });
}

function renderPagination(response) {
    const totalPages = effectiveTotalPages(response);
    const hasResults = Boolean(response);
    const currentPage = clampPageIndex(currentState.page, totalPages);
    const showPaging = hasResults && totalPages > 1;
    const disablePaging = !showPaging;

    paginationControls.forEach((control) => {
        control.form.classList.toggle("hidden", !showPaging);
        control.input.value = String(currentPage + 1);
        control.input.min = "1";
        control.input.max = String(totalPages);
        control.input.disabled = !hasResults;
        control.sizeInput.value = String(currentState.size);
        control.sizeInput.min = String(MIN_PAGE_SIZE);
        control.sizeInput.max = String(MAX_PAGE_SIZE);
        control.sizeInput.disabled = !hasResults;
        control.total.textContent = `${translateLabel(t, "of", "of")} ${totalPages}`;

        control.firstButton.disabled = disablePaging || currentPage <= 0;
        control.previousButton.disabled = disablePaging || currentPage <= 0;
        control.goButton.disabled = !hasResults;
        control.nextButton.disabled = disablePaging || currentPage >= totalPages - 1;
        control.lastButton.disabled = disablePaging || currentPage >= totalPages - 1;
    });
}

async function goToTypedPage(pageInput) {
    const rawPageNumber = Number.parseInt(pageInput?.value, 10);
    if (!Number.isFinite(rawPageNumber)) {
        renderPagination(lastSearchResponse);
        return;
    }
    await goToPage(rawPageNumber - 1);
}

async function applyTypedPageSize(sizeInput) {
    const rawPageSize = Number.parseInt(sizeInput?.value, 10);
    if (!Number.isFinite(rawPageSize)) {
        renderPagination(lastSearchResponse);
        return false;
    }

    const nextSize = clampPageSize(rawPageSize);
    if (nextSize === currentState.size) {
        sizeInput.value = String(nextSize);
        return false;
    }

    currentState.size = nextSize;
    currentState.page = 0;
    renderPagination(lastSearchResponse);
    await runSearch();
    return true;
}

async function goToPage(pageIndex) {
    const nextPage = clampPageIndex(pageIndex, effectiveTotalPages(lastSearchResponse));
    if (nextPage === currentState.page) {
        renderPagination(lastSearchResponse);
        return;
    }

    currentState.page = nextPage;
    renderPagination(lastSearchResponse);
    await runSearch();
}

function effectiveTotalPages(response) {
    return Math.max(Number(response?.totalPages) || 0, 1);
}

function clampPageIndex(pageIndex, totalPages) {
    const safePageIndex = Number.isFinite(pageIndex) ? pageIndex : 0;
    return Math.min(Math.max(safePageIndex, 0), Math.max(totalPages - 1, 0));
}

function clampPageSize(pageSize) {
    const parsed = Number.parseInt(pageSize, 10);
    if (!Number.isFinite(parsed)) {
        return 25;
    }
    return Math.min(Math.max(parsed, MIN_PAGE_SIZE), MAX_PAGE_SIZE);
}

function buildColumns() {
    const columns = [];

    currentState.displayColumns.forEach((column) => {
        if (column.type === "info") {
            const infoIndexId = column.id;
            columns.push({
                headerRender: () => createSortableHeader(
                    infoNameById.get(infoIndexId) || "Info",
                    primarySortIndicator({ infoIndexId }),
                    async () => {
                        commitAnyData();
                        promoteSortRule({ infoIndexId });
                        currentState.page = 0;
                        renderAll();
                        await runSearch();
                    }
                ),
                render: (row) => findInfoValue(row, infoIndexId)
            });
            return;
        }

        const categoryId = column.id;
        columns.push({
            headerRender: () => createSortableHeader(
                categoryNameById.get(categoryId) || "Category",
                primarySortIndicator({ tagCategoryId: categoryId }),
                async () => {
                    commitAnyData();
                    promoteSortRule({ tagCategoryId: categoryId });
                    currentState.page = 0;
                    renderAll();
                    await runSearch();
                    }
                ),
            render: (row) => renderCategoryValue(findTagsForCategory(row, categoryId), categoryId)
        });
    });

    return columns;
}

function buildSearchRequest() {
    const projection = projectionFromDisplayColumns(currentState.displayColumns);
    return {
        page: currentState.page,
        size: currentState.size,
        projection,
        sort: currentState.sort.map((rule) => ({ ...rule })),
        filters: buildRequestFilters()
    };
}

function buildRequestFilters() {
    const filters = {};

    if (currentState.filters.anyData) {
        filters.anyData = currentState.filters.anyData;
    }
    if (currentState.filters.infos.length > 0) {
        filters.infos = currentState.filters.infos.map((item) => ({ ...item }));
    }

    const tagFilters = currentState.filters.tags.map((item) => ({ ...item }));
    if (lockedTagIndexId && effectiveLockedCategoryId) {
        tagFilters.push({
            categoryId: effectiveLockedCategoryId,
            indexId: lockedTagIndexId,
            negated: false
        });
    }
    if (tagFilters.length > 0) {
        filters.tags = uniqueBy(tagFilters, (item) => `${item.categoryId}:${item.indexId}:${Boolean(item.negated)}`);
    }

    if (lockedPersonId) {
        filters.id = lockedPersonId;
    }

    return filters;
}

async function reloadLayouts() {
    const [rawLayouts, rawDefaultLayout] = await Promise.all([
        personSearchLayoutApi.list().catch(() => []),
        personSearchLayoutApi.default().catch(() => null)
    ]);
    layouts = rawLayouts.map(sanitizeLayout).filter(Boolean);
    defaultLayout = rawDefaultLayout ? sanitizeLayout(rawDefaultLayout) : null;
    layoutById = new Map(layouts.map((layout) => [layout.id, layout]));
}

function setLayoutStatus(message, error = false) {
    if (!layoutStatus) {
        return;
    }
    layoutStatus.textContent = message;
    layoutStatus.classList.toggle("error", Boolean(error));
}

function prefillLayoutEditor(layout) {
    if (layoutNameInput) {
        layoutNameInput.value = layout?.name || "";
    }
    if (layoutGeneralUseCheckbox) {
        layoutGeneralUseCheckbox.checked = Boolean(layout?.sharedLayout);
    }
    if (layoutDefaultCheckbox) {
        layoutDefaultCheckbox.checked = layout
            ? Boolean(layout.sharedLayout ? layout.globalDefaultLayout : layout.defaultLayout)
            : false;
    }
}

function readLayoutName() {
    return layoutNameInput?.value.trim() || "";
}

function readLayoutOptions(overrides = {}) {
    const sharedLayout = overrides.sharedLayout ?? (isAdmin && Boolean(layoutGeneralUseCheckbox?.checked));
    const markedDefault = Boolean(layoutDefaultCheckbox?.checked);
    return {
        sharedLayout,
        defaultLayout: !sharedLayout && markedDefault,
        globalDefaultLayout: sharedLayout && markedDefault
    };
}

function buildLayoutPayload(name, options = {}) {
    const projection = projectionFromDisplayColumns(currentState.displayColumns);
    return {
        name,
        sharedLayout: Boolean(options.sharedLayout),
        defaultLayout: Boolean(options.defaultLayout),
        globalDefaultLayout: Boolean(options.globalDefaultLayout),
        showBadges: Boolean(currentState.showBadges),
        infoIndexIds: projection.infoIndexIds,
        tagCategoryIds: projection.tagCategoryIds,
        sort: currentState.sort[0] ? { ...currentState.sort[0] } : null
    };
}

async function saveCurrentLayout() {
    commitAnyData();
    const name = readLayoutName();
    if (!name) {
        setLayoutStatus(translateLabel(t, "layout-name-prompt", "Enter a name for this layout."), true);
        return;
    }

    setLayoutStatus(translateLabel(t, "saving-layout", "Saving layout..."));
    try {
        const created = await personSearchLayoutApi.create(
            buildLayoutPayload(name, readLayoutOptions())
        );
        await reloadLayouts();
        selectedLayoutId = created.id;
        prefillLayoutEditor(layoutById.get(selectedLayoutId) || null);
        renderAll();
        setLayoutStatus(translateLabel(t, "layout-saved", "Layout saved."));
        await runSearch();
    } catch (error) {
        setLayoutStatus(error.message || translateLabel(t, "layout-save-failed", "Layout could not be saved."), true);
    }
}

async function updateSelectedLayout() {
    const selectedLayout = layoutById.get(selectedLayoutId);
    if (!selectedLayout) {
        setLayoutStatus(translateLabel(t, "select-layout-to-update", "Select a saved layout to update."), true);
        return;
    }

    commitAnyData();
    const name = readLayoutName();
    if (!name) {
        setLayoutStatus(translateLabel(t, "layout-name-prompt", "Enter a name for this layout."), true);
        return;
    }
    if (!canManageLayout(selectedLayout)) {
        setLayoutStatus(translateLabel(t, "layout-update-failed", "Layout could not be updated."), true);
        return;
    }
    if (isAdmin && Boolean(layoutGeneralUseCheckbox?.checked) !== Boolean(selectedLayout.sharedLayout)) {
        setLayoutStatus(
            translateLabel(
                t,
                "save-layout-to-change-general-use",
                "Use Save layout to create a new personal or general-use layout."
            ),
            true
        );
        return;
    }

    setLayoutStatus(translateLabel(t, "updating-layout", "Updating layout..."));
    try {
        await personSearchLayoutApi.replace(
            selectedLayout.id,
            buildLayoutPayload(name, readLayoutOptions({ sharedLayout: selectedLayout.sharedLayout }))
        );
        await reloadLayouts();
        selectedLayoutId = selectedLayout.id;
        prefillLayoutEditor(layoutById.get(selectedLayoutId) || null);
        renderAll();
        setLayoutStatus(translateLabel(t, "layout-updated", "Layout updated."));
        await runSearch();
    } catch (error) {
        setLayoutStatus(error.message || translateLabel(t, "layout-update-failed", "Layout could not be updated."), true);
    }
}

async function deleteSelectedLayout() {
    const selectedLayout = layoutById.get(selectedLayoutId);
    if (!selectedLayout) {
        setLayoutStatus(translateLabel(t, "select-layout-to-delete", "Select a saved layout to delete."), true);
        return;
    }
    if (!canManageLayout(selectedLayout)) {
        setLayoutStatus(translateLabel(t, "layout-delete-failed", "Layout could not be deleted."), true);
        return;
    }

    if (!window.confirm(`${translateLabel(t, "delete-layout", "Delete layout")} "${selectedLayout.name}"?`)) {
        return;
    }

    setLayoutStatus(translateLabel(t, "deleting-layout", "Deleting layout..."));
    try {
        await personSearchLayoutApi.delete(selectedLayout.id);
        await reloadLayouts();
        selectedLayoutId = resolveInitialLayoutId();
        currentState = profileStateFor(selectedLayoutId);
        prefillLayoutEditor(layoutById.get(selectedLayoutId) || null);
        renderAll();
        setLayoutStatus(translateLabel(t, "layout-deleted", "Layout deleted."));
        await runSearch();
    } catch (error) {
        setLayoutStatus(error.message || translateLabel(t, "layout-delete-failed", "Layout could not be deleted."), true);
    }
}

async function runSearch() {
    setStatus(translateLabel(t, "loading", "Loading..."), false);

    try {
        const requestedPage = currentState.page;
        let response = await personSearchApi.search(buildSearchRequest());
        const clampedPage = clampPageIndex(requestedPage, effectiveTotalPages(response));
        if (clampedPage !== requestedPage) {
            currentState.page = clampedPage;
            response = await personSearchApi.search(buildSearchRequest());
        }
        lastSearchResponse = response;
        renderResults(response);
        writeStoredState();
        setStatus("", false);
    } catch (error) {
        lastSearchResponse = null;
        resultCount.textContent = translateLabel(t, "search-failed", "Search failed");
        renderPagination(null);
        renderTable(resultsRoot, {
            columns: [{ header: translateLabel(t, "status", "Status"), key: "message" }],
            rows: [{ message: error.message || translateLabel(t, "search-failed", "Search failed.") }]
        });
        setStatus(error.message || translateLabel(t, "search-failed", "Search failed."), true);
    }
}

async function loadSelectedTagContext() {
    if (!lockedTagIndexId) {
        renderTagContext(null);
        return null;
    }

    try {
        const details = await referenceApi.tag(lockedTagIndexId);
        renderTagContext(details);
        return details;
    } catch {
        renderTagContext(null);
        return null;
    }
}

function renderTagContext(details) {
    if (!details) {
        tagContextCard.classList.add("hidden");
        tagContextNotes.replaceChildren();
        return;
    }

    tagContextTitle.textContent = formatDisplayLabel(details.displayName);
    tagContextNotes.replaceChildren();

    const notes = Array.isArray(details.notes) ? details.notes : [];
    if (notes.length === 0) {
        tagContextNotes.appendChild(
            createHintParagraph(translateLabel(t, "no-notes-on-tag", "No notes on this tag."))
        );
    } else {
        notes.forEach((note) => {
            tagContextNotes.appendChild(createTagNoteCard(details, note));
        });
    }

    if (canWriteTagNotes()) {
        tagContextNotes.appendChild(createTagNoteEditor(details));
    }

    tagContextCard.classList.remove("hidden");
}

function createTagNoteCard(details, note) {
    const block = document.createElement("article");
    block.className = "note-card stack";

    const visibility = document.createElement("span");
    visibility.className = `note-privacy-badge${note.privacyInd ? " is-private" : ""}`;
    visibility.textContent = note.privacyInd
        ? translateLabel(t, "private-note", "Private")
        : translateLabel(t, "public-note", "Public");
    block.appendChild(visibility);

    const body = document.createElement("p");
    body.textContent = note.value || "";
    block.appendChild(body);

    if (canWriteTagNotes()) {
        const actions = document.createElement("div");
        actions.className = "toolbar";

        const editButton = document.createElement("button");
        editButton.type = "button";
        editButton.className = "quiet-button";
        editButton.textContent = translateLabel(t, "edit-note", "Edit note");
        editButton.addEventListener("click", () => {
            const editor = createTagNoteEditor(details, note);
            block.replaceWith(editor);
        });
        actions.appendChild(editButton);

        const deleteButton = document.createElement("button");
        deleteButton.type = "button";
        deleteButton.className = "quiet-button";
        deleteButton.textContent = translateLabel(t, "delete-note", "Delete note");
        deleteButton.addEventListener("click", async () => {
            try {
                await noteApi.remove(note.id);
                selectedTagDetails = await loadSelectedTagContext();
                renderTagContext(selectedTagDetails);
            } catch (error) {
                window.alert(error.message || translateLabel(t, "note-save-failed", "Note could not be saved."));
            }
        });
        actions.appendChild(deleteButton);

        block.appendChild(actions);
    }
    return block;
}

function createTagNoteEditor(details, existingNote = null) {
    const wrapper = document.createElement("form");
    wrapper.className = "note-card stack";

    const heading = document.createElement("strong");
    heading.textContent = existingNote
        ? translateLabel(t, "edit-note", "Edit note")
        : translateLabel(t, "add-note", "Add note");
    wrapper.appendChild(heading);

    const textarea = document.createElement("textarea");
    textarea.rows = 4;
    textarea.placeholder = translateLabel(t, "tag-note-placeholder", "Write a note for this tag index.");
    textarea.value = existingNote?.value || "";
    wrapper.appendChild(textarea);

    const privacyLabel = document.createElement("label");
    privacyLabel.className = "editor-checkbox";

    const privacyCheckbox = document.createElement("input");
    privacyCheckbox.type = "checkbox";
    privacyCheckbox.checked = Boolean(existingNote?.privacyInd);
    privacyLabel.appendChild(privacyCheckbox);

    const privacyText = document.createElement("span");
    privacyText.textContent = translateLabel(t, "private-to-creator", "Private to creator");
    privacyLabel.appendChild(privacyText);

    wrapper.appendChild(privacyLabel);

    const actions = document.createElement("div");
    actions.className = "toolbar";

    const saveButton = document.createElement("button");
    saveButton.type = "submit";
    saveButton.textContent = translateLabel(t, "save-note", "Save note");
    actions.appendChild(saveButton);

    if (existingNote) {
        const cancelButton = document.createElement("button");
        cancelButton.type = "button";
        cancelButton.className = "quiet-button";
        cancelButton.textContent = translateLabel(t, "cancel", "Cancel");
        cancelButton.addEventListener("click", () => {
            renderTagContext(selectedTagDetails);
        });
        actions.appendChild(cancelButton);
    }

    const status = document.createElement("p");
    status.className = "status";

    wrapper.appendChild(actions);
    wrapper.appendChild(status);

    wrapper.addEventListener("submit", async (event) => {
        event.preventDefault();
        const value = textarea.value.trim();
        if (!value) {
            status.textContent = translateLabel(t, "note-value-required", "A note value is required.");
            status.classList.add("error");
            return;
        }

        status.textContent = translateLabel(t, "saving-note", "Saving note...");
        status.classList.remove("error");

        try {
            const payload = {
                itemType: "index_tag",
                itemId: details.id,
                value,
                indexDataSecurityId: null,
                privacyInd: privacyCheckbox.checked
            };
            if (existingNote?.id) {
                await noteApi.replace(existingNote.id, payload);
            } else {
                await noteApi.create(payload);
            }
            selectedTagDetails = await loadSelectedTagContext();
            renderTagContext(selectedTagDetails);
        } catch (error) {
            status.textContent = error.message || translateLabel(t, "note-save-failed", "Note could not be saved.");
            status.classList.add("error");
        }
    });

    return wrapper;
}

function updateScopeText(tagDetails) {
    if (lockedPersonId && user?.personEntityId === lockedPersonId) {
        searchPageTitle.textContent = translateLabel(t, "my-person", "My Person");
        setDocumentTitle(translateLabel(t, "my-person", "My Person"));
        searchScope.textContent = translateLabel(t, "your-person", "Your person.");
        return;
    }

    if (lockedPersonId) {
        searchPageTitle.textContent = translateLabel(t, "person", "Person");
        setDocumentTitle(translateLabel(t, "person", "Person"));
        searchScope.textContent = translateLabel(t, "current-person-view", "Current person view.");
        return;
    }

    if (lockedTagIndexId && tagDetails?.displayName) {
        const title = formatDisplayLabel(tagDetails.displayName);
        searchPageTitle.textContent = title;
        setDocumentTitle(title);
        searchScope.textContent = `${title}.`;
        return;
    }

    if (lockedTagIndexId) {
        const title = categoryNameById.get(effectiveLockedCategoryId) || translateLabel(t, "category", "Category");
        searchPageTitle.textContent = title;
        setDocumentTitle(title);
        searchScope.textContent = `${title} ${translateLabel(t, "view", "view")}.`;
        return;
    }

    searchPageTitle.textContent = translateLabel(t, "people", "People");
    setDocumentTitle(translateLabel(t, "people", "People"));
    searchScope.textContent = translateLabel(t, "all-visible-people", "All visible people.");
}

function activeFieldCount() {
    return currentState.displayColumns.length;
}

function activeFilterCount() {
    return currentState.filters.infos.length + currentState.filters.tags.length + lockedFilterChips().length;
}

function currentIsCustom() {
    return stableStringify(stateSnapshot(currentState)) !== stableStringify(stateSnapshot(profileStateFor(selectedLayoutId)));
}

function stateSnapshot(state) {
    return {
        showBadges: state.showBadges,
        filters: {
            anyData: state.filters.anyData,
            infos: state.filters.infos,
            tags: state.filters.tags
        },
        displayColumns: state.displayColumns,
        sort: state.sort
    };
}

function stableStringify(value) {
    return JSON.stringify(value);
}

function writeStoredState() {
    try {
        window.localStorage.setItem(
            STORAGE_KEY,
            JSON.stringify({
                selectedLayoutId,
                currentState
            })
        );
    } catch {
        // Ignore storage failures.
    }
}

function readStoredState() {
    try {
        const raw = window.localStorage.getItem(STORAGE_KEY);
        return raw ? JSON.parse(raw) : null;
    } catch {
        return null;
    }
}

function availableInfoFieldOptions() {
    return infoTypes
        .filter((item) => !currentState.displayColumns.some((column) => column.type === "info" && column.id === item.id))
        .map((item) => ({
            value: item.id,
            label: infoNameById.get(item.id) || translateLabel(t, "info", "Info")
        }));
}

function availableTagFieldOptions() {
    return filterCategories
        .filter((category) => !currentState.displayColumns.some((column) => column.type === "tag" && column.id === category.id))
        .map((category) => ({
            value: category.id,
            label: categoryNameById.get(category.id) || translateLabel(t, "category", "Category")
        }));
}

function availableSortFieldOptions() {
    const taken = new Set(currentState.sort.map(sortRuleKey));
    const options = [];

    infoTypes.forEach((item) => {
        const key = `info:${item.id}`;
        if (!taken.has(key)) {
            options.push({
                value: key,
                label: `${infoNameById.get(item.id) || translateLabel(t, "info", "Info")} (${translateLabel(t, "info", "Info")})`
            });
        }
    });

    filterCategories.forEach((category) => {
        const key = `tag:${category.id}`;
        if (!taken.has(key)) {
            options.push({
                value: key,
                label: `${categoryNameById.get(category.id) || translateLabel(t, "category", "Category")} (${translateLabel(t, "tag", "Tag")})`
            });
        }
    });

    return options;
}

function createOption(value, label) {
    const option = document.createElement("option");
    option.value = value;
    option.textContent = label;
    return option;
}

function populateSelect(select, options, placeholder) {
    const previousValue = select.value;
    select.replaceChildren();
    select.appendChild(createOption("", placeholder));

    options.forEach((option) => {
        select.appendChild(createOption(option.value, option.label));
    });

    if (options.some((option) => option.value === previousValue)) {
        select.value = previousValue;
    } else {
        select.value = "";
    }
}

function createHintParagraph(message) {
    const paragraph = document.createElement("p");
    paragraph.className = "hint";
    paragraph.textContent = message;
    return paragraph;
}

function createEmptyEditorMessage(message) {
    const item = document.createElement("div");
    item.className = "empty-editor";
    item.textContent = message;
    return item;
}

function createFilterChip(label, onRemove) {
    const chip = document.createElement("span");
    chip.className = "filter-chip";

    const text = document.createElement("span");
    text.textContent = label;
    chip.appendChild(text);

    const button = document.createElement("button");
    button.type = "button";
    button.className = "editor-icon-button";
    button.textContent = "×";
    button.setAttribute("aria-label", `${translateLabel(t, "remove", "Remove")} ${label}`);
    button.addEventListener("click", () => {
        void onRemove();
    });
    chip.appendChild(button);

    return chip;
}

function createLockedFilterChip(label) {
    const chip = document.createElement("span");
    chip.className = "filter-chip locked";
    chip.textContent = label;
    return chip;
}

function clearEditorRowDropIndicators() {
    document.querySelectorAll(".editor-row.drop-before, .editor-row.drop-after").forEach((element) => {
        element.classList.remove("drop-before", "drop-after");
    });
}

function clearTouchDragState() {
    if (!activeTouchDragState) {
        return;
    }
    activeTouchDragState.row.classList.remove("dragging");
    clearEditorRowDropIndicators();
    activeTouchDragState = null;
}

function findTouchDropTarget(clientX, clientY, draggedIndex) {
    const target = document.elementFromPoint(clientX, clientY)?.closest(".editor-row");
    if (!target) {
        return null;
    }

    const targetIndex = Number.parseInt(target.dataset.index || "", 10);
    if (!Number.isInteger(targetIndex) || targetIndex === draggedIndex) {
        return null;
    }

    return {
        row: target,
        index: targetIndex,
        placement: dragPlacement(target, clientY)
    };
}

function updateTouchDragTarget(clientX, clientY) {
    if (!activeTouchDragState) {
        return;
    }

    clearEditorRowDropIndicators();

    const target = findTouchDropTarget(clientX, clientY, activeTouchDragState.index);
    activeTouchDragState.target = target;
    if (!target) {
        return;
    }

    target.row.classList.toggle("drop-before", target.placement === "before");
    target.row.classList.toggle("drop-after", target.placement === "after");
}

function maybeAutoScrollTouchDrag(clientY) {
    const edgeSize = 72;
    const scrollStep = 18;
    if (clientY < edgeSize) {
        window.scrollBy(0, -scrollStep);
        return;
    }
    if (clientY > window.innerHeight - edgeSize) {
        window.scrollBy(0, scrollStep);
    }
}

function createDraggableEditorRow({ label, meta, leadingControl = null, index, onMove, onRemove }) {
    const row = document.createElement("div");
    row.className = "editor-row";
    row.draggable = true;
    row.dataset.index = String(index);
    let dragArmed = false;

    const leading = document.createElement("div");
    leading.className = "editor-row-leading";

    const dragHandle = document.createElement("button");
    dragHandle.type = "button";
    dragHandle.className = "drag-handle";
    dragHandle.textContent = "⋮⋮";
    dragHandle.setAttribute("aria-label", `${translateLabel(t, "reorder", "Reorder")} ${label}`);
    dragHandle.addEventListener("pointerdown", (event) => {
        if (event.pointerType === "touch" || event.pointerType === "pen") {
            dragArmed = false;
            clearTouchDragState();
            dragHandle.setPointerCapture(event.pointerId);
            row.classList.add("dragging");
            activeTouchDragState = {
                pointerId: event.pointerId,
                handle: dragHandle,
                row,
                index,
                onMove,
                target: null
            };
            updateTouchDragTarget(event.clientX, event.clientY);
            return;
        }
        dragArmed = true;
    });
    dragHandle.addEventListener("pointermove", (event) => {
        if (!activeTouchDragState || activeTouchDragState.pointerId !== event.pointerId) {
            return;
        }
        event.preventDefault();
        maybeAutoScrollTouchDrag(event.clientY);
        updateTouchDragTarget(event.clientX, event.clientY);
    });
    dragHandle.addEventListener("pointerup", (event) => {
        if (!activeTouchDragState || activeTouchDragState.pointerId !== event.pointerId) {
            dragArmed = false;
            return;
        }
        event.preventDefault();
        updateTouchDragTarget(event.clientX, event.clientY);
        const touchDragState = activeTouchDragState;
        const target = touchDragState.target;
        clearTouchDragState();
        dragArmed = false;
        if (!target) {
            return;
        }
        void touchDragState.onMove(target.index, target.placement, touchDragState.index);
    });
    dragHandle.addEventListener("pointercancel", (event) => {
        if (!activeTouchDragState || activeTouchDragState.pointerId !== event.pointerId) {
            dragArmed = false;
            return;
        }
        clearTouchDragState();
        dragArmed = false;
    });
    dragHandle.addEventListener("lostpointercapture", () => {
        if (!activeTouchDragState || activeTouchDragState.handle !== dragHandle) {
            return;
        }
        clearTouchDragState();
        dragArmed = false;
    });
    row.addEventListener("dragstart", (event) => {
        if (!dragArmed) {
            event.preventDefault();
            return;
        }
        event.dataTransfer.effectAllowed = "move";
        event.dataTransfer.setData("text/plain", String(index));
        row.classList.add("dragging");
        activeDragState = { index };
    });
    row.addEventListener("dragend", () => {
        dragArmed = false;
        row.classList.remove("dragging");
        row.classList.remove("drop-before", "drop-after");
        activeDragState = null;
    });

    if (leadingControl) {
        leading.appendChild(leadingControl);
    }
    leading.appendChild(dragHandle);
    row.appendChild(leading);

    const content = document.createElement("div");
    content.className = "editor-row-label";

    const title = document.createElement("div");
    title.textContent = label;
    content.appendChild(title);

    if (meta) {
        const detail = document.createElement("div");
        detail.className = "editor-row-meta";
        detail.textContent = meta;
        content.appendChild(detail);
    }

    row.appendChild(content);

    const actions = document.createElement("div");
    actions.className = "editor-row-actions";

    const removeButton = document.createElement("button");
    removeButton.type = "button";
    removeButton.className = "editor-icon-button";
    removeButton.textContent = "×";
    removeButton.setAttribute("aria-label", `${translateLabel(t, "remove", "Remove")} ${label}`);
    removeButton.addEventListener("click", () => {
        void onRemove();
    });
    actions.appendChild(removeButton);
    row.appendChild(actions);

    row.addEventListener("dragover", (event) => {
        if (!activeDragState || activeDragState.index === index) {
            return;
        }
        event.preventDefault();
        event.dataTransfer.dropEffect = "move";
        const placement = dragPlacement(row, event.clientY);
        row.classList.toggle("drop-before", placement === "before");
        row.classList.toggle("drop-after", placement === "after");
    });

    row.addEventListener("dragleave", (event) => {
        if (event.currentTarget !== event.target) {
            return;
        }
        row.classList.remove("drop-before", "drop-after");
    });

    row.addEventListener("drop", (event) => {
        event.preventDefault();
        row.classList.remove("drop-before", "drop-after");
        if (!activeDragState || activeDragState.index === index) {
            return;
        }
        const placement = dragPlacement(row, event.clientY);
        void onMove(index, placement, activeDragState.index);
    });

    return row;
}

function dragPlacement(row, clientY) {
    const bounds = row.getBoundingClientRect();
    return clientY > bounds.top + bounds.height / 2 ? "after" : "before";
}

function createSortDirectionButton(sortRule, onToggle) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "sort-direction-button";
    button.textContent = sortRule.direction === "desc" ? "↓" : "↑";
    button.setAttribute(
        "aria-label",
        sortRule.direction === "desc"
            ? translateLabel(t, "sort-descending", "Sort descending")
            : translateLabel(t, "sort-ascending", "Sort ascending")
    );
    button.addEventListener("click", () => {
        void onToggle();
    });
    return button;
}

function createSortLeadingControls(sortRule, onToggle) {
    return createSortDirectionButton(sortRule, onToggle);
}

function createSortableHeader(label, indicator, onClick) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "table-sort-button";
    button.addEventListener("click", () => {
        void onClick();
    });

    const text = document.createElement("span");
    text.textContent = label;
    button.appendChild(text);

    if (indicator) {
        const arrow = document.createElement("span");
        arrow.className = "sort-indicator";
        arrow.textContent = indicator;
        button.appendChild(arrow);
    }

    return button;
}

function primarySortIndicator(target) {
    const firstSort = currentState.sort[0];
    if (!firstSort) {
        return "";
    }
    if (sortRuleKey(firstSort) !== sortRuleKey(target)) {
        return "";
    }
    return firstSort.direction === "desc" ? "↓" : "↑";
}

function promoteSortRule(target) {
    const key = sortRuleKey(target);
    const existingIndex = currentState.sort.findIndex((sortRule) => sortRuleKey(sortRule) === key);

    if (existingIndex === 0) {
        currentState.sort[0].direction = currentState.sort[0].direction === "desc" ? "asc" : "desc";
    } else if (existingIndex > 0) {
        const [existing] = currentState.sort.splice(existingIndex, 1);
        existing.direction = "desc";
        currentState.sort.unshift(existing);
    } else {
        currentState.sort.unshift({
            ...target,
            direction: "desc"
        });
    }

    normalizeCurrentState();
}

function upsertSortRule(target, direction) {
    const key = sortRuleKey(target);
    currentState.sort = currentState.sort.filter((sortRule) => sortRuleKey(sortRule) !== key);
    currentState.sort.push({
        ...target,
        direction
    });
    normalizeCurrentState();
}

function decodeSortTarget(value) {
    if (!value) {
        return null;
    }
    const [kind, id] = value.split(":");
    if (kind === "info") {
        return { infoIndexId: id };
    }
    if (kind === "tag") {
        return { tagCategoryId: id };
    }
    return null;
}

function sortRuleKey(rule) {
    if (rule.infoIndexId) {
        return `info:${rule.infoIndexId}`;
    }
    if (rule.tagCategoryId) {
        return `tag:${rule.tagCategoryId}`;
    }
    if (rule.personField) {
        return `person:${rule.personField}`;
    }
    return "unknown";
}

function sortRuleLabel(rule) {
    if (rule.infoIndexId) {
        return infoNameById.get(rule.infoIndexId) || translateLabel(t, "info", "Info");
    }
    if (rule.tagCategoryId) {
        return categoryNameById.get(rule.tagCategoryId) || translateLabel(t, "category", "Category");
    }
    return translateLabel(t, "person", "Person");
}

function moveItem(list, fromIndex, targetIndex, placement = "before") {
    if (!Array.isArray(list) || list.length === 0) {
        return;
    }
    if (!Number.isInteger(fromIndex) || !Number.isInteger(targetIndex)) {
        return;
    }
    if (fromIndex < 0 || fromIndex >= list.length || targetIndex < 0 || targetIndex >= list.length) {
        return;
    }

    let insertIndex = placement === "after" ? targetIndex + 1 : targetIndex;
    if (insertIndex > fromIndex) {
        insertIndex -= 1;
    }
    if (insertIndex === fromIndex) {
        return;
    }

    const [item] = list.splice(fromIndex, 1);
    const boundedIndex = Math.max(0, Math.min(insertIndex, list.length));
    list.splice(boundedIndex, 0, item);
}

function uniqueIds(ids) {
    return [...new Set((Array.isArray(ids) ? ids : []).filter(Boolean))];
}

function uniqueBy(items, keySelector) {
    const seen = new Set();
    const result = [];
    items.forEach((item) => {
        const key = keySelector(item);
        if (seen.has(key)) {
            return;
        }
        seen.add(key);
        result.push(item);
    });
    return result;
}

function findInfoValue(row, infoIndexId) {
    return row.infos?.find((info) => info.indexId === infoIndexId)?.value || "";
}

function findTagsForCategory(row, categoryId) {
    return (row.tags || []).filter((tag) => tag.categoryIds?.includes(categoryId));
}

function formatTags(tags) {
    if (!Array.isArray(tags) || tags.length === 0) {
        return "";
    }

    const wrapper = document.createElement("div");
    wrapper.className = "pill-list";

    tags.forEach((tag) => {
        const pill = document.createElement("span");
        pill.className = "pill";

        const target = tag.target;
        if (target?.type === "tag") {
            pill.appendChild(createTagLink(tag.indexId, tag.name, findPrimaryCategoryId(tag.categoryIds)));

            const separator = document.createElement("span");
            separator.textContent = localizedOwnershipWord();
            pill.appendChild(separator);

            pill.appendChild(createTagLink(target.id, target.name, findCategoryIdForTagIndex(target.id)));
        } else if (target?.type === "person") {
            pill.appendChild(createTagLink(tag.indexId, tag.name, findPrimaryCategoryId(tag.categoryIds)));

            const separator = document.createElement("span");
            separator.textContent = ` ${localizedOwnershipWord()} `;
            pill.appendChild(separator);

            pill.appendChild(
                createPersonLink(
                    target.id,
                    target.person?.displayName || translateLabel(t, "person", "Person")
                )
            );
        } else {
            pill.appendChild(createTagLink(tag.indexId, tag.name, findPrimaryCategoryId(tag.categoryIds)));
        }

        wrapper.appendChild(pill);
    });

    return wrapper;
}

function renderCategoryValue(tags, categoryId) {
    if (currentState.showBadges && categoryHasBadgeSupport(categoryId, tagDefinitionById)) {
        const badges = collectBadgeMatchesFromTags(tags, tagDefinitionById, { categoryId });
        if (badges.length > 0) {
            return createBadgeStrip(badges, "badge-strip badge-strip-compact");
        }
    }
    return formatTags(tags);
}

function createTagLink(tagIndexId, label, categoryId) {
    const link = document.createElement("a");
    link.href = categoryId ? `/?categoryId=${encodeURIComponent(categoryId)}&tagIndexId=${encodeURIComponent(tagIndexId)}` : "#";
    link.textContent = formatDisplayLabel(label || "");
    if (!categoryId) {
        link.removeAttribute("href");
    }
    return link;
}

function createPersonLink(personId, label) {
    const link = document.createElement("a");
    link.href = `/person.html?id=${encodeURIComponent(personId)}`;
    link.textContent = label;
    return link;
}

function findPrimaryCategoryId(categoryIds) {
    return (Array.isArray(categoryIds) ? categoryIds : []).find((id) => visibleCategoryIds.has(id)) || "";
}

function findCategoryIdForTagIndex(tagIndexId) {
    for (const [categoryId, tagIds] of visibleTagIdsByCategory.entries()) {
        if (tagIds.has(tagIndexId)) {
            return categoryId;
        }
    }
    return "";
}

function localizedOwnershipWord() {
    return translateLabel(t, "of", "of");
}

function setStatus(message, error) {
    searchStatus.textContent = message;
    searchStatus.classList.toggle("error", Boolean(error));
}

function canCreatePerson() {
    return Boolean(user?.permissions?.includes("Write") || user?.permissions?.includes("Admin"));
}

function canCreateEvent() {
    return Boolean(user?.permissions?.includes("Keeper") || user?.permissions?.includes("Admin"));
}

function canWriteTagNotes() {
    return Boolean(user?.permissions?.includes("Write") || user?.permissions?.includes("Admin"));
}

function renderResultActions() {
    if (!resultActions) {
        return;
    }

    resultActions.replaceChildren();
}

function formatActiveCount(count) {
    return `(${count} ${translateLabel(t, "active", "active")})`;
}
