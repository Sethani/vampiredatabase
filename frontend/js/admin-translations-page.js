import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { adminIndexApi, adminTranslationApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { createTable } from "/js/ui/table.js";

const PAGE = "admin-translations";

const filterInput = document.getElementById("translation-filter");
const statusRoot = document.getElementById("translation-status");
const tableRoot = document.getElementById("translation-table");
const saveAllButtons = [
    document.getElementById("translation-save-all"),
    document.getElementById("translation-save-all-bottom")
].filter(Boolean);

await guardPage();
await initializeShell();

const t = await loadTranslationsMap(PAGE, true);
const state = {
    rows: [],
    rowsByKey: new Map(),
    languages: [],
    dirtyByRow: new Map(),
    savingRows: new Set(),
    savingAll: false,
    filter: ""
};

filterInput?.addEventListener("input", () => {
    state.filter = filterInput.value.trim().toLowerCase();
    render();
});

for (const button of saveAllButtons) {
    button.addEventListener("click", () => {
        void saveAll();
    });
}

await loadData();

async function loadData() {
    try {
        setStatus(tr("loading", "Loading..."));
        const [languages, rows] = await Promise.all([
            adminIndexApi.languages.list(),
            adminTranslationApi.list()
        ]);
        state.languages = Array.isArray(languages) ? languages : [];
        state.rows = Array.isArray(rows) ? rows : [];
        state.rowsByKey = new Map(state.rows.map((row) => [rowKey(row), row]));
        state.dirtyByRow.clear();
        render();
        setStatus(
            tr("translations-loaded", "{count} translation rows loaded.").replace(
                "{count}",
                String(filteredRows().length)
            )
        );
    } catch (error) {
        setStatus(error.message || tr("translations-load-failed", "Translations could not be loaded."), true);
    }
}

function render() {
    const languages = state.languages;
    const rows = filteredRows();
    const columns = [
        {
            header: tr("system-name", "System name"),
            render: (row) => row.systemName
        },
        {
            header: tr("page", "Page"),
            render: (row) => row.page
        },
        ...languages.map((language) => ({
            header: language.id,
            headerRender: () => renderLanguageHeader(language),
            render: (row) => renderTranslationInput(row, language.id),
            cellClassName: "translation-cell"
        })),
        {
            header: tr("actions", "Actions"),
            render: (row) => renderSaveButton(row)
        }
    ];

    tableRoot.replaceChildren(
        createTable({
            columns,
            rows,
            emptyMessage: tr("no-translations-found", "No translations match the current filter."),
            className: "translation-table-shell"
        })
    );
    updateSaveAllState();
}

function renderLanguageHeader(language) {
    const wrapper = document.createElement("div");
    wrapper.className = "translation-language-header";

    const code = document.createElement("strong");
    code.textContent = language.id;
    wrapper.appendChild(code);

    const name = document.createElement("span");
    name.className = "hint";
    name.textContent = language.name || language.id;
    wrapper.appendChild(name);

    return wrapper;
}

function renderTranslationInput(row, languageId) {
    const input = document.createElement("textarea");
    input.rows = 2;
    input.className = "translation-input";
    input.value = currentValue(row, languageId);
    input.dataset.rowKey = rowKey(row);
    input.dataset.languageId = languageId;
    input.setAttribute("aria-label", `${row.systemName} ${languageId}`);
    input.classList.toggle("translation-input-dirty", isDirty(rowKey(row), languageId));
    input.addEventListener("input", () => {
        handleInputChange(row, languageId, input.value);
        input.classList.toggle("translation-input-dirty", isDirty(rowKey(row), languageId));
    });
    return input;
}

function renderSaveButton(row) {
    const button = document.createElement("button");
    const key = rowKey(row);
    button.type = "button";
    button.textContent = state.savingRows.has(key) ? tr("saving-row", "Saving...") : tr("save", "Save");
    button.dataset.rowKey = key;
    button.disabled = !state.dirtyByRow.has(key) || state.savingRows.has(key) || state.savingAll;
    button.addEventListener("click", () => {
        void saveRow(row);
    });
    return button;
}

function handleInputChange(row, languageId, value) {
    const key = rowKey(row);
    const original = row.translations?.[languageId] ?? "";
    const rowDirty = state.dirtyByRow.get(key) ?? new Map();

    if (value === original) {
        rowDirty.delete(languageId);
    } else {
        rowDirty.set(languageId, value);
    }

    if (rowDirty.size === 0) {
        state.dirtyByRow.delete(key);
    } else {
        state.dirtyByRow.set(key, rowDirty);
    }

    updateRowSaveState(key);
    updateSaveAllState();
}

async function saveRow(row) {
    const key = rowKey(row);
    const dirty = state.dirtyByRow.get(key);
    if (!dirty || dirty.size === 0 || state.savingRows.has(key)) {
        return;
    }

    state.savingRows.add(key);
    updateRowSaveState(key);
    updateSaveAllState();
    setStatus(tr("saving-row", "Saving..."));

    try {
        const saved = await adminTranslationApi.saveRow({
            sourceType: row.sourceType,
            sourceId: row.sourceId,
            translations: Object.fromEntries(dirty.entries())
        });
        mergeSavedRow(saved);
        setStatus(tr("row-saved", "Translation row saved."));
    } catch (error) {
        setStatus(error.message || tr("translations-save-failed", "Translations could not be saved."), true);
    } finally {
        state.savingRows.delete(key);
        render();
    }
}

async function saveAll() {
    if (state.savingAll || state.dirtyByRow.size === 0) {
        return;
    }

    state.savingAll = true;
    updateSaveAllState();
    setStatus(tr("saving-all", "Saving all changes..."));

    try {
        const payload = [...state.dirtyByRow.entries()].map(([key, translations]) => {
            const row = state.rowsByKey.get(key);
            return {
                sourceType: row.sourceType,
                sourceId: row.sourceId,
                translations: Object.fromEntries(translations.entries())
            };
        });
        const savedRows = await adminTranslationApi.saveAll(payload);
        for (const saved of Array.isArray(savedRows) ? savedRows : []) {
            mergeSavedRow(saved);
        }
        setStatus(tr("all-saved", "All translation changes saved."));
    } catch (error) {
        setStatus(error.message || tr("translations-save-all-failed", "Unsaved translations could not be saved."), true);
    } finally {
        state.savingAll = false;
        render();
    }
}

function mergeSavedRow(savedRow) {
    const key = rowKey(savedRow);
    const existing = state.rowsByKey.get(key);
    if (!existing) {
        return;
    }

    existing.translations = { ...(savedRow.translations || {}) };
    existing.systemName = savedRow.systemName;
    existing.page = savedRow.page;
    state.dirtyByRow.delete(key);
}

function filteredRows() {
    if (!state.filter) {
        return state.rows;
    }

    return state.rows.filter((row) => {
        const haystack = [
            row.systemName,
            row.page,
            row.sourceType,
            ...Object.values(row.translations || {})
        ]
            .join(" ")
            .toLowerCase();
        return haystack.includes(state.filter);
    });
}

function rowKey(row) {
    return `${row.sourceType}:${row.sourceId}`;
}

function currentValue(row, languageId) {
    const dirty = state.dirtyByRow.get(rowKey(row));
    if (dirty?.has(languageId)) {
        return dirty.get(languageId);
    }
    return row.translations?.[languageId] ?? "";
}

function isDirty(key, languageId) {
    return state.dirtyByRow.get(key)?.has(languageId) ?? false;
}

function updateRowSaveState(key) {
    for (const button of tableRoot.querySelectorAll(`button[data-row-key="${cssEscape(key)}"]`)) {
        button.disabled = !state.dirtyByRow.has(key) || state.savingRows.has(key) || state.savingAll;
        button.textContent = state.savingRows.has(key) ? tr("saving-row", "Saving...") : tr("save", "Save");
    }
}

function updateSaveAllState() {
    const disabled = state.dirtyByRow.size === 0 || state.savingAll || state.savingRows.size > 0;
    for (const button of saveAllButtons) {
        button.disabled = disabled;
        button.textContent = state.savingAll ? tr("saving-all", "Saving all changes...") : tr("save-all", "Save All");
    }
}

function setStatus(message, isError = false) {
    statusRoot.textContent = message;
    statusRoot.classList.toggle("is-error", Boolean(isError));
}

function tr(key, fallback) {
    return translateLabel(t, key, fallback);
}

function cssEscape(value) {
    return window.CSS?.escape ? window.CSS.escape(value) : value.replace(/["\\]/g, "\\$&");
}
