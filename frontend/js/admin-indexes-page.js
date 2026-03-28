import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { adminIndexApi, referenceApi } from "/js/resources.js";
import { createVerticalReorderController } from "/js/ui/reorderable.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { renderFields, populateFields, readFields } from "/js/ui/form.js";
import { renderTable } from "/js/ui/table.js";

const indexTypeNav = document.getElementById("index-type-nav");
const sectionTitle = document.getElementById("index-section-title");
const sectionHint = document.getElementById("index-section-hint");
const editorForm = document.getElementById("index-editor-form");
const editorFields = document.getElementById("index-editor-fields");
const editorStatus = document.getElementById("index-editor-status");
const resetButton = document.getElementById("index-editor-reset");
const tableRoot = document.getElementById("index-table");
const tableStatus = document.getElementById("index-table-status");

await guardPage();
await initializeShell();

const t = await loadTranslationsMap("admin-indexes", true);
const datasets = {};
let currentType = "infoTypes";
let editingId = null;
const reorderController = createVerticalReorderController({
    itemSelector: ".admin-index-row"
});

const configs = {
    infoTypes: {
        label: () => tr("info-types", "Info Types"),
        hint: () => tr("info-types-hint", "Defines the info fields users can fill on person records."),
        resource: adminIndexApi.infoTypes,
        reorderEnabled: true,
        columns: [
            { header: () => tr("name", "Name"), key: "name" },
            { header: () => tr("base-info", "Base Info"), render: (row) => row.baseInfo ? tr("yes", "Yes") : "" },
            { header: () => tr("security", "Security"), render: (row) => labelFor("dataSecurity", row.indexDataSecurityId) },
            { header: () => tr("kind", "Kind"), render: (row) => row.computedKind ? tr("computed", "Computed") : tr("editable", "Editable") }
        ],
        fields: [
            { name: "name", label: tr("name", "Name"), type: "text", required: true, placeholder: tr("apparent-age", "Apparent age") },
            { name: "baseInfo", label: tr("base-info", "Base Info"), type: "checkbox" },
            { name: "indexDataSecurityId", label: tr("security", "Security"), type: "select", options: (ctx) => asOptions(ctx.dataSecurity) }
        ]
    },
    categories: {
        label: () => tr("tag-categories", "Tag Categories"),
        hint: () => tr("tag-categories-hint", "Defines the groups shown in menus and person search projections."),
        resource: adminIndexApi.categories,
        reorderEnabled: true,
        columns: [
            { header: () => tr("name", "Name"), key: "name" },
            { header: () => tr("menu", "Menu"), render: (row) => row.menu ? tr("yes", "Yes") : "" },
            { header: () => tr("security", "Security"), render: (row) => labelFor("dataSecurity", row.indexDataSecurityId) }
        ],
        fields: [
            { name: "name", label: tr("name", "Name"), type: "text", required: true, placeholder: tr("domain", "Domain") },
            { name: "menu", label: tr("menu", "Menu"), type: "checkbox" },
            { name: "indexDataSecurityId", label: tr("security", "Security"), type: "select", options: (ctx) => asOptions(ctx.dataSecurity) }
        ]
    },
    tags: {
        label: () => tr("index-tags", "Index Tags"),
        hint: () => tr("index-tags-hint", "Defines the tag values available inside categories, including relation helpers."),
        resource: adminIndexApi.tags,
        columns: [
            { header: () => tr("name", "Name"), key: "name" },
            { header: () => tr("badge-file", "Badge File"), render: (row) => row.badgeFilename || "" },
            { header: () => tr("category", "Category"), render: (row) => labelFor("categories", row.categoryId) },
            { header: () => tr("parent", "Parent"), render: (row) => labelFor("tags", row.parentTagId) },
            { header: () => tr("related-tag", "Related Tag"), render: (row) => labelFor("tags", row.relatedIndexTagId) },
            { header: () => tr("related-category", "Related Category"), render: (row) => labelFor("categories", row.relatedCategoryId) },
            { header: () => tr("security", "Security"), render: (row) => labelFor("dataSecurity", row.indexDataSecurityId) },
            { header: () => tr("rank", "Rank"), key: "rankPoints" }
        ],
        fields: [
            { name: "name", label: tr("name", "Name"), type: "text", required: true, placeholder: tr("citizen-to-domain", "Citizen to domain") },
            { name: "badgeFilename", label: tr("badge-file", "Badge File"), type: "text", placeholder: "Brujah.png" },
            { name: "badgeUpload", label: tr("badge-upload", "Badge Upload"), type: "file", accept: ".png,.jpg,.jpeg,.gif,.webp" },
            { name: "categoryId", label: tr("category", "Category"), type: "select", required: true, options: (ctx) => asOptions(ctx.categories) },
            { name: "parentTagId", label: tr("parent", "Parent"), type: "select", options: (ctx) => asOptions(ctx.tags) },
            { name: "relatedIndexTagId", label: tr("related-tag", "Related Tag"), type: "select", options: (ctx) => asOptions(ctx.tags) },
            { name: "relatedCategoryId", label: tr("related-category", "Related Category"), type: "select", options: (ctx) => asOptions(ctx.categories) },
            { name: "indexDataSecurityId", label: tr("security", "Security"), type: "select", options: (ctx) => asOptions(ctx.dataSecurity) },
            { name: "rankPoints", label: tr("rank-points", "Rank Points"), type: "number", min: 0, step: 1, required: true }
        ]
    },
    eventTemplates: {
        label: () => tr("event-templates", "Event Templates"),
        hint: () => tr("event-templates-hint", "Defines standard event presets that can prefill event creation."),
        resource: adminIndexApi.eventTemplates,
        columns: [
            { header: () => tr("name", "Name"), key: "name" },
            { header: () => tr("address", "Address"), render: (row) => row.defaultAddress || "" },
            { header: () => tr("default-domain", "Default Domain"), render: (row) => labelFor("tags", row.defaultDomainId) },
            { header: () => tr("default-host-title", "Default Host Title"), render: (row) => labelFor("tags", row.defaultHostTitleId) },
            { header: () => tr("xp", "XP"), key: "xp" }
        ],
        fields: [
            { name: "name", label: tr("name", "Name"), type: "text", required: true, placeholder: tr("court", "Court") },
            { name: "defaultAddress", label: tr("default-address", "Default Address"), type: "text", placeholder: tr("elysium", "Elysium") },
            { name: "defaultDomainId", label: tr("default-domain", "Default Domain"), type: "select", options: (ctx) => asOptions(ctx.tags) },
            { name: "defaultHostTitleId", label: tr("default-host-title", "Default Host Title"), type: "select", options: (ctx) => asOptions(ctx.tags) },
            { name: "xp", label: tr("xp", "XP"), type: "number", min: 0, step: 1, required: true }
        ]
    },
    boonTypes: {
        label: () => tr("boon-types", "Boon Types"),
        hint: () => tr("boon-types-hint", "Defines the boon sizes that can be recorded between people."),
        resource: adminIndexApi.boonTypes,
        columns: [
            { header: () => tr("name", "Name"), key: "name" },
            { header: () => tr("size", "Size"), key: "size" }
        ],
        fields: [
            { name: "name", label: tr("name", "Name"), type: "text", required: true, placeholder: tr("major", "Major") },
            { name: "size", label: tr("size", "Size"), type: "number", min: 0, step: 1, required: true }
        ]
    },
    languages: {
        label: () => tr("languages", "Languages"),
        hint: () => tr("languages-hint", "Defines the language ids available for translations and user profiles."),
        resource: adminIndexApi.languages,
        idField: "id",
        columns: [
            { header: () => tr("id", "Id"), key: "id" },
            { header: () => tr("name", "Name"), key: "name" }
        ],
        fields: [
            { name: "id", label: tr("language-id", "Language Id"), type: "text", required: true, placeholder: "NL" },
            { name: "name", label: tr("name", "Name"), type: "text", required: true, placeholder: tr("dutch", "Nederlands") }
        ]
    }
};

buildNav();
await loadAllDatasets();
await switchType(currentType);

editorForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const config = configs[currentType];
    const payload = normalizePayload(readFields(editorFields, config.fields));
    const requestBody = buildRequestBody(currentType, payload);

    try {
        setEditorStatus(editingId ? tr("saving-changes", "Saving changes...") : tr("creating-entry", "Creating entry..."));
        if (editingId) {
            await config.resource.replace(editingId, requestBody);
        } else {
            await config.resource.create(requestBody);
        }
        await loadAllDatasets();
        await switchType(currentType);
        setEditorStatus(editingId ? tr("changes-saved", "Changes saved.") : tr("entry-created", "Entry created."));
    } catch (error) {
        setEditorStatus(error.message || tr("save-failed", "Save failed."), true);
    }
});

resetButton.addEventListener("click", () => {
    editingId = null;
    renderEditor();
    setEditorStatus(tr("editor-reset", "Editor reset."));
});

function buildNav() {
    indexTypeNav.replaceChildren();
    for (const [key, config] of Object.entries(configs)) {
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = config.label();
        button.addEventListener("click", async () => {
            currentType = key;
            editingId = null;
            await switchType(key);
        });
        button.dataset.indexType = key;
        indexTypeNav.appendChild(button);
    }
}

async function loadAllDatasets() {
    datasets.dataSecurity = await referenceApi.dataSecurity().catch(() => []);
    const entries = await Promise.all(
        Object.entries(configs).map(async ([key, config]) => [key, await config.resource.list()])
    );
    for (const [key, rows] of entries) {
        datasets[key] = rows;
    }
}

async function switchType(type) {
    currentType = type;
    const config = configs[type];
    sectionTitle.textContent = config.label();
    sectionHint.textContent = config.hint();
    for (const button of indexTypeNav.querySelectorAll("button")) {
        button.classList.toggle("active", button.dataset.indexType === type);
    }
    renderEditor();
    renderRows();
}

function renderEditor() {
    const config = configs[currentType];
    const record = editingId ? findRecord(currentType, editingId) : defaultRecordFor(currentType);
    renderFields(editorFields, config.fields, datasets);
    populateFields(editorFields, config.fields, record || {}, datasets);

    const idInput = editorFields.querySelector(`[name="${config.idField || "id"}"]`);
    if (idInput && editingId) {
        idInput.disabled = true;
    }
    if (idInput && !editingId && currentType !== "languages") {
        idInput.disabled = true;
        idInput.closest("label")?.classList.add("hidden");
    }
    if (currentType !== "languages") {
        editorFields.querySelector('[name="id"]')?.closest("label")?.classList.add("hidden");
    }
}

function defaultRecordFor(type) {
    if (type === "categories") {
        return { menu: true };
    }
    return {};
}

function renderRows() {
    const config = configs[currentType];
    const rows = datasets[currentType] || [];
    setTableStatus(tr("entries-loaded", `${rows.length} entries loaded.`).replace("{count}", String(rows.length)));
    if (config.reorderEnabled) {
        renderReorderableRows(rows);
        return;
    }
    renderTable(tableRoot, {
        emptyMessage: tr("no-entries-yet", "No entries yet."),
        columns: [
            ...config.columns.map((column) => ({
                ...column,
                header: typeof column.header === "function" ? column.header() : column.header
            })),
            {
                header: tr("actions", "Actions"),
                render: (row) => renderActions(row)
            }
        ],
        rows
    });
}

function renderReorderableRows(rows) {
    const wrapper = document.createElement("div");
    wrapper.className = "stack";

    if (rows.length === 0) {
        const empty = document.createElement("p");
        empty.className = "status";
        empty.textContent = tr("no-entries-yet", "No entries yet.");
        wrapper.appendChild(empty);
        tableRoot.replaceChildren(wrapper);
        return;
    }

    for (const row of rows) {
        wrapper.appendChild(createReorderableRow(row));
    }

    tableRoot.replaceChildren(wrapper);
}

function createReorderableRow(row) {
    const item = document.createElement("div");
    item.className = "editor-row admin-index-row";

    const leading = document.createElement("div");
    leading.className = "editor-row-leading";

    const dragHandle = document.createElement("button");
    dragHandle.type = "button";
    dragHandle.className = "drag-handle";
    dragHandle.textContent = "⋮⋮";
    dragHandle.setAttribute("aria-label", `${tr("reorder", "Reorder")} ${row.name}`);
    leading.appendChild(dragHandle);
    item.appendChild(leading);

    const content = document.createElement("div");
    content.className = "editor-row-label";

    const title = document.createElement("div");
    title.textContent = row.name || row.id;
    content.appendChild(title);

    const meta = buildReorderRowMeta(row);
    if (meta) {
        const detail = document.createElement("div");
        detail.className = "editor-row-meta";
        detail.textContent = meta;
        content.appendChild(detail);
    }

    item.appendChild(content);
    item.appendChild(renderActions(row));

    reorderController.bind({
        item,
        handle: dragHandle,
        id: row[configs[currentType].idField || "id"],
        onMove: (targetId, placement, sourceId) => reorderRows(String(sourceId), String(targetId), placement)
    });

    return item;
}

function buildReorderRowMeta(row) {
    const details = [];
    if (currentType === "infoTypes") {
        details.push(`${tr("base-info", "Base Info")}: ${row.baseInfo ? tr("yes", "Yes") : tr("no", "No")}`);
        details.push(`${tr("kind", "Kind")}: ${row.computedKind ? tr("computed", "Computed") : tr("editable", "Editable")}`);
    }
    if (currentType === "categories") {
        details.push(`${tr("menu", "Menu")}: ${row.menu ? tr("yes", "Yes") : tr("no", "No")}`);
    }
    if (row.indexDataSecurityId) {
        details.push(`${tr("security", "Security")}: ${labelFor("dataSecurity", row.indexDataSecurityId)}`);
    }
    return details.join(" · ");
}

async function reorderRows(sourceId, targetId, placement) {
    const config = configs[currentType];
    const rows = [...(datasets[currentType] || [])];
    const sourceIndex = rows.findIndex((row) => String(row[config.idField || "id"]) === sourceId);
    const targetIndex = rows.findIndex((row) => String(row[config.idField || "id"]) === targetId);
    if (sourceIndex < 0 || targetIndex < 0 || sourceIndex === targetIndex) {
        return;
    }

    const [movedRow] = rows.splice(sourceIndex, 1);
    let insertIndex = targetIndex;
    if (sourceIndex < targetIndex) {
        insertIndex -= 1;
    }
    if (placement === "after") {
        insertIndex += 1;
    }
    rows.splice(insertIndex, 0, movedRow);

    try {
        setTableStatus(tr("saving-order", "Saving order..."));
        const reorderedRows = await config.resource.reorder(rows.map((row) => row[config.idField || "id"]));
        datasets[currentType] = reorderedRows;
        renderRows();
        setTableStatus(tr("order-saved", "Order saved."));
    } catch (error) {
        setTableStatus(error.message || tr("save-failed", "Save failed."), true);
        await loadAllDatasets();
        renderRows();
    }
}

function renderActions(row) {
    const wrapper = document.createElement("div");
    wrapper.className = "editor-row-actions";
    const readOnlyInfoType = currentType === "infoTypes" && Boolean(row.computedKind);

    const editButton = document.createElement("button");
    editButton.type = "button";
    editButton.className = "quiet-button";
    editButton.textContent = tr("edit", "Edit");
    editButton.addEventListener("click", () => {
        editingId = row[configs[currentType].idField || "id"];
        renderEditor();
        setEditorStatus(tr("editing-entry", "Editing entry."));
        scrollEditorIntoView();
    });

    const deleteButton = document.createElement("button");
    deleteButton.type = "button";
    deleteButton.className = "quiet-button";
    deleteButton.textContent = tr("delete", "Delete");
    deleteButton.disabled = readOnlyInfoType;
    deleteButton.addEventListener("click", async () => {
        if (readOnlyInfoType) {
            setTableStatus(tr("computed-info-read-only", "Computed info types are read-only."), true);
            return;
        }
        const id = row[configs[currentType].idField || "id"];
        try {
            setTableStatus(tr("deleting-entry", "Deleting entry..."));
            await configs[currentType].resource.remove(id);
            if (editingId === id) {
                editingId = null;
            }
            await loadAllDatasets();
            await switchType(currentType);
            setTableStatus(tr("entry-deleted", "Entry deleted."));
        } catch (error) {
            setTableStatus(error.message || tr("delete-failed", "Delete failed."), true);
        }
    });

    wrapper.append(editButton, deleteButton);
    return wrapper;
}

function scrollEditorIntoView() {
    editorForm.scrollIntoView({ behavior: "smooth", block: "start" });
}

function findRecord(type, id) {
    if (type === "dataSecurity") {
        return (datasets.dataSecurity || []).find((row) => String(row.id) === String(id));
    }
    return (datasets[type] || []).find((row) => String(row[configs[type].idField || "id"]) === String(id));
}

function labelFor(type, id) {
    if (!id) {
        return "";
    }
    const row = findRecord(type, id);
    return row?.name || row?.displayName || row?.id || id;
}

function asOptions(rows) {
    return [
        { value: "", label: tr("none", "None") },
        ...(rows || []).map((row) => ({
            value: row.id,
            label: row.name || row.displayName || row.id
        }))
    ];
}

function normalizePayload(payload) {
    const normalized = {};
    for (const [key, value] of Object.entries(payload)) {
        if (value instanceof File) {
            normalized[key] = value;
            continue;
        }
        normalized[key] = typeof value === "boolean" ? value : value === "" ? null : value;
    }
    return normalized;
}

function buildRequestBody(type, payload) {
    if (type !== "tags") {
        return payload;
    }

    const hasBadgeUpload = payload.badgeUpload instanceof File;
    if (!hasBadgeUpload) {
        const jsonPayload = { ...payload };
        delete jsonPayload.badgeUpload;
        return jsonPayload;
    }

    const formData = new FormData();
    for (const [key, value] of Object.entries(payload)) {
        if (key === "badgeUpload") {
            if (value instanceof File) {
                formData.append("badgeFile", value);
            }
            continue;
        }
        if (value == null) {
            continue;
        }
        formData.append(key, String(value));
    }
    return formData;
}

function setEditorStatus(message, error = false) {
    editorStatus.textContent = message;
    editorStatus.classList.toggle("error", error);
}

function setTableStatus(message, error = false) {
    tableStatus.textContent = message;
    tableStatus.classList.toggle("error", error);
}

function tr(key, fallback) {
    return translateLabel(t, key, fallback);
}
