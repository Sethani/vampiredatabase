import { initializeShell, setDocumentTitle } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { formatDisplayLabel } from "/js/labels.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { personApi, referenceApi } from "/js/resources.js";
import { decorateControlWithIcon, setIconOnlyControl } from "/js/ui/icons.js";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("person-editor", true);
const routeParams = new URLSearchParams(window.location.search);
const personId = routeParams.get("id");
const duplicateId = routeParams.get("duplicateId");

const title = document.getElementById("editor-title");
const subtitle = document.getElementById("editor-subtitle");
const status = document.getElementById("editor-status");
const cancelLink = document.getElementById("cancel-person-link");
const infoList = document.getElementById("editor-info-list");
const tagList = document.getElementById("editor-tag-list");
const addInfoButton = document.getElementById("add-info-button");
const addTagButton = document.getElementById("add-tag-button");
const saveButton = document.getElementById("save-person-button");
const removeButton = document.getElementById("remove-person-button");
const personSecuritySelect = document.getElementById("person-security-select");
const personSecurityLabel = document.getElementById("person-security-label");
const personPrivateCheckbox = document.getElementById("person-private-checkbox");

const [infoTypes, categories, tagDefinitions, people, dataSecurityOptions] = await Promise.all([
    referenceApi.infoTypes().catch(() => []),
    referenceApi.categories().catch(() => []),
    referenceApi.tagDefinitions().catch(() => []),
    referenceApi.people("", 500).catch(() => []),
    referenceApi.dataSecurity().catch(() => [])
]);

const infoTypeById = new Map(infoTypes.map((item) => [item.id, item]));
const categoryById = new Map(categories.map((item) => [item.id, item]));
const tagDefinitionById = new Map(tagDefinitions.map((item) => [item.id, item]));
const tagDefinitionsSorted = [...tagDefinitions].sort(compareTagDefinitions);
const categoriesWithTags = categories.filter((category) => tagDefinitions.some((definition) => definition.categoryId === category.id));
const categoryTagOptionsCache = new Map();

const state = {
    person: {
        indexDataSecurityId: null,
        privacyInd: false
    },
    infos: [],
    tags: []
};

populateSecuritySelect(personSecuritySelect, null);
personSecurityLabel.hidden = dataSecurityOptions.length === 0;
decorateControlWithIcon(addInfoButton, "add", translateLabel(t, "add-info", "Add info"));
decorateControlWithIcon(addTagButton, "add", translateLabel(t, "add-tag", "Add tag"));
decorateControlWithIcon(saveButton, "save", translateLabel(t, "save-person", "Save person"));

if (personId) {
    title.textContent = translateLabel(t, "edit-person", "Edit person");
    setDocumentTitle(translateLabel(t, "edit-person", "Edit person"));
    subtitle.textContent = translateLabel(t, "person-editor-edit-subtitle", "Editing the current person and its fields.");
    cancelLink.href = `/person.html?id=${encodeURIComponent(personId)}`;
    removeButton.hidden = false;
    decorateControlWithIcon(removeButton, "delete", translateLabel(t, "remove-person", "Remove person"));
    await loadPerson(personId);
} else if (duplicateId) {
    title.textContent = translateLabel(t, "duplicate-person", "Duplicate person");
    setDocumentTitle(translateLabel(t, "duplicate-person", "Duplicate person"));
    subtitle.textContent = translateLabel(t, "person-editor-duplicate-subtitle", "Create a new person prefilled from an existing one.");
    cancelLink.href = `/person.html?id=${encodeURIComponent(duplicateId)}`;
    await loadPerson(duplicateId, { duplicateMode: true });
} else {
    title.textContent = translateLabel(t, "create-person", "Create person");
    setDocumentTitle(translateLabel(t, "create-person", "Create person"));
    subtitle.textContent = translateLabel(t, "person-editor-create-subtitle", "Create a new person and fill in the initial data.");
    await render();
}

personSecuritySelect.addEventListener("change", () => {
    state.person.indexDataSecurityId = personSecuritySelect.value || null;
});

personPrivateCheckbox.addEventListener("change", () => {
    state.person.privacyInd = personPrivateCheckbox.checked;
});

addInfoButton.addEventListener("click", () => {
    state.infos.push({
        id: null,
        indexId: infoTypes[0]?.id || null,
        value: "",
        indexDataSecurityId: null,
        privacyInd: false,
        currentInd: true
    });
    renderInfos();
});

addTagButton.addEventListener("click", async () => {
    state.tags.push({
        id: null,
        categoryId: categoriesWithTags[0]?.id || null,
        indexId: tagDefinitionsForCategory(categoriesWithTags[0]?.id)[0]?.id || null,
        relatedIndexTagId: null,
        relatedPersonId: null,
        relatedPersonLabel: "",
        personOptions: [...people],
        personSearchText: "",
        indexDataSecurityId: null,
        privacyInd: false,
        currentInd: true
    });
    await renderTags();
});

saveButton.addEventListener("click", savePerson);
removeButton?.addEventListener("click", removePerson);

async function loadPerson(id, { duplicateMode = false } = {}) {
    setStatus(translateLabel(t, "loading-person-editor", "Loading person editor..."), false);
    try {
        const person = await personApi.get(id, { query: { recursionDepth: 0 } });
        state.person = {
            indexDataSecurityId: person.indexDataSecurityId || null,
            privacyInd: Boolean(person.privacyInd)
        };
        state.infos = (person.infos || []).map((info) => ({
            id: duplicateMode ? null : (info.id || null),
            indexId: info.indexId || null,
            value: info.value || "",
            indexDataSecurityId: info.indexDataSecurityId || null,
            privacyInd: Boolean(info.privacyInd),
            currentInd: info.currentInd !== false,
            lastEdit: duplicateMode ? null : (info.lastEdit || null)
        }));
        state.tags = (person.tags || []).map((tag) => mapExistingTag(tag, { duplicateMode })).filter(Boolean);
        await render();
        setStatus("", false);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "person-editor-load-failed", "Person could not be loaded for editing."), true);
    }
}

async function render() {
    personSecuritySelect.value = state.person.indexDataSecurityId || "";
    personPrivateCheckbox.checked = Boolean(state.person.privacyInd);
    renderInfos();
    await renderTags();
}

function renderInfos() {
    infoList.replaceChildren();
    if (state.infos.length === 0) {
        infoList.appendChild(createHint(translateLabel(t, "no-info-fields-yet", "No info fields yet.")));
        return;
    }

    state.infos.forEach((row, index) => {
        const locked = isPrivacyPierced(row);
        const wrapper = document.createElement("article");
        wrapper.className = "editor-card-row";

        const controls = document.createElement("div");
        controls.className = "editor-form-grid";

        const typeLabel = document.createElement("label");
        typeLabel.textContent = translateLabel(t, "info-type", "Info type");
        const typeSelect = document.createElement("select");
        typeSelect.appendChild(new Option(translateLabel(t, "select-info-type", "Select an info type"), ""));
        infoTypes.forEach((infoType) => {
            typeSelect.appendChild(
                new Option(
                    formatDisplayLabel(infoType.displayName),
                    infoType.id,
                    false,
                    infoType.id === row.indexId
                )
            );
        });
        typeSelect.addEventListener("change", () => {
            row.indexId = typeSelect.value || null;
        });
        typeSelect.disabled = locked;
        typeLabel.appendChild(typeSelect);
        controls.appendChild(typeLabel);

        const valueLabel = document.createElement("label");
        valueLabel.textContent = translateLabel(t, "value", "Value");
        const valueInput = document.createElement("input");
        valueInput.type = "text";
        valueInput.value = row.value || "";
        valueInput.addEventListener("input", () => {
            row.value = valueInput.value;
        });
        valueInput.disabled = locked;
        valueLabel.appendChild(valueInput);
        controls.appendChild(valueLabel);

        wrapper.appendChild(controls);
        appendPrivacyOwnerHint(wrapper, row, "field-owner", "Private field of");
        wrapper.appendChild(
            createAdvancedTray({
                open: shouldOpenAdvancedTray(row),
                rows: [
                    createSecurityControl(row, locked),
                    createPrivacyControl(row, locked),
                    createCurrentControl(row, locked),
                    createRemoveControl({
                        locked,
                        onRemove: () => {
                            state.infos.splice(index, 1);
                            renderInfos();
                        }
                    })
                ]
            })
        );

        infoList.appendChild(wrapper);
    });
}

async function renderTags() {
    tagList.replaceChildren();
    if (state.tags.length === 0) {
        tagList.appendChild(createHint(translateLabel(t, "no-tags-yet", "No tags yet.")));
        return;
    }

    for (const [index, row] of state.tags.entries()) {
        const locked = isPrivacyPierced(row);
        const wrapper = document.createElement("article");
        wrapper.className = "editor-card-row";

        const controls = document.createElement("div");
        controls.className = "editor-form-grid";

        const categoryLabel = document.createElement("label");
        categoryLabel.textContent = translateLabel(t, "tag-category", "Tag category");
        const categorySelect = document.createElement("select");
        categorySelect.appendChild(new Option(translateLabel(t, "select-tag-category", "Select a tag category"), ""));
        categoriesWithTags.forEach((category) => {
            categorySelect.appendChild(
                new Option(
                    formatDisplayLabel(category.displayName),
                    category.id,
                    false,
                    category.id === row.categoryId
                )
            );
        });
        categorySelect.addEventListener("change", async () => {
            row.categoryId = categorySelect.value || null;
            row.indexId = tagDefinitionsForCategory(row.categoryId)[0]?.id || null;
            row.relatedIndexTagId = null;
            row.relatedPersonId = null;
            row.relatedPersonLabel = "";
            row.personOptions = [...people];
            row.personSearchText = "";
            await renderTags();
        });
        categorySelect.disabled = locked;
        categoryLabel.appendChild(categorySelect);
        controls.appendChild(categoryLabel);

        const typeLabel = document.createElement("label");
        typeLabel.textContent = translateLabel(t, "tag", "Tag");
        const typeSelect = document.createElement("select");
        typeSelect.appendChild(new Option(translateLabel(t, "select-tag", "Select a tag"), ""));
        tagDefinitionsForCategory(row.categoryId).forEach((definition) => {
            typeSelect.appendChild(new Option(tagDefinitionLabel(definition), definition.id, false, definition.id === row.indexId));
        });
        typeSelect.addEventListener("change", async () => {
            row.indexId = typeSelect.value || null;
            row.relatedIndexTagId = null;
            row.relatedPersonId = null;
            row.relatedPersonLabel = "";
            row.personOptions = [...people];
            row.personSearchText = "";
            await renderTags();
        });
        typeSelect.disabled = locked;
        typeLabel.appendChild(typeSelect);
        controls.appendChild(typeLabel);

        wrapper.appendChild(controls);
        appendPrivacyOwnerHint(wrapper, row, "tag-owner", "Private tag of");

        const definition = tagDefinitionById.get(row.indexId);
        if (definition?.relatedCategoryId) {
            wrapper.appendChild(await createRelatedTagSelector(row, definition, locked));
        } else if (definition?.relatedIndexTagId) {
            wrapper.appendChild(createRelatedPersonSelector(row, locked));
        }
        wrapper.appendChild(
            createAdvancedTray({
                open: shouldOpenAdvancedTray(row),
                rows: [
                    createSecurityControl(row, locked),
                    createPrivacyControl(row, locked),
                    createCurrentControl(row, locked),
                    createRemoveControl({
                        locked,
                        onRemove: async () => {
                            state.tags.splice(index, 1);
                            await renderTags();
                        }
                    })
                ]
            })
        );

        tagList.appendChild(wrapper);
    }
}

async function createRelatedTagSelector(row, definition, locked = false) {
    const container = document.createElement("div");
    container.className = "stack";

    const hint = document.createElement("p");
    hint.className = "hint";
    hint.textContent = translateLabel(t, "tag-points-to-tag", "This tag points to another tag index.");
    container.appendChild(hint);

    const label = document.createElement("label");
    label.textContent = translateLabel(t, "target-tag-index", "Target tag index");

    const select = document.createElement("select");
    select.appendChild(new Option(translateLabel(t, "no-related-tag-index", "No related tag index"), ""));

    const options = await loadCategoryTags(definition.relatedCategoryId);
    options.forEach((option) => {
        select.appendChild(new Option(formatDisplayLabel(option.displayName), option.id, false, option.id === row.relatedIndexTagId));
    });
    select.addEventListener("change", () => {
        row.relatedIndexTagId = select.value || null;
    });
    select.disabled = locked;
    label.appendChild(select);
    container.appendChild(label);
    return container;
}

function createRelatedPersonSelector(row, locked = false) {
    const container = document.createElement("div");
    container.className = "stack";

    const hint = document.createElement("p");
    hint.className = "hint";
    hint.textContent = translateLabel(t, "tag-points-to-person", "This tag points to another person through a related tag.");
    container.appendChild(hint);

    const current = document.createElement("p");
    current.className = "hint";
    current.textContent = row.relatedPersonLabel
        ? `${translateLabel(t, "selected-person", "Selected person")}: ${row.relatedPersonLabel}`
        : translateLabel(t, "no-related-person-selected", "No related person selected.");
    container.appendChild(current);

    const peopleLabel = document.createElement("label");
    peopleLabel.textContent = translateLabel(t, "target-person", "Target person");
    const peopleSelect = document.createElement("select");
    peopleSelect.appendChild(new Option(translateLabel(t, "select-person", "Select a person"), ""));
    const personOptions = dedupePersonOptions(
        row.personOptions?.length ? row.personOptions : people,
        row.relatedPersonId,
        row.relatedPersonLabel
    );
    personOptions.forEach((option) => {
        peopleSelect.appendChild(new Option(option.displayName, option.id, false, option.id === row.relatedPersonId));
    });
    peopleSelect.addEventListener("change", () => {
        const selected = personOptions.find((option) => option.id === peopleSelect.value);
        row.relatedPersonId = selected?.id || null;
        row.relatedPersonLabel = selected?.displayName || "";
        if (selected) {
            row.personSearchText = selected.displayName;
        }
        void renderTags();
    });
    peopleSelect.disabled = locked;
    peopleLabel.appendChild(peopleSelect);
    container.appendChild(peopleLabel);

    const searchLabel = document.createElement("label");
    searchLabel.textContent = translateLabel(t, "search-person", "Search person");
    const searchInput = document.createElement("input");
    searchInput.type = "text";
    searchInput.value = row.personSearchText || row.relatedPersonLabel || "";
    searchInput.disabled = locked;
    searchLabel.appendChild(searchInput);
    container.appendChild(searchLabel);

    const searchActions = document.createElement("div");
    searchActions.className = "toolbar";
    const searchButton = document.createElement("button");
    searchButton.type = "button";
    decorateControlWithIcon(searchButton, "search", translateLabel(t, "search", "Search"));
    searchButton.disabled = locked;
    searchButton.addEventListener("click", async () => {
        const query = searchInput.value.trim();
        row.personSearchText = query;
        row.personOptions = dedupePersonOptions(
            await referenceApi.people(query, 20).catch(() => []),
            row.relatedPersonId,
            row.relatedPersonLabel
        );
        await renderTags();
    });
    searchActions.appendChild(searchButton);

    const clearButton = document.createElement("button");
    clearButton.type = "button";
    decorateControlWithIcon(clearButton, "clear", translateLabel(t, "clear", "Clear"));
    clearButton.disabled = locked;
    clearButton.addEventListener("click", async () => {
        row.relatedPersonId = null;
        row.relatedPersonLabel = "";
        row.personSearchText = "";
        row.personOptions = [...people];
        await renderTags();
    });
    searchActions.appendChild(clearButton);
    container.appendChild(searchActions);

    return container;
}

async function savePerson() {
    const payload = buildPayload();
    setStatus(translateLabel(t, "saving-person", "Saving person..."), false);
    try {
        const savedPerson = personId
            ? await personApi.replace(personId, payload)
            : await personApi.create(payload);
        window.location.replace(`/person.html?id=${encodeURIComponent(savedPerson.id)}`);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "person-save-failed", "Person could not be saved."), true);
    }
}

async function removePerson() {
    if (!personId) {
        return;
    }

    const confirmed = window.confirm(
        translateLabel(
            t,
            "remove-person-confirmation",
            "Remove this person? This also closes their current infos, tags, and dependent relation tags."
        )
    );
    if (!confirmed) {
        return;
    }

    setStatus(translateLabel(t, "removing-person", "Removing person..."), false);
    try {
        await personApi.remove(personId);
        window.location.replace("/");
    } catch (error) {
        setStatus(error.message || translateLabel(t, "person-remove-failed", "Person could not be removed."), true);
    }
}

function buildPayload() {
    // Omit locked fields: the server preserves rows outside the caller's write access.
    return {
        indexDataSecurityId: state.person.indexDataSecurityId || undefined,
        privacyInd: Boolean(state.person.privacyInd),
        infos: state.infos
            .filter((row) => !isPrivacyPierced(row) && row.indexId && row.value?.trim())
            .map((row) => ({
                id: row.id || undefined,
                indexId: row.indexId,
                value: row.value.trim(),
                indexDataSecurityId: row.indexDataSecurityId || undefined,
                currentInd: row.currentInd !== false,
                privacyInd: Boolean(row.privacyInd)
            })),
        tags: state.tags
            .filter((row) => !isPrivacyPierced(row) && row.indexId)
            .map((row) => normalizeTagPayload(row))
    };
}

function mapExistingTag(tag, { duplicateMode = false } = {}) {
    if (!tag?.indexId) {
        return null;
    }
    const definition = tagDefinitionById.get(tag.indexId);
    const relatedPersonId = definition?.relatedIndexTagId && tag.target?.type === "person"
        ? (tag.target.person?.id || tag.target.id || null)
        : null;
    const relatedPersonLabel = resolveRelatedPersonLabel(tag, relatedPersonId);
    return {
        id: duplicateMode ? null : (tag.id || null),
        categoryId: definition?.categoryId || null,
        indexId: tag.indexId,
        relatedIndexTagId: definition?.relatedCategoryId ? tag.target?.id || null : null,
        relatedPersonId,
        relatedPersonLabel,
        personSearchText: relatedPersonLabel,
        personOptions: relatedPersonId
            ? dedupePersonOptions([{ id: relatedPersonId, displayName: relatedPersonLabel }], relatedPersonId, relatedPersonLabel)
            : [...people],
        indexDataSecurityId: tag.indexDataSecurityId || null,
        privacyInd: Boolean(tag.privacyInd),
        currentInd: tag.currentInd !== false,
        lastEdit: duplicateMode ? null : (tag.lastEdit || null)
    };
}

function resolveRelatedPersonLabel(tag, relatedPersonId) {
    if (!relatedPersonId) {
        return "";
    }

    const fallbackLabel = translateLabel(t, "person", "Person");
    const selectedOption = people.find((option) => option.id === relatedPersonId);
    if (selectedOption?.displayName) {
        return selectedOption.displayName;
    }

    const targetLabel = tag.target?.person?.displayName?.trim();
    if (targetLabel && targetLabel !== fallbackLabel) {
        return targetLabel;
    }

    return targetLabel || "";
}

function dedupePersonOptions(options, selectedId = null, selectedLabel = "") {
    const unique = new Map();
    (options || []).forEach((option) => {
        if (option?.id) {
            unique.set(option.id, {
                id: option.id,
                displayName: option.displayName || option.name || option.id
            });
        }
    });

    if (selectedId) {
        unique.set(selectedId, {
            id: selectedId,
            displayName: selectedLabel || unique.get(selectedId)?.displayName || selectedId
        });
    }

    return [...unique.values()].sort((left, right) => left.displayName.localeCompare(right.displayName));
}

function isPrivacyPierced(row) {
    return Boolean(row?.privacyInd && row?.lastEdit?.userId && row.lastEdit.userId !== user?.id);
}

function shouldOpenAdvancedTray(row) {
    return Boolean(row?.indexDataSecurityId || row?.privacyInd || row?.currentInd === false || isPrivacyPierced(row));
}

function appendPrivacyOwnerHint(container, row, translationKey, fallbackLabel) {
    if (!isPrivacyPierced(row)) {
        return;
    }
    const ownerLine = document.createElement("p");
    ownerLine.className = "hint";
    ownerLine.textContent = `${translateLabel(t, translationKey, fallbackLabel)}: ${row.lastEdit.displayName || row.lastEdit.username || translateLabel(t, "unknown", "Unknown")}`;
    container.appendChild(ownerLine);
}

function createAdvancedTray({ open = false, rows = [] }) {
    const tray = document.createElement("details");
    tray.className = "editor-advanced-tray";
    tray.open = open;

    const summary = document.createElement("summary");
    summary.className = "editor-advanced-toggle";
    summary.setAttribute("aria-label", translateLabel(t, "more-options", "More options"));
    const summaryText = document.createElement("span");
    summaryText.className = "visually-hidden";
    summaryText.textContent = translateLabel(t, "more-options", "More options");
    summary.appendChild(summaryText);
    tray.appendChild(summary);

    const content = document.createElement("div");
    content.className = "editor-advanced-grid";
    rows.filter(Boolean).forEach((row) => content.appendChild(row));
    tray.appendChild(content);
    return tray;
}

function createSecurityControl(row, locked) {
    const securityLabel = document.createElement("label");
    securityLabel.textContent = translateLabel(t, "field-security", "Field security");
    securityLabel.hidden = dataSecurityOptions.length === 0;
    const securitySelect = document.createElement("select");
    populateSecuritySelect(securitySelect, row.indexDataSecurityId);
    securitySelect.addEventListener("change", () => {
        row.indexDataSecurityId = securitySelect.value || null;
    });
    securitySelect.disabled = locked;
    securityLabel.appendChild(securitySelect);
    return securityLabel;
}

function createPrivacyControl(row, locked) {
    const privacyLabel = document.createElement("label");
    privacyLabel.className = "editor-checkbox";
    const privacyCheckbox = document.createElement("input");
    privacyCheckbox.type = "checkbox";
    privacyCheckbox.checked = Boolean(row.privacyInd);
    privacyCheckbox.addEventListener("change", () => {
        row.privacyInd = privacyCheckbox.checked;
    });
    privacyCheckbox.disabled = locked;
    const privacyText = document.createElement("span");
    privacyText.textContent = translateLabel(t, "field-private", "Private field");
    privacyLabel.appendChild(privacyCheckbox);
    privacyLabel.appendChild(privacyText);
    return privacyLabel;
}

function createCurrentControl(row, locked) {
    const currentLabel = document.createElement("label");
    currentLabel.className = "editor-checkbox";
    const currentCheckbox = document.createElement("input");
    currentCheckbox.type = "checkbox";
    currentCheckbox.checked = row.currentInd !== false;
    currentCheckbox.addEventListener("change", () => {
        row.currentInd = currentCheckbox.checked;
    });
    currentCheckbox.disabled = locked;
    const currentText = document.createElement("span");
    currentText.textContent = translateLabel(t, "current", "Current");
    currentLabel.appendChild(currentCheckbox);
    currentLabel.appendChild(currentText);
    return currentLabel;
}

function createRemoveControl({ locked, onRemove }) {
    const actions = document.createElement("div");
    actions.className = "editor-inline-actions";
    const removeButton = document.createElement("button");
    removeButton.type = "button";
    setIconOnlyControl(removeButton, "remove", translateLabel(t, "remove", "Remove"));
    removeButton.disabled = locked;
    removeButton.addEventListener("click", onRemove);
    actions.appendChild(removeButton);
    return actions;
}

function normalizeTagPayload(row) {
    const definition = tagDefinitionById.get(row.indexId);
    const payload = {
        id: row.id || undefined,
        indexId: row.indexId,
        indexDataSecurityId: row.indexDataSecurityId || undefined,
        currentInd: row.currentInd !== false,
        privacyInd: Boolean(row.privacyInd)
    };

    if (definition?.relatedCategoryId) {
        payload.relatedIndexTagId = row.relatedIndexTagId || undefined;
        return payload;
    }

    if (definition?.relatedIndexTagId) {
        payload.relatedPersonId = row.relatedPersonId || undefined;
        return payload;
    }

    return payload;
}

function tagDefinitionsForCategory(categoryId) {
    return tagDefinitionsSorted.filter((definition) => definition.categoryId === categoryId);
}

async function loadCategoryTags(categoryId) {
    if (!categoryId) {
        return [];
    }
    if (!categoryTagOptionsCache.has(categoryId)) {
        categoryTagOptionsCache.set(
            categoryId,
            await referenceApi.categoryTags(categoryId).catch(() => [])
        );
    }
    return categoryTagOptionsCache.get(categoryId) || [];
}

function populateSecuritySelect(select, value) {
    const previousValue = value ?? select.value;
    select.replaceChildren();
    select.appendChild(new Option(translateLabel(t, "standard-access", "Standard access"), ""));
    dataSecurityOptions.forEach((option) => {
        select.appendChild(new Option(option.displayName || option.name || option.id, option.id));
    });
    select.value = previousValue || "";
}

function tagDefinitionLabel(definition) {
    return formatDisplayLabel(definition.displayName);
}

function compareTagDefinitions(left, right) {
    const leftCategory = categoryById.get(left.categoryId)?.displayName || "";
    const rightCategory = categoryById.get(right.categoryId)?.displayName || "";
    return leftCategory.localeCompare(rightCategory) || left.displayName.localeCompare(right.displayName);
}

function createHint(message) {
    const paragraph = document.createElement("p");
    paragraph.className = "hint";
    paragraph.textContent = message;
    return paragraph;
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}
