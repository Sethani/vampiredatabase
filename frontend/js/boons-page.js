import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { boonApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { formatDisplayLabel } from "/js/labels.js";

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

renderActions();
await loadBoons();

async function loadBoons() {
    setStatus(translateLabel(t, "loading", "Loading..."), false);

    try {
        const boons = await boonApi.list();
        renderBoons(Array.isArray(boons) ? boons : []);
        setStatus("", false);
    } catch (error) {
        renderBoons([]);
        subtitle.textContent = translateLabel(t, "boons-load-failed", "Boons could not be loaded.");
        setStatus(error.message || translateLabel(t, "boons-load-failed", "Boons could not be loaded."), true);
    }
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

function derivePersonDisplayLabel(person, fallback = "Person") {
    if (!person) {
        return fallback;
    }
    if (person.displayName && String(person.displayName).trim()) {
        return person.displayName;
    }

    const infos = Array.isArray(person.infos) ? person.infos : [];
    const values = infos
        .filter((info) => Boolean(info?.indexInfo?.baseInfo) && (info?.value || info?.info?.value))
        .sort((left, right) => (left?.indexInfo?.viewOrder ?? Number.MAX_SAFE_INTEGER) - (right?.indexInfo?.viewOrder ?? Number.MAX_SAFE_INTEGER))
        .map((info) => String(info?.value || info?.info?.value || "").trim())
        .filter(Boolean);

    return values.length ? values.join(" ") : fallback;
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
