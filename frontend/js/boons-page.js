import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import {
    MAX_BOON_SORT_RULES,
    boonSortDirectionOptions,
    boonSortFieldOptions,
    defaultBoonSortRules,
    normalizeBoonSortRules,
    serializeBoonSortRules,
    summarizeBoonSortRules
} from "/js/boon-sorting.js";
import { boonApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { derivePersonDisplayLabel, formatDisplayLabel } from "/js/labels.js";
import { renderTable } from "/js/ui/table.js";
import { decorateControlWithIcon, setIconOnlyControl } from "/js/ui/icons.js";

const STORAGE_KEY = "vd.boons.sort.v1";
const MIN_PAGE_SIZE = 10;
const MAX_PAGE_SIZE = 100;

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("boons", true);

const subtitle = document.getElementById("boons-subtitle");
const status = document.getElementById("boons-status");
const actions = document.getElementById("boons-actions");
const list = document.getElementById("boons-list");
const sortToggle = document.getElementById("boons-sort-toggle");
const sortPanel = document.getElementById("boons-sort-panel");
const sortRulesRoot = document.getElementById("boons-sort-rules");
const sortApplyButton = document.getElementById("boons-sort-apply");
const sortResetButton = document.getElementById("boons-sort-reset");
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
let currentSortRules = readStoredSort();
let draftSortRules = cloneRules(currentSortRules);
let currentState = {
    page: 0,
    size: 25
};
let lastResponse = emptyPage();

renderSortPanel();
updateSortToggleLabel();
sortToggle?.addEventListener("click", () => {
    sortPanel.classList.toggle("hidden");
});
sortApplyButton?.addEventListener("click", async () => {
    currentSortRules = normalizeBoonSortRules(draftSortRules);
    writeStoredSortRules(currentSortRules);
    updateSortToggleLabel();
    sortPanel.classList.add("hidden");
    currentState.page = 0;
    await loadBoons();
});
sortResetButton?.addEventListener("click", () => {
    draftSortRules = defaultBoonSortRules();
    renderSortPanel();
});
decorateControlWithIcon(sortApplyButton, "apply", translateLabel(t, "apply", "Apply"));
decorateControlWithIcon(sortResetButton, "reset", translateLabel(t, "reset", "Reset"));

renderActions();
await loadBoons();
renderPaginationLabels();
renderPagination();

paginationControls.forEach((control) => {
    control.form.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (await applyTypedPageSize(control.sizeInput)) {
            return;
        }
        await goToTypedPage(control.input);
    });
    control.firstButton?.addEventListener("click", async () => goToPage(0));
    control.previousButton?.addEventListener("click", async () => goToPage(currentState.page - 1));
    control.nextButton?.addEventListener("click", async () => goToPage(currentState.page + 1));
    control.lastButton?.addEventListener("click", async () => goToPage(effectiveTotalPages() - 1));
});

async function loadBoons() {
    setStatus(translateLabel(t, "loading", "Loading..."), false);

    try {
        const requestedPage = currentState.page;
        const requestedSize = currentState.size;
        lastResponse = normalizePageResponse(await boonApi.list({
            query: {
                page: requestedPage,
                size: requestedSize,
                sort: serializeBoonSortRules(currentSortRules)
            }
        }), requestedPage, requestedSize);
        currentState.page = clampPageIndex(lastResponse.page, effectiveTotalPages(lastResponse));
        currentState.size = clampPageSize(lastResponse.size);
        renderBoons(lastResponse.content);
        renderPagination(lastResponse);
        setStatus("", false);
    } catch (error) {
        lastResponse = emptyPage(currentState.page, currentState.size);
        renderBoons([]);
        renderPagination(lastResponse);
        subtitle.textContent = translateLabel(t, "boons-load-failed", "Boons could not be loaded.");
        setStatus(error.message || translateLabel(t, "boons-load-failed", "Boons could not be loaded."), true);
    }
}

function renderSortPanel() {
    if (!sortRulesRoot) {
        return;
    }

    const fieldOptions = boonSortFieldOptions(t, translateLabel);
    const directionOptions = boonSortDirectionOptions(t, translateLabel);

    sortRulesRoot.replaceChildren();
    for (let index = 0; index < MAX_BOON_SORT_RULES; index += 1) {
        const rule = draftSortRules[index] || { field: "", direction: "asc" };
        const row = document.createElement("div");
        row.className = "sort-rule-row";

        const fieldLabel = document.createElement("label");
        fieldLabel.className = "filter-field";
        const fieldTitle = document.createElement("span");
        fieldTitle.textContent = translateLabel(t, "sort-column", "Column");
        const fieldSelect = document.createElement("select");
        fieldSelect.appendChild(new Option(translateLabel(t, "none", "None"), ""));
        fieldOptions.forEach((option) => {
            fieldSelect.appendChild(new Option(option.label, option.value, false, option.value === rule.field));
        });
        fieldSelect.value = rule.field || "";
        fieldSelect.addEventListener("change", () => {
            draftSortRules[index] = {
                field: fieldSelect.value,
                direction: directionSelect.value || "asc"
            };
        });
        fieldLabel.append(fieldTitle, fieldSelect);

        const directionLabel = document.createElement("label");
        directionLabel.className = "filter-field";
        const directionTitle = document.createElement("span");
        directionTitle.textContent = translateLabel(t, "sort-direction", "Direction");
        const directionSelect = document.createElement("select");
        directionOptions.forEach((option) => {
            directionSelect.appendChild(new Option(option.label, option.value, false, option.value === rule.direction));
        });
        directionSelect.value = rule.direction || "asc";
        directionSelect.addEventListener("change", () => {
            draftSortRules[index] = {
                field: fieldSelect.value,
                direction: directionSelect.value || "asc"
            };
        });
        directionLabel.append(directionTitle, directionSelect);

        row.append(fieldLabel, directionLabel);
        sortRulesRoot.appendChild(row);
    }
}

function renderActions() {
    actions.replaceChildren();
    if (user.permissions?.includes("Keeper") || user.permissions?.includes("Admin")) {
        const createLink = document.createElement("a");
        createLink.href = user.personEntityId
            ? `/boon-editor.html?personId=${encodeURIComponent(user.personEntityId)}`
            : "/boon-editor.html";
        decorateControlWithIcon(createLink, "boon", translateLabel(t, "create-boon", "Create boon"));
        actions.appendChild(createLink);
    }
}

function renderBoons(boons) {
    renderTable(list, {
        caption: translateLabel(t, "visible-boons-subtitle", "Visible boons across the site."),
        rows: boons,
        emptyMessage: translateLabel(t, "no-visible-boons", "No visible boons right now."),
        onRowClick: (item) => {
            window.location.href = `/boon.html?id=${encodeURIComponent(item.boon?.entityId || "")}`;
        },
        columns: [
            {
                header: translateLabel(t, "boon", "Boon"),
                render: (item) => formatDisplayLabel(item.indexBoon?.name || translateLabel(t, "boon", "Boon"))
            },
            {
                header: translateLabel(t, "debtor", "Debtor"),
                render: (item) => personLabel(item.debtor)
            },
            {
                header: translateLabel(t, "creditor", "Creditor"),
                render: (item) => personLabel(item.creditor)
            },
            {
                header: translateLabel(t, "granted-at", "Granted at"),
                render: (item) => formatBoonDate(item.boon?.grantedAt)
            },
            {
                header: translateLabel(t, "fulfilled-at", "Fulfilled at"),
                render: (item) => formatBoonDate(item.boon?.fulfilledAt)
            }
        ]
    });
}

function personLabel(person) {
    return derivePersonDisplayLabel(person, translateLabel(t, "person", "Person"));
}

function formatBoonDate(value) {
    if (!value) {
        return "—";
    }
    const dateValue = String(value).slice(0, 10);
    return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(`${dateValue}T12:00:00`));
}

function createLink(label, href) {
    const link = document.createElement("a");
    link.href = href;
    link.textContent = label;
    return link;
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}

function updateSortToggleLabel() {
    if (!sortToggle) {
        return;
    }
    sortToggle.textContent = summarizeBoonSortRules(currentSortRules, t, translateLabel);
}

function renderPaginationLabels() {
    paginationControls.forEach((control) => {
        const pageLabel = control.form.querySelector(".pagination-page-input span");
        const sizeLabel = control.form.querySelector(".pagination-size-input span");
        if (pageLabel) {
            pageLabel.textContent = translateLabel(t, "page", "Page");
        }
        if (sizeLabel) {
            sizeLabel.textContent = translateLabel(t, "per-page", "Per page");
        }
        control.firstButton?.setAttribute("aria-label", translateLabel(t, "first-page", "First page"));
        control.previousButton?.setAttribute("aria-label", translateLabel(t, "previous-page", "Previous page"));
        control.nextButton?.setAttribute("aria-label", translateLabel(t, "next-page", "Next page"));
        control.lastButton?.setAttribute("aria-label", translateLabel(t, "last-page", "Last page"));
        setIconOnlyControl(control.goButton, "forward", translateLabel(t, "go", "Go"));
    });
}

function renderPagination(response = lastResponse) {
    const totalPages = effectiveTotalPages(response);
    const currentPage = clampPageIndex(response?.page ?? currentState.page, totalPages);
    const displayPage = currentPage + 1;
    const totalLabel = translateLabel(t, "of", "of");
    const showPaging = totalPages > 1;

    paginationControls.forEach((control) => {
        control.form.classList.toggle("hidden", !showPaging);
        control.input.value = String(displayPage);
        control.sizeInput.value = String(clampPageSize(response?.size ?? currentState.size));
        control.total.textContent = `${totalLabel} ${Math.max(totalPages, 1)}`;
        control.firstButton.disabled = !showPaging || currentPage <= 0;
        control.previousButton.disabled = !showPaging || currentPage <= 0;
        control.nextButton.disabled = !showPaging || currentPage >= totalPages - 1;
        control.lastButton.disabled = !showPaging || currentPage >= totalPages - 1;
        control.goButton.disabled = false;
    });
}

async function goToTypedPage(input) {
    const parsed = Number.parseInt(input.value, 10);
    if (!Number.isInteger(parsed) || parsed < 1) {
        renderPagination(lastResponse);
        return;
    }
    await goToPage(parsed - 1);
}

async function applyTypedPageSize(input) {
    const parsed = Number.parseInt(input.value, 10);
    if (!Number.isInteger(parsed)) {
        renderPagination(lastResponse);
        return false;
    }
    const clamped = clampPageSize(parsed);
    if (clamped !== currentState.size) {
        currentState.size = clamped;
        currentState.page = 0;
        await loadBoons();
        return true;
    }
    renderPagination(lastResponse);
    return false;
}

async function goToPage(nextPage) {
    const boundedPage = clampPageIndex(nextPage, effectiveTotalPages(lastResponse));
    if (boundedPage === currentState.page) {
        renderPagination(lastResponse);
        return;
    }
    currentState.page = boundedPage;
    await loadBoons();
}

function clampPageSize(value) {
    return Math.max(MIN_PAGE_SIZE, Math.min(MAX_PAGE_SIZE, value));
}

function effectiveTotalPages(response = lastResponse) {
    return Math.max(Number(response?.totalPages) || 1, 1);
}

function emptyPage(page = 0, size = 25) {
    return {
        content: [],
        page,
        size,
        totalElements: 0,
        totalPages: 0
    };
}

function normalizePageResponse(response, requestedPage, requestedSize) {
    if (Array.isArray(response)) {
        return {
            content: response,
            page: 0,
            size: response.length || requestedSize,
            totalElements: response.length,
            totalPages: 1
        };
    }
    return {
        content: Array.isArray(response?.content) ? response.content : [],
        page: Number.isInteger(response?.page) ? response.page : requestedPage,
        size: clampPageSize(response?.size ?? requestedSize),
        totalElements: Number(response?.totalElements) || 0,
        totalPages: Math.max(Number(response?.totalPages) || 1, 1)
    };
}

function clampPageIndex(pageIndex, totalPages) {
    const safePageIndex = Number.isFinite(pageIndex) ? pageIndex : 0;
    return Math.min(Math.max(safePageIndex, 0), Math.max(totalPages - 1, 0));
}

function readStoredSort() {
    try {
        const stored = window.localStorage.getItem(STORAGE_KEY);
        if (!stored) {
            return defaultBoonSortRules();
        }
        return normalizeBoonSortRules(JSON.parse(stored));
    } catch {
        return defaultBoonSortRules();
    }
}

function writeStoredSortRules(value) {
    try {
        window.localStorage.setItem(STORAGE_KEY, JSON.stringify(normalizeBoonSortRules(value)));
    } catch {
        // Ignore storage failures.
    }
}

function cloneRules(value) {
    return normalizeBoonSortRules(value).map((rule) => ({ ...rule }));
}
