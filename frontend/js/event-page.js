import { initializeShell, setDocumentTitle } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { eventApi, noteApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { derivePersonDisplayLabel } from "/js/labels.js";
import { formatDisplayLabel } from "/js/labels.js";
import { decorateControlWithIcon } from "/js/ui/icons.js";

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
const notes = document.getElementById("event-notes");

if (!eventId) {
    setStatus(translateLabel(t, "event-id-required", "An event id is required."), true);
} else {
    await loadEvent(eventId);
}

async function loadEvent(id) {
    setStatus(translateLabel(t, "loading-event", "Loading event..."), false);
    try {
        const [item, currentNotes] = await Promise.all([
            eventApi.get(id),
            noteApi.listByTarget("event", id).catch(() => [])
        ]);
        renderEvent(item.event ? item : { event: item, participants: [], domain: null, host: null });
        renderNotes(Array.isArray(currentNotes) ? currentNotes : []);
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
        actions.appendChild(createLink(
            translateLabel(t, "edit-event", "Edit event"),
            `/event-editor.html?id=${encodeURIComponent(event.entityId)}`,
            "edit"
        ));
        actions.appendChild(createLink(
            translateLabel(t, "duplicate-event", "Duplicate event"),
            `/event-editor.html?duplicateId=${encodeURIComponent(event.entityId)}`,
            "duplicate"
        ));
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
        const card = document.createElement("article");
        card.className = "relation-card stack relation-card-compact";

        const link = document.createElement("a");
        const personId = entry.person?.entityId || entry.person?.id;
        link.href = personId ? `/person.html?id=${encodeURIComponent(personId)}` : "#";
        link.textContent = derivePersonDisplayLabel(entry.person || entry, translateLabel(t, "person", "Person"));
        if (!personId) {
            link.removeAttribute("href");
        }
        card.appendChild(link);
        card.appendChild(createMetaLine(
            entry.participant?.hospitalityGranted
                ? translateLabel(t, "hospitality-granted", "Hospitality granted")
                : translateLabel(t, "hospitality-denied", "Hospitality denied")
        ));
        if (entry.participant?.hospitalityComment) {
            card.appendChild(createMetaLine(
                `${translateLabel(t, "hospitality-comment", "Hospitality comment")}: ${entry.participant.hospitalityComment}`
            ));
        }
        participants.appendChild(card);
    });
}

function renderNotes(eventNotes) {
    notes.replaceChildren();
    if (!Array.isArray(eventNotes) || eventNotes.length === 0) {
        notes.appendChild(createHint(translateLabel(t, "no-notes-on-event", "No notes on this event.")));
    } else {
        eventNotes.forEach((note) => {
            notes.appendChild(createEventNoteCard(note));
        });
    }

    if (canWriteEventNotes()) {
        notes.appendChild(createEventNoteEditor());
    }
}

function createEventNoteCard(note) {
    const block = document.createElement("article");
    block.className = "note-card stack";
    const locked = isPrivacyPiercedNote(note);

    const visibility = document.createElement("span");
    visibility.className = `note-privacy-badge${note.privacyInd ? " is-private" : ""}`;
    visibility.textContent = note.privacyInd
        ? translateLabel(t, "private-note", "Private")
        : translateLabel(t, "public-note", "Public");
    block.appendChild(visibility);

    const body = document.createElement("p");
    body.textContent = note.value || "";
    block.appendChild(body);
    appendNoteOwnerHint(block, note, "note-owner", "Private note of");

    if (!canWriteEventNotes() || locked) {
        return block;
    }

    const actionsBar = document.createElement("div");
    actionsBar.className = "toolbar";

    const editButton = document.createElement("button");
    editButton.type = "button";
    editButton.className = "quiet-button";
    editButton.textContent = translateLabel(t, "edit-note", "Edit note");
    editButton.addEventListener("click", () => {
        block.replaceWith(createEventNoteEditor(note));
    });
    actionsBar.appendChild(editButton);

    const deleteButton = document.createElement("button");
    deleteButton.type = "button";
    deleteButton.className = "quiet-button";
    deleteButton.textContent = translateLabel(t, "delete-note", "Delete note");
    deleteButton.addEventListener("click", async () => {
        try {
            await noteApi.remove(note.id);
            await loadEvent(eventId);
        } catch (error) {
            window.alert(error.message || translateLabel(t, "note-save-failed", "Note could not be saved."));
        }
    });
    actionsBar.append(editButton, deleteButton);
    block.appendChild(actionsBar);

    return block;
}

function createEventNoteEditor(existingNote = null) {
    const wrapper = document.createElement("form");
    wrapper.className = "note-card stack";

    const heading = document.createElement("strong");
    heading.textContent = existingNote
        ? translateLabel(t, "edit-note", "Edit note")
        : translateLabel(t, "add-note", "Add note");
    wrapper.appendChild(heading);

    const textarea = document.createElement("textarea");
    textarea.rows = 4;
    textarea.placeholder = translateLabel(t, "event-note-placeholder", "Write a note for this event.");
    textarea.value = existingNote?.value || "";
    wrapper.appendChild(textarea);

    const privacyLabel = document.createElement("label");
    privacyLabel.className = "editor-checkbox";
    const privacyCheckbox = document.createElement("input");
    privacyCheckbox.type = "checkbox";
    privacyCheckbox.checked = Boolean(existingNote?.privacyInd);
    const privacyText = document.createElement("span");
    privacyText.textContent = translateLabel(t, "private-to-creator", "Private to creator");
    privacyLabel.append(privacyCheckbox, privacyText);
    wrapper.appendChild(privacyLabel);

    const actionsBar = document.createElement("div");
    actionsBar.className = "toolbar";

    const saveButton = document.createElement("button");
    saveButton.type = "submit";
    saveButton.textContent = translateLabel(t, "save-note", "Save note");
    actionsBar.appendChild(saveButton);

    if (existingNote) {
        const cancelButton = document.createElement("button");
        cancelButton.type = "button";
        cancelButton.className = "quiet-button";
        cancelButton.textContent = translateLabel(t, "cancel", "Cancel");
        cancelButton.addEventListener("click", () => {
            void loadEvent(eventId);
        });
        actionsBar.appendChild(cancelButton);
    }

    const noteStatus = document.createElement("p");
    noteStatus.className = "status";
    wrapper.append(actionsBar, noteStatus);

    wrapper.addEventListener("submit", async (submitEvent) => {
        submitEvent.preventDefault();
        const value = textarea.value.trim();
        if (!value) {
            noteStatus.textContent = translateLabel(t, "note-value-required", "A note value is required.");
            noteStatus.classList.add("error");
            return;
        }

        noteStatus.textContent = translateLabel(t, "saving-note", "Saving note...");
        noteStatus.classList.remove("error");

        try {
            const payload = {
                itemType: "event",
                itemId: eventId,
                value,
                indexDataSecurityId: null,
                privacyInd: privacyCheckbox.checked
            };
            if (existingNote?.id) {
                await noteApi.replace(existingNote.id, payload);
            } else {
                await noteApi.create(payload);
            }
            await loadEvent(eventId);
        } catch (error) {
            noteStatus.textContent = error.message || translateLabel(t, "note-save-failed", "Note could not be saved.");
            noteStatus.classList.add("error");
        }
    });

    return wrapper;
}

function createLink(label, href, iconName = "") {
    const link = document.createElement("a");
    link.href = href;
    if (iconName) {
        return decorateControlWithIcon(link, iconName, label);
    }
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

function canWriteEventNotes() {
    return user.permissions?.includes("Keeper") || user.permissions?.includes("Admin");
}

function isPrivacyPiercedNote(note) {
    return Boolean(note?.privacyInd && note?.lastEdit?.userId && note.lastEdit.userId !== user?.id);
}

function appendNoteOwnerHint(container, note, translationKey, fallbackLabel) {
    if (!isPrivacyPiercedNote(note)) {
        return;
    }
    container.appendChild(
        createMetaLine(
            `${translateLabel(t, translationKey, fallbackLabel)}: ${note.lastEdit.displayName || note.lastEdit.username || translateLabel(t, "unknown", "Unknown")}`
        )
    );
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
