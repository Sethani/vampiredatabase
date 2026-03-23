import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { formatDisplayLabel } from "/js/labels.js";
import { personApi, referenceApi } from "/js/resources.js";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const routeParams = new URLSearchParams(window.location.search);
const personId = routeParams.get("id");

const title = document.getElementById("editor-title");
const subtitle = document.getElementById("editor-subtitle");
const status = document.getElementById("editor-status");
const cancelLink = document.getElementById("cancel-person-link");
const infoList = document.getElementById("editor-info-list");
const tagList = document.getElementById("editor-tag-list");
const addInfoButton = document.getElementById("add-info-button");
const addTagButton = document.getElementById("add-tag-button");
const saveButton = document.getElementById("save-person-button");

const [infoTypes, categories, tagDefinitions] = await Promise.all([
    referenceApi.infoTypes().catch(() => []),
    referenceApi.categories().catch(() => []),
    referenceApi.tagDefinitions().catch(() => [])
]);

const infoTypeById = new Map(infoTypes.map((item) => [item.id, item]));
const categoryById = new Map(categories.map((item) => [item.id, item]));
const tagDefinitionById = new Map(tagDefinitions.map((item) => [item.id, item]));
const tagDefinitionsSorted = [...tagDefinitions].sort(compareTagDefinitions);
const categoryTagOptionsCache = new Map();

const state = {
    infos: [],
    tags: []
};

if (personId) {
    title.textContent = "Edit Person";
    document.title = "Edit Person";
    subtitle.textContent = "Editing the current visible person data.";
    cancelLink.href = `/person.html?id=${encodeURIComponent(personId)}`;
    await loadPerson(personId);
} else {
    title.textContent = "Create Person";
    document.title = "Create Person";
    subtitle.textContent = "Create a new person and fill in the initial visible data.";
    state.infos = [];
    state.tags = [];
    await render();
}

addInfoButton.addEventListener("click", () => {
    state.infos.push({
        id: null,
        indexId: infoTypes[0]?.id || null,
        value: ""
    });
    renderInfos();
});

addTagButton.addEventListener("click", () => {
    state.tags.push({
        id: null,
        indexId: tagDefinitionsSorted[0]?.id || null,
        relatedIndexTagId: null,
        relatedPersonId: null,
        relatedPersonLabel: "",
        personOptions: []
    });
    renderTags();
});

saveButton.addEventListener("click", savePerson);

async function loadPerson(id) {
    setStatus("Loading person editor...", false);
    try {
        const person = await personApi.get(id, { query: { recursionDepth: 0 } });
        state.infos = (person.infos || []).map((info) => ({
            id: info.id || null,
            indexId: info.indexId || null,
            value: info.value || ""
        }));
        state.tags = (person.tags || []).map((tag) => mapExistingTag(tag)).filter(Boolean);
        await render();
        setStatus("", false);
    } catch (error) {
        setStatus(error.message || "Person could not be loaded for editing.", true);
    }
}

async function render() {
    renderInfos();
    await renderTags();
}

function renderInfos() {
    infoList.replaceChildren();
    if (state.infos.length === 0) {
        infoList.appendChild(createHint("No info fields yet."));
        return;
    }

    state.infos.forEach((row, index) => {
        const wrapper = document.createElement("article");
        wrapper.className = "editor-card-row";

        const controls = document.createElement("div");
        controls.className = "split";

        const typeLabel = document.createElement("label");
        typeLabel.textContent = "Info type";
        const typeSelect = document.createElement("select");
        typeSelect.appendChild(new Option("Select an info type", ""));
        infoTypes.forEach((infoType) => {
            typeSelect.appendChild(new Option(formatDisplayLabel(infoType.displayName), infoType.id, false, infoType.id === row.indexId));
        });
        typeSelect.addEventListener("change", () => {
            row.indexId = typeSelect.value || null;
        });
        typeLabel.appendChild(typeSelect);
        controls.appendChild(typeLabel);

        const valueLabel = document.createElement("label");
        valueLabel.textContent = "Value";
        const valueInput = document.createElement("input");
        valueInput.type = "text";
        valueInput.value = row.value || "";
        valueInput.addEventListener("input", () => {
            row.value = valueInput.value;
        });
        valueLabel.appendChild(valueInput);
        controls.appendChild(valueLabel);

        wrapper.appendChild(controls);

        const actions = document.createElement("div");
        actions.className = "editor-inline-actions";
        const removeButton = document.createElement("button");
        removeButton.type = "button";
        removeButton.textContent = "Remove";
        removeButton.addEventListener("click", () => {
            state.infos.splice(index, 1);
            renderInfos();
        });
        actions.appendChild(removeButton);
        wrapper.appendChild(actions);

        infoList.appendChild(wrapper);
    });
}

async function renderTags() {
    tagList.replaceChildren();
    if (state.tags.length === 0) {
        tagList.appendChild(createHint("No tags yet."));
        return;
    }

    for (const [index, row] of state.tags.entries()) {
        const wrapper = document.createElement("article");
        wrapper.className = "editor-card-row";

        const typeLabel = document.createElement("label");
        typeLabel.textContent = "Tag";
        const typeSelect = document.createElement("select");
        typeSelect.appendChild(new Option("Select a tag", ""));
        tagDefinitionsSorted.forEach((definition) => {
            typeSelect.appendChild(new Option(tagDefinitionLabel(definition), definition.id, false, definition.id === row.indexId));
        });
        typeSelect.addEventListener("change", async () => {
            row.indexId = typeSelect.value || null;
            row.relatedIndexTagId = null;
            row.relatedPersonId = null;
            row.relatedPersonLabel = "";
            row.personOptions = [];
            await renderTags();
        });
        typeLabel.appendChild(typeSelect);
        wrapper.appendChild(typeLabel);

        const definition = tagDefinitionById.get(row.indexId);
        if (definition?.relatedCategoryId) {
            wrapper.appendChild(await createRelatedTagSelector(row, definition));
        } else if (definition?.relatedIndexTagId) {
            wrapper.appendChild(createRelatedPersonSelector(row));
        }

        const actions = document.createElement("div");
        actions.className = "editor-inline-actions";
        const removeButton = document.createElement("button");
        removeButton.type = "button";
        removeButton.textContent = "Remove";
        removeButton.addEventListener("click", () => {
            state.tags.splice(index, 1);
            renderTags();
        });
        actions.appendChild(removeButton);
        wrapper.appendChild(actions);

        tagList.appendChild(wrapper);
    }
}

async function createRelatedTagSelector(row, definition) {
    const label = document.createElement("label");
    label.textContent = "Related tag";

    const select = document.createElement("select");
    select.appendChild(new Option("No related tag", ""));

    const options = await loadCategoryTags(definition.relatedCategoryId);
    options.forEach((option) => {
        select.appendChild(new Option(formatDisplayLabel(option.displayName), option.id, false, option.id === row.relatedIndexTagId));
    });
    select.addEventListener("change", () => {
        row.relatedIndexTagId = select.value || null;
    });
    label.appendChild(select);
    return label;
}

function createRelatedPersonSelector(row) {
    const container = document.createElement("div");
    container.className = "stack";

    const current = document.createElement("p");
    current.className = "hint";
    current.textContent = row.relatedPersonLabel ? `Selected person: ${row.relatedPersonLabel}` : "No related person selected.";
    container.appendChild(current);

    const searchLabel = document.createElement("label");
    searchLabel.textContent = "Search person";
    const searchInput = document.createElement("input");
    searchInput.type = "text";
    searchInput.value = row.personSearchText || row.relatedPersonLabel || "";
    searchLabel.appendChild(searchInput);
    container.appendChild(searchLabel);

    const searchActions = document.createElement("div");
    searchActions.className = "toolbar";
    const searchButton = document.createElement("button");
    searchButton.type = "button";
    searchButton.textContent = "Search";
    searchButton.addEventListener("click", async () => {
        const query = searchInput.value.trim();
        row.personSearchText = query;
        row.personOptions = await referenceApi.people(query, 20).catch(() => []);
        renderTags();
    });
    searchActions.appendChild(searchButton);

    const clearButton = document.createElement("button");
    clearButton.type = "button";
    clearButton.textContent = "Clear";
    clearButton.addEventListener("click", () => {
        row.relatedPersonId = null;
        row.relatedPersonLabel = "";
        row.personSearchText = "";
        row.personOptions = [];
        renderTags();
    });
    searchActions.appendChild(clearButton);
    container.appendChild(searchActions);

    if (row.personOptions && row.personOptions.length > 0) {
        const optionsLabel = document.createElement("label");
        optionsLabel.textContent = "Matches";
        const optionsSelect = document.createElement("select");
        optionsSelect.appendChild(new Option("Select a person", ""));
        row.personOptions.forEach((option) => {
            optionsSelect.appendChild(new Option(option.displayName, option.id, false, option.id === row.relatedPersonId));
        });
        optionsSelect.addEventListener("change", () => {
            const selected = row.personOptions.find((option) => option.id === optionsSelect.value);
            row.relatedPersonId = selected?.id || null;
            row.relatedPersonLabel = selected?.displayName || "";
            renderTags();
        });
        optionsLabel.appendChild(optionsSelect);
        container.appendChild(optionsLabel);
    }

    return container;
}

async function savePerson() {
    const payload = buildPayload();
    setStatus("Saving person...", false);
    try {
        const savedPerson = personId
            ? await personApi.replace(personId, payload)
            : await personApi.create(payload);
        window.location.replace(`/person.html?id=${encodeURIComponent(savedPerson.id)}`);
    } catch (error) {
        setStatus(error.message || "Person could not be saved.", true);
    }
}

function buildPayload() {
    return {
        infos: state.infos
            .filter((row) => row.indexId && row.value?.trim())
            .map((row) => ({
                id: row.id || undefined,
                indexId: row.indexId,
                value: row.value.trim()
            })),
        tags: state.tags
            .filter((row) => row.indexId)
            .map((row) => ({
                id: row.id || undefined,
                indexId: row.indexId,
                relatedIndexTagId: row.relatedIndexTagId || undefined,
                relatedPersonId: row.relatedPersonId || undefined
            }))
    };
}

function mapExistingTag(tag) {
    if (!tag?.indexId) {
        return null;
    }
    const definition = tagDefinitionById.get(tag.indexId);
    const relatedPersonLabel = tag.target?.type === "person" ? (tag.target.person?.displayName || "Person") : "";
    return {
        id: tag.id || null,
        indexId: tag.indexId,
        relatedIndexTagId: definition?.relatedCategoryId ? tag.target?.id || null : null,
        relatedPersonId: definition?.relatedIndexTagId && tag.target?.type === "person" ? tag.target.id : null,
        relatedPersonLabel,
        personSearchText: relatedPersonLabel,
        personOptions: relatedPersonLabel && tag.target?.id
            ? [{ id: tag.target.id, displayName: relatedPersonLabel }]
            : []
    };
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

function tagDefinitionLabel(definition) {
    const categoryName = categoryById.get(definition.categoryId)?.displayName;
    return categoryName
        ? `${formatDisplayLabel(categoryName)} / ${formatDisplayLabel(definition.displayName)}`
        : formatDisplayLabel(definition.displayName);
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
