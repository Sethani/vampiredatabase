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

const title = document.getElementById("person-title");
const subtitle = document.getElementById("person-subtitle");
const status = document.getElementById("person-status");
const infoList = document.getElementById("person-info-list");
const tagList = document.getElementById("person-tag-list");
const actionBar = document.getElementById("person-action-bar");

const infoTypes = await referenceApi.infoTypes().catch(() => []);
const infoOrder = new Map(infoTypes.map((item, index) => [item.id, index]));
const infoLabelById = new Map(infoTypes.map((item) => [item.id, formatDisplayLabel(item.displayName)]));

renderActionButtons();

if (!personId) {
    setStatus("No person selected.", true);
    subtitle.textContent = "A person id is required.";
} else {
    await loadPerson(personId);
}

async function loadPerson(id) {
    setStatus("Loading person details...", false);
    subtitle.textContent = user.personEntityId === id ? "Your person record." : "Current visible information and relationships.";

    try {
        const person = await personApi.get(id, { query: { recursionDepth: 1 } });
        renderPerson(person);
        setStatus("", false);
    } catch (error) {
        infoList.replaceChildren(createHintParagraph("Person details could not be loaded."));
        tagList.replaceChildren(createHintParagraph("Person details could not be loaded."));
        subtitle.textContent = "Person details unavailable.";
        setStatus(error.message || "Person details could not be loaded.", true);
    }
}

function renderPerson(person) {
    const pageTitle = person.displayName || (user.personEntityId === person.id ? "My Person" : "Person");
    title.textContent = pageTitle;
    document.title = pageTitle;
    subtitle.textContent = user.personEntityId === person.id
        ? "Your person record."
        : "Current visible information and relationships.";

    renderInfos(person.infos || []);
    renderTags(person.tags || []);
}

function renderInfos(infos) {
    infoList.replaceChildren();

    if (!Array.isArray(infos) || infos.length === 0) {
        infoList.appendChild(createHintParagraph("No information is currently visible on this person."));
        return;
    }

    const sortedInfos = [...infos].sort((left, right) => {
        const leftOrder = infoOrder.has(left.indexId) ? infoOrder.get(left.indexId) : Number.MAX_SAFE_INTEGER;
        const rightOrder = infoOrder.has(right.indexId) ? infoOrder.get(right.indexId) : Number.MAX_SAFE_INTEGER;
        return leftOrder - rightOrder;
    });

    sortedInfos.forEach((info) => {
        const row = document.createElement("article");
        row.className = "detail-row";

        const label = document.createElement("div");
        label.className = "detail-label";
        label.textContent = infoLabelById.get(info.indexId) || "Info";
        row.appendChild(label);

        const value = document.createElement("div");
        value.className = "detail-value";
        value.textContent = info.value || "";
        row.appendChild(value);

        infoList.appendChild(row);
    });
}

function renderTags(tags) {
    tagList.replaceChildren();

    if (!Array.isArray(tags) || tags.length === 0) {
        tagList.appendChild(createHintParagraph("No tags are currently visible on this person."));
        return;
    }

    const list = document.createElement("ul");
    list.className = "tag-tree";
    tags.forEach((tag) => list.appendChild(renderTagNode(tag)));
    tagList.appendChild(list);
}

function renderTagNode(tag) {
    const item = document.createElement("li");
    const node = document.createElement("article");
    node.className = "tag-node";
    const hasChildren = Array.isArray(tag.children) && tag.children.length > 0;

    const line = document.createElement("div");
    line.className = "tag-line";
    line.appendChild(createTagLink(tag.indexId, tag.name));

    const target = tag.target;
    if (target?.type === "tag" && target.name) {
        line.appendChild(document.createTextNode(` ${localizedOwnershipWord()} `));
        line.appendChild(createTagLink(target.id, target.name));
    } else if (target?.type === "person" && target.id) {
        line.appendChild(document.createTextNode(": "));
        line.appendChild(createPersonLink(target.id, target.person?.displayName || "Person"));
    } else if (hasChildren) {
        line.appendChild(document.createTextNode(` ${localizedOwnershipWord()}:`));
    }

    node.appendChild(line);

    if (hasChildren) {
        const children = document.createElement("ul");
        tag.children.forEach((child) => children.appendChild(renderTagNode(child)));
        node.appendChild(children);
    }

    item.appendChild(node);
    return item;
}

function renderActionButtons() {
    actionBar.replaceChildren();

    if (user.permissions?.includes("Admin")) {
        actionBar.appendChild(createDisabledAction("Versioned Person"));
    }

    if (user.permissions?.includes("Write") || user.permissions?.includes("Admin")) {
        if (personId) {
            actionBar.appendChild(createActionLink("Edit Person", `/person-editor.html?id=${encodeURIComponent(personId)}`));
        }
        actionBar.appendChild(createActionLink("Create Person", "/person-editor.html"));
    }

    if (actionBar.children.length === 0) {
        actionBar.appendChild(createHintParagraph("No actions are available on this account."));
    }
}

function createDisabledAction(label) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "disabled-action";
    button.disabled = true;
    button.textContent = label;
    button.title = "Not implemented yet";
    return button;
}

function createActionLink(label, href) {
    const link = document.createElement("a");
    link.href = href;
    link.textContent = label;
    return link;
}

function createPersonLink(id, label) {
    const link = document.createElement("a");
    link.href = `/person.html?id=${encodeURIComponent(id)}`;
    link.textContent = label;
    return link;
}

function createTagLink(indexId, label) {
    const link = document.createElement("a");
    link.href = `/?tagIndexId=${encodeURIComponent(indexId)}`;
    link.textContent = formatDisplayLabel(label || "");
    return link;
}

function createHintParagraph(message) {
    const paragraph = document.createElement("p");
    paragraph.className = "hint";
    paragraph.textContent = message;
    return paragraph;
}

function localizedOwnershipWord() {
    const languageId = String(user?.languageId || "EN").toUpperCase();
    return languageId === "NL" ? "van" : "of";
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}
