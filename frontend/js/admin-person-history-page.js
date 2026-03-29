import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { adminApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { createIconLink, setIconOnlyControl } from "/js/ui/icons.js";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("person-history", true);
const params = new URLSearchParams(window.location.search);
const personId = params.get("id");
const at = params.get("at");

const actions = document.getElementById("person-history-actions");
const status = document.getElementById("person-history-status");
const meta = document.getElementById("person-history-meta");
const infos = document.getElementById("person-history-infos");
const tags = document.getElementById("person-history-tags");

if (!personId) {
    setStatus(translateLabel(t, "person-id-required", "A person id is required."), true);
} else {
    await loadHistory();
}

async function loadHistory() {
    setStatus(translateLabel(t, "loading-person-history", "Loading person history..."), false);
    try {
        const person = await adminApi.personHistory(personId, { query: { at } });
        renderPerson(person);
        setStatus("", false);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "person-history-load-failed", "Person history could not be loaded."), true);
    }
}

function renderPerson(person) {
    actions.replaceChildren();
    actions.appendChild(createIconLink(`/person.html?id=${encodeURIComponent(person.id)}`, "person", translateLabel(t, "current-person", "Current person")));

    if (!person.isFirst && person.lastEdit?.editedAt) {
        const olderAt = new Date(person.lastEdit.editedAt).getTime() - 1;
        actions.appendChild(createIconLink(
            `/admin-person-history.html?id=${encodeURIComponent(person.id)}&at=${encodeURIComponent(new Date(olderAt).toISOString())}`,
            "back",
            translateLabel(t, "older-revision", "Older revision")
        ));
    }

    if (person.nextEdit?.editedAt) {
        actions.appendChild(createIconLink(
            `/admin-person-history.html?id=${encodeURIComponent(person.id)}&at=${encodeURIComponent(person.nextEdit.editedAt)}`,
            "forward",
            translateLabel(t, "newer-revision", "Newer revision")
        ));
    }

    if (person.lastEdit?.editedAt) {
        const rollback = document.createElement("button");
        rollback.type = "button";
        setIconOnlyControl(rollback, "rollback", translateLabel(t, "rollback-to-this-revision", "Rollback to this revision"));
        rollback.addEventListener("click", async () => {
            setStatus(translateLabel(t, "rolling-back-person", "Rolling back person..."), false);
            try {
                await adminApi.rollbackPerson(person.id, person.lastEdit.editedAt);
                setStatus(translateLabel(t, "person-rollback-complete", "Person rollback complete."), false);
            } catch (error) {
                setStatus(error.message || translateLabel(t, "person-rollback-failed", "Person rollback failed."), true);
            }
        });
        actions.appendChild(rollback);
    }

    meta.replaceChildren(
        createMetaLine(`${translateLabel(t, "edited-at", "Edited at")}: ${formatDateTime(person.lastEdit?.editedAt)}`),
        createMetaLine(`${translateLabel(t, "edited-by", "Edited by")}: ${person.lastEdit?.displayName || person.lastEdit?.username || translateLabel(t, "unknown", "Unknown")}`)
    );

    infos.replaceChildren();
    (person.infos || []).forEach((info) => {
        const line = document.createElement("p");
        line.className = "relation-meta";
        line.textContent = `${info.value || ""}${info.wasEditedInLastRevision ? ` ${translateLabel(t, "recent-change-flag", "(changed)")}` : ""}`;
        infos.appendChild(line);
    });
    if (!infos.children.length) {
        infos.appendChild(createHint(translateLabel(t, "no-information-visible", "No information is visible in this revision.")));
    }

    tags.replaceChildren();
    const list = document.createElement("ul");
    list.className = "tag-tree";
    (person.tags || []).forEach((tag) => list.appendChild(renderTag(tag)));
    if (list.children.length === 0) {
        tags.appendChild(createHint(translateLabel(t, "no-tags-visible", "No tags are visible in this revision.")));
    } else {
        tags.appendChild(list);
    }
}

function renderTag(tag) {
    const item = document.createElement("li");
    const line = document.createElement("div");
    line.className = "tag-line";
    line.textContent = `${tag.name || translateLabel(t, "tag", "Tag")}${tag.wasEditedInLastRevision ? ` ${translateLabel(t, "recent-change-flag", "(changed)")}` : ""}`;
    item.appendChild(line);

    if (Array.isArray(tag.children) && tag.children.length > 0) {
        const children = document.createElement("ul");
        tag.children.forEach((child) => children.appendChild(renderTag(child)));
        item.appendChild(children);
    }
    return item;
}

function createMetaLine(text) {
    const paragraph = document.createElement("p");
    paragraph.className = "relation-meta";
    paragraph.textContent = text;
    return paragraph;
}

function createHint(text) {
    const paragraph = document.createElement("p");
    paragraph.className = "hint";
    paragraph.textContent = text;
    return paragraph;
}

function formatDateTime(value) {
    if (!value) {
        return translateLabel(t, "unknown", "Unknown");
    }
    return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}
