import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { eventApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { formatDisplayLabel } from "/js/labels.js";
import { decorateControlWithIcon, setIconOnlyControl } from "/js/ui/icons.js";

const MIN_PAGE_SIZE = 10;
const MAX_PAGE_SIZE = 100;

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("events", true);

const subtitle = document.getElementById("events-subtitle");
const status = document.getElementById("events-status");
const actions = document.getElementById("events-actions");
const list = document.getElementById("events-list");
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

let currentState = {
    page: 0,
    size: 25
};
let lastResponse = emptyPage();

renderActions();
await loadEvents();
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

async function loadEvents() {
    setStatus(translateLabel(t, "loading", "Loading..."), false);

    try {
        const requestedPage = currentState.page;
        const requestedSize = currentState.size;
        lastResponse = normalizePageResponse(await eventApi.list({
            query: {
                page: requestedPage,
                size: requestedSize
            }
        }), requestedPage, requestedSize);
        currentState.page = clampPageIndex(lastResponse.page, effectiveTotalPages(lastResponse));
        currentState.size = clampPageSize(lastResponse.size);
        renderEvents(lastResponse.content);
        renderPagination(lastResponse);
        setStatus("", false);
    } catch (error) {
        lastResponse = emptyPage(currentState.page, currentState.size);
        renderEvents([]);
        renderPagination(lastResponse);
        subtitle.textContent = translateLabel(t, "events-load-failed", "Events could not be loaded.");
        setStatus(error.message || translateLabel(t, "events-load-failed", "Events could not be loaded."), true);
    }
}

function renderActions() {
    actions.replaceChildren();
    const attendanceLink = createLink(translateLabel(t, "annual-attendance", "Annual attendance"), "/annual-attendance.html");
    actions.appendChild(attendanceLink);
    if (user.permissions?.includes("Keeper") || user.permissions?.includes("Admin")) {
        const createLink = document.createElement("a");
        createLink.href = user.personEntityId
            ? `/event-editor.html?personId=${encodeURIComponent(user.personEntityId)}`
            : "/event-editor.html";
        decorateControlWithIcon(createLink, "event", translateLabel(t, "create-event", "Create event"));
        actions.appendChild(createLink);
    }
}

function renderEvents(events) {
    list.replaceChildren();
    if (!events.length) {
        list.appendChild(createHintParagraph(translateLabel(t, "no-visible-events", "No visible events right now.")));
        return;
    }

    events.forEach((item) => {
        const article = document.createElement("article");
        article.className = "relation-card";

        const heading = document.createElement("div");
        heading.className = "relation-card-head";

        const title = document.createElement("h3");
        const titleLink = createLink(
            item.event?.name || translateLabel(t, "event", "Event"),
            `/event.html?id=${encodeURIComponent(item.event?.entityId || "")}`
        );
        title.appendChild(titleLink);
        heading.appendChild(title);

        const links = document.createElement("div");
        links.className = "toolbar";

        if (item.host?.id) {
            links.appendChild(createLink(
                translateLabel(t, "host", "Host"),
                `/person.html?id=${encodeURIComponent(item.host.id)}`
            ));
        }

        if (user.permissions?.includes("Keeper") || user.permissions?.includes("Admin")) {
            links.appendChild(createLink(
                translateLabel(t, "edit-event", "Edit event"),
                `/event-editor.html?id=${encodeURIComponent(item.event.entityId)}`
            ));
        }

        if (links.children.length) {
            heading.appendChild(links);
        }

        article.appendChild(heading);
        article.appendChild(createMetaLine(
            `${translateLabel(t, "event-date", "Event date")}: ${formatDate(item.event?.eventDate)}`
        ));

        if (item.domain?.displayName) {
            article.appendChild(createMetaLine(
                `${translateLabel(t, "event-domain", "Domain")}: ${formatDisplayLabel(item.domain.displayName)}`
            ));
        }
        if (item.host?.displayName) {
            article.appendChild(createMetaLine(
                `${translateLabel(t, "host", "Host")}: ${item.host.displayName}`
            ));
        }
        if (item.event?.address) {
            article.appendChild(createMetaLine(
                `${translateLabel(t, "event-address", "Address")}: ${item.event.address}`
            ));
        }
        if (item.participants?.length) {
            article.appendChild(createMetaLine(
                `${translateLabel(t, "participants", "Participants")}: ${item.participants.length}`
            ));
        }
        if (item.event?.description) {
            const description = document.createElement("p");
            description.className = "hint";
            description.textContent = item.event.description;
            article.appendChild(description);
        }

        list.appendChild(article);
    });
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

function formatDate(value) {
    if (!value) {
        return translateLabel(t, "unknown", "Unknown");
    }
    return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(`${value}T00:00:00`));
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
        await loadEvents();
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
    await loadEvents();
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
