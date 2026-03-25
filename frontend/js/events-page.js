import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { eventApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { formatDisplayLabel } from "/js/labels.js";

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

renderActions();
await loadEvents();

async function loadEvents() {
    setStatus(translateLabel(t, "loading", "Loading..."), false);

    try {
        const events = await eventApi.list();
        renderEvents(Array.isArray(events) ? events : []);
        setStatus("", false);
    } catch (error) {
        renderEvents([]);
        subtitle.textContent = translateLabel(t, "events-load-failed", "Events could not be loaded.");
        setStatus(error.message || translateLabel(t, "events-load-failed", "Events could not be loaded."), true);
    }
}

function renderActions() {
    actions.replaceChildren();
    if (user.permissions?.includes("Keeper") || user.permissions?.includes("Admin")) {
        const createLink = document.createElement("a");
        createLink.href = user.personEntityId
            ? `/event-editor.html?personId=${encodeURIComponent(user.personEntityId)}`
            : "/event-editor.html";
        createLink.textContent = translateLabel(t, "create-event", "Create event");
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
