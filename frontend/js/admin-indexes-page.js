import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { adminIndexApi } from "/js/resources.js";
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

const datasets = {};
let currentType = "infoTypes";
let editingId = null;

const configs = {
    infoTypes: {
        label: "Info Types",
        hint: "Defines the info fields users can fill on person records.",
        resource: adminIndexApi.infoTypes,
        columns: [
            { header: "Name", key: "name" },
            { header: "Base Info", render: (row) => row.baseInfo ? "Yes" : "" },
            { header: "Security", render: (row) => row.indexDataSecurityId || "" },
            { header: "Order", render: (row) => row.viewOrder ?? "" }
        ],
        fields: [
            { name: "name", label: "Name", type: "text", required: true, placeholder: "Apparent age" },
            { name: "baseInfo", label: "Base Info", type: "checkbox" },
            { name: "indexDataSecurityId", label: "Security Tag Id", type: "text", placeholder: "Optional UUID" }
        ]
    },
    categories: {
        label: "Tag Categories",
        hint: "Defines the groups shown in menus and person search projections.",
        resource: adminIndexApi.categories,
        columns: [
            { header: "Name", key: "name" },
            { header: "Security", render: (row) => row.indexDataSecurityId || "" },
            { header: "Order", render: (row) => row.viewOrder ?? "" }
        ],
        fields: [
            { name: "name", label: "Name", type: "text", required: true, placeholder: "Domain" },
            { name: "indexDataSecurityId", label: "Security Tag Id", type: "text", placeholder: "Optional UUID" }
        ]
    },
    tags: {
        label: "Index Tags",
        hint: "Defines the tag values available inside categories, including relation helpers.",
        resource: adminIndexApi.tags,
        columns: [
            { header: "Name", key: "name" },
            { header: "Category", render: (row) => labelFor("categories", row.categoryId) },
            { header: "Parent", render: (row) => labelFor("tags", row.parentTagId) },
            { header: "Related Tag", render: (row) => labelFor("tags", row.relatedIndexTagId) },
            { header: "Related Category", render: (row) => labelFor("categories", row.relatedCategoryId) },
            { header: "Rank", key: "rankPoints" }
        ],
        fields: [
            { name: "name", label: "Name", type: "text", required: true, placeholder: "Citizen to domain" },
            { name: "categoryId", label: "Category", type: "select", required: true, options: (ctx) => asOptions(ctx.categories) },
            { name: "parentTagId", label: "Parent Tag", type: "select", options: (ctx) => asOptions(ctx.tags) },
            { name: "relatedIndexTagId", label: "Related Tag", type: "select", options: (ctx) => asOptions(ctx.tags) },
            { name: "relatedCategoryId", label: "Related Category", type: "select", options: (ctx) => asOptions(ctx.categories) },
            { name: "indexDataSecurityId", label: "Security Tag Id", type: "text", placeholder: "Optional UUID" },
            { name: "rankPoints", label: "Rank Points", type: "number", min: 0, step: 1, required: true }
        ]
    },
    eventTemplates: {
        label: "Event Templates",
        hint: "Defines standard event presets that can prefill event creation.",
        resource: adminIndexApi.eventTemplates,
        columns: [
            { header: "Name", key: "name" },
            { header: "Address", render: (row) => row.defaultAddress || "" },
            { header: "Default Domain", render: (row) => labelFor("tags", row.defaultDomainId) },
            { header: "Default Host Title", render: (row) => labelFor("tags", row.defaultHostTitleId) },
            { header: "XP", key: "xp" }
        ],
        fields: [
            { name: "name", label: "Name", type: "text", required: true, placeholder: "Court" },
            { name: "defaultAddress", label: "Default Address", type: "text", placeholder: "Elysium" },
            { name: "defaultDomainId", label: "Default Domain Tag", type: "select", options: (ctx) => asOptions(ctx.tags) },
            { name: "defaultHostTitleId", label: "Default Host Title", type: "select", options: (ctx) => asOptions(ctx.tags) },
            { name: "xp", label: "XP", type: "number", min: 0, step: 1, required: true }
        ]
    },
    boonTypes: {
        label: "Boon Types",
        hint: "Defines the boon sizes that can be recorded between people.",
        resource: adminIndexApi.boonTypes,
        columns: [
            { header: "Name", key: "name" },
            { header: "Size", key: "size" }
        ],
        fields: [
            { name: "name", label: "Name", type: "text", required: true, placeholder: "Major" },
            { name: "size", label: "Size", type: "number", min: 0, step: 1, required: true }
        ]
    },
    languages: {
        label: "Languages",
        hint: "Defines the language ids available for translations and user profiles.",
        resource: adminIndexApi.languages,
        idField: "id",
        columns: [
            { header: "Id", key: "id" },
            { header: "Name", key: "name" }
        ],
        fields: [
            { name: "id", label: "Language Id", type: "text", required: true, placeholder: "NL" },
            { name: "name", label: "Name", type: "text", required: true, placeholder: "Nederlands" }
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

    try {
        setEditorStatus(editingId ? "Saving changes..." : "Creating entry...");
        if (editingId) {
            await config.resource.replace(editingId, payload);
        } else {
            await config.resource.create(payload);
        }
        await loadAllDatasets();
        await switchType(currentType);
        setEditorStatus(editingId ? "Changes saved." : "Entry created.");
    } catch (error) {
        setEditorStatus(error.message || "Save failed.", true);
    }
});

resetButton.addEventListener("click", () => {
    editingId = null;
    renderEditor();
    setEditorStatus("Editor reset.");
});

function buildNav() {
    indexTypeNav.replaceChildren();

    for (const [key, config] of Object.entries(configs)) {
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = config.label;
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

    sectionTitle.textContent = config.label;
    sectionHint.textContent = config.hint;

    for (const button of indexTypeNav.querySelectorAll("button")) {
        button.classList.toggle("active", button.dataset.indexType === type);
    }

    renderEditor();
    renderRows();
}

function renderEditor() {
    const config = configs[currentType];
    const record = editingId ? findRecord(currentType, editingId) : {};
    const fields = config.fields.map((field) =>
        field.name === config.idField && editingId
            ? { ...field, placeholder: "", required: true }
            : field
    );

    renderFields(editorFields, fields, datasets);
    populateFields(editorFields, fields, record || {}, datasets);

    const idInput = editorFields.querySelector(`[name="${config.idField || "id"}"]`);
    if (idInput && editingId) {
        idInput.disabled = true;
    }
    if (idInput && !editingId && currentType !== "languages") {
        idInput.disabled = true;
        idInput.closest("label")?.classList.add("hidden");
    }
    if (currentType !== "languages") {
        const languageIdLabel = editorFields.querySelector('[name="id"]')?.closest("label");
        if (languageIdLabel) {
            languageIdLabel.classList.add("hidden");
        }
    }
}

function renderRows() {
    const config = configs[currentType];
    const rows = datasets[currentType] || [];

    setTableStatus(`${rows.length} entries loaded.`);

    renderTable(tableRoot, {
        emptyMessage: "No entries yet.",
        columns: [
            ...config.columns,
            {
                header: "Actions",
                render: (row) => renderActions(row)
            }
        ],
        rows
    });
}

function renderActions(row) {
    const wrapper = document.createElement("div");
    wrapper.className = "toolbar";

    const editButton = document.createElement("button");
    editButton.type = "button";
    editButton.textContent = "Edit";
    editButton.addEventListener("click", () => {
        editingId = row[configs[currentType].idField || "id"];
        renderEditor();
        setEditorStatus(`Editing ${row.name || row.id}.`);
    });

    const deleteButton = document.createElement("button");
    deleteButton.type = "button";
    deleteButton.className = "quiet-button";
    deleteButton.textContent = "Delete";
    deleteButton.addEventListener("click", async () => {
        const id = row[configs[currentType].idField || "id"];
        try {
            setTableStatus("Deleting entry...");
            await configs[currentType].resource.remove(id);
            if (editingId === id) {
                editingId = null;
            }
            await loadAllDatasets();
            await switchType(currentType);
            setTableStatus("Entry deleted.");
        } catch (error) {
            setTableStatus(error.message || "Delete failed.", true);
        }
    });

    wrapper.append(editButton, deleteButton);
    return wrapper;
}

function findRecord(type, id) {
    return (datasets[type] || []).find((row) => String(row[configs[type].idField || "id"]) === String(id));
}

function labelFor(type, id) {
    if (!id) {
        return "";
    }
    const row = findRecord(type, id);
    return row?.name || row?.id || id;
}

function asOptions(rows) {
    return [
        { value: "", label: "None" },
        ...(rows || []).map((row) => ({
            value: row.id,
            label: row.name || row.id
        }))
    ];
}

function normalizePayload(payload) {
    const normalized = {};
    for (const [key, value] of Object.entries(payload)) {
        normalized[key] = value === "" ? null : value;
    }
    return normalized;
}

function setEditorStatus(message, error = false) {
    editorStatus.textContent = message;
    editorStatus.classList.toggle("error", error);
}

function setTableStatus(message, error = false) {
    tableStatus.textContent = message;
    tableStatus.classList.toggle("error", error);
}
