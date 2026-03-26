import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { DEFAULT_BOON_SORT, boonSortOptions, sortBoons } from "/js/boon-sorting.js";
import { boonApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { derivePersonDisplayLabel, formatDisplayLabel } from "/js/labels.js";

const STORAGE_KEY = "vd.boons.sort.v1";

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
let currentSort = readStoredSort();

renderSortOptions();
sortSelect?.addEventListener("change", async () => {
    currentSort = sortSelect.value || DEFAULT_BOON_SORT;
    writeStoredSort(currentSort);
    await loadBoons();
});

renderActions();
await loadBoons();

async function loadBoons() {
    setStatus(translateLabel(t, "loading", "Loading..."), false);

    try {
        const boons = await boonApi.list();
        renderBoons(sortBoons(Array.isArray(boons) ? boons : [], currentSort));
        setStatus("", false);
    } catch (error) {
        renderBoons([]);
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
