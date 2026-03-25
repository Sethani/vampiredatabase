import { initializeShell, setDocumentTitle } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { eventApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { derivePersonDisplayLabel } from "/js/labels.js";
import { formatDisplayLabel } from "/js/labels.js";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("event", true);
const params = new URLSearchParams(window.location.search);
const eventId = params.get("id");
const title = document.getElementById("event-title");
const subtitle = document.getElementById("event-subtitle");
const status = document.getElementById("event-status");
const actions = document.getElementById("event-actions");
const details = document.getElementById("event-details");
const participants = document.getElementById("event-participants");

if (!eventId) {
    setStatus(translateLabel(t, "event-id-required", "An event id is required."), true);
} else {
    await loadEvent(eventId);
}

async function loadEvent(id) {
    setStatus(translateLabel(t, "loading-event", "Loading event..."), false);
    try {
        const item = await eventApi.get(id);
        renderEvent(item.event ? item : { event: item, participants: [], domain: null, host: null });
        setStatus("", false);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "event-load-failed", "Event could not be loaded."), true);
    }
}

function renderEvent(item) {
    const event = item.event || {};
    title.textContent = event.name || translateLabel(t, "event", "Event");
    setDocumentTitle(title.textContent);
    subtitle.textContent = translateLabel(t, "event-view-subtitle", "Visible details for a single event.");

    actions.replaceChildren();
    actions.appendChild(createLink(translateLabel(t, "all-events", "All events"), "/events.html"));
    if (item.host?.id) {
        actions.appendChild(createLink(translateLabel(t, "host", "Host"), `/person.html?id=${encodeURIComponent(item.host.id)}`));
    }
    if (user.permissions?.includes("Keeper") || user.permissions?.includes("Admin")) {
        actions.appendChild(createLink(translateLabel(t, "edit-event", "Edit event"), `/event-editor.html?id=${encodeURIComponent(event.entityId)}`));
    }

    details.replaceChildren(
        createMetaLine(`${translateLabel(t, "event-date", "Event date")}: ${formatDate(event.eventDate)}`),
        createMetaLine(`${translateLabel(t, "event-domain", "Domain")}: ${formatDisplayLabel(item.domain?.displayName || translateLabel(t, "unknown", "Unknown"))}`),
        createMetaLine(`${translateLabel(t, "host", "Host")}: ${item.host?.displayName || translateLabel(t, "unknown", "Unknown")}`)
    );

    if (event.address) {
        details.appendChild(createMetaLine(`${translateLabel(t, "event-address", "Address")}: ${event.address}`));
    }
    if (event.description) {
        const paragraph = document.createElement("p");
        paragraph.className = "hint";
        paragraph.textContent = event.description;
        details.appendChild(paragraph);
    }

    participants.replaceChildren();
    if (!Array.isArray(item.participants) || item.participants.length === 0) {
        participants.appendChild(createHint(translateLabel(t, "no-participants", "No visible participants.")));
        return;
    }

    item.participants.forEach((entry) => {
        const line = document.createElement("p");
        line.className = "relation-meta";
        const link = document.createElement("a");
        const personId = entry.person?.entityId || entry.person?.id;
        link.href = personId ? `/person.html?id=${encodeURIComponent(personId)}` : "#";
        link.textContent = derivePersonDisplayLabel(entry.person || entry, translateLabel(t, "person", "Person"));
        if (!personId) {
            link.removeAttribute("href");
        }
        line.appendChild(link);
        participants.appendChild(line);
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

function createHint(text) {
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
