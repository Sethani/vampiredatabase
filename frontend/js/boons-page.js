import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { DEFAULT_BOON_SORT, boonSortOptions } from "/js/boon-sorting.js";
import { boonApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { derivePersonDisplayLabel, formatDisplayLabel } from "/js/labels.js";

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
const sortSelect = document.getElementById("boons-sort");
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
let currentSort = readStoredSort();
let currentState = {
    page: 0,
    size: 25
};
let lastResponse = emptyPage();

renderSortOptions();
sortSelect?.addEventListener("change", async () => {
    currentSort = sortSelect.value || DEFAULT_BOON_SORT;
    writeStoredSort(currentSort);
    currentState.page = 0;
    await loadBoons();
});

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
                sort: currentSort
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

function renderSortOptions() {
    if (!sortSelect) {
        return;
    }

    sortSelect.replaceChildren();
    boonSortOptions(t, translateLabel).forEach((option) => {
        sortSelect.appendChild(new Option(option.label, option.value, false, option.value === currentSort));
    });
    sortSelect.value = currentSort;
}

function renderActions() {
    actions.replaceChildren();
    if (user.permissions?.includes("Keeper") || user.permissions?.includes("Admin")) {
        const createLink = document.createElement("a");
        createLink.href = user.personEntityId
            ? `/boon-editor.html?personId=${encodeURIComponent(user.personEntityId)}`
            : "/boon-editor.html";
        createLink.textContent = translateLabel(t, "create-boon", "Create boon");
        actions.appendChild(createLink);
    }
}

function renderBoons(boons) {
    list.replaceChildren();
    if (!boons.length) {
        list.appendChild(createHintParagraph(translateLabel(t, "no-visible-boons", "No visible boons right now.")));
        return;
    }

    boons.forEach((item) => {
        const article = document.createElement("article");
        article.className = "relation-card";

        const heading = document.createElement("div");
        heading.className = "relation-card-head";

        const title = document.createElement("h3");
        title.appendChild(createLink(
            formatDisplayLabel(item.indexBoon?.name || translateLabel(t, "boon", "Boon")),
            `/boon.html?id=${encodeURIComponent(item.boon?.entityId || "")}`
        ));
        heading.appendChild(title);

        const links = document.createElement("div");
        links.className = "toolbar";

        if (user.permissions?.includes("Keeper") || user.permissions?.includes("Admin")) {
            links.appendChild(createLink(
                translateLabel(t, "edit-boon", "Edit boon"),
                `/boon-editor.html?id=${encodeURIComponent(item.boon?.entityId || "")}`
            ));
        }

        if (links.children.length) {
            heading.appendChild(links);
        }

        article.appendChild(heading);
        article.appendChild(createMetaLine(
            `${translateLabel(t, "debtor", "Debtor")}: ${personLabel(item.debtor)}`
        ));
        article.appendChild(createMetaLine(
            `${translateLabel(t, "creditor", "Creditor")}: ${personLabel(item.creditor)}`
        ));
        article.appendChild(createMetaLine(
            `${translateLabel(t, "granted-at", "Granted at")}: ${formatBoonDate(item.boon?.grantedAt)}`
        ));
        if (item.boon?.fulfilledAt) {
            article.appendChild(createMetaLine(
                `${translateLabel(t, "fulfilled-at", "Fulfilled at")}: ${formatBoonDate(item.boon.fulfilledAt)}`
            ));
        }

        list.appendChild(article);
    });
}

function personLabel(person) {
    return derivePersonDisplayLabel(person, translateLabel(t, "person", "Person"));
}

function formatBoonDate(value) {
    if (!value) {
        return translateLabel(t, "unknown", "Unknown");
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

function createMetaLine(text) {
    const paragraph = document.createElement("p");
    paragraph.className = "relation-meta";
    paragraph.textContent = text;
    return paragraph;
}

function createHintParagraph(text) {
    const paragraph = document.createElement("p");
    paragraph.className = "hint";
    paragraph.textContent = text;
    return paragraph;
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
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
        control.goButton.textContent = translateLabel(t, "go", "Go");
        control.firstButton?.setAttribute("aria-label", translateLabel(t, "first-page", "First page"));
        control.previousButton?.setAttribute("aria-label", translateLabel(t, "previous-page", "Previous page"));
        control.nextButton?.setAttribute("aria-label", translateLabel(t, "next-page", "Next page"));
        control.lastButton?.setAttribute("aria-label", translateLabel(t, "last-page", "Last page"));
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
        return stored || DEFAULT_BOON_SORT;
    } catch {
        return DEFAULT_BOON_SORT;
    }
}

function writeStoredSort(value) {
    try {
        window.localStorage.setItem(STORAGE_KEY, value || DEFAULT_BOON_SORT);
    } catch {
        // Ignore storage failures.
    }
}
