import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { createPersonReferencePicker } from "/js/person-reference-picker.js";
import { eventApi, personApi, referenceApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { decorateControlWithIcon, setIconOnlyControl } from "/js/ui/icons.js";

await guardPage();
const user = await initializeShell();
const t = await loadTranslationsMap("event-editor", true);

const routeParams = new URLSearchParams(window.location.search);
let currentEventId = routeParams.get("id");
const duplicateId = routeParams.get("duplicateId");
const personId = routeParams.get("personId") || user?.personEntityId || "";

const subtitle = document.getElementById("event-editor-subtitle");
const form = document.getElementById("event-form");
const status = document.getElementById("event-editor-status");
const cancelLink = document.getElementById("event-cancel");
const templateSelect = document.getElementById("event-template-select");
const domainSelect = document.getElementById("event-domain");
const hostSelect = document.getElementById("event-host");
const hostPickerMount = document.getElementById("event-host-picker");
const securitySelect = document.getElementById("event-security");
const guestSelect = document.getElementById("event-guest-select");
const guestPickerMount = document.getElementById("event-guest-picker");
const guestList = document.getElementById("event-guest-list");
const addDomainGuestsButton = document.getElementById("event-add-domain-guests");
const selectedGuests = new Map();

const [templates, domains, people, securityOptions] = await Promise.all([
    referenceApi.eventTemplates().catch(() => []),
    referenceApi.domainTags().catch(() => []),
    referenceApi.people("", 500).catch(() => []),
    referenceApi.dataSecurity().catch(() => [])
]);

populateReferenceSelect(templateSelect, templates, translateLabel(t, "no-template", "No template"));
populateReferenceSelect(domainSelect, domains, translateLabel(t, "event-domain-placeholder", "Select domain"), true);
populateReferenceSelect(securitySelect, securityOptions, translateLabel(t, "standard-access", "Standard access"), true);

const hostPicker = createPersonReferencePicker({
    t,
    select: hostSelect,
    selectedId: personId,
    defaultOptions: people,
    onChange: (value) => {
        if (!currentEventId && value) {
            cancelLink.href = `/person.html?id=${encodeURIComponent(value)}#events`;
        }
    }
});
hostPickerMount.replaceChildren(hostPicker.container);

const guestPicker = createPersonReferencePicker({
    t,
    select: guestSelect,
    defaultOptions: people
});
guestPickerMount.replaceChildren(guestPicker.container);

if (personId) {
    hostPicker.setSelected(personId, "");
    cancelLink.href = "/events.html";
}

updateSubtitle();
renderGuests();
decorateControlWithIcon(document.getElementById("apply-template-button"), "apply", translateLabel(t, "apply-template", "Apply template"));
setIconOnlyControl(document.getElementById("event-add-guest"), "add", translateLabel(t, "add-guest", "Add guest"));
setIconOnlyControl(addDomainGuestsButton, "guest", translateLabel(t, "add-domain-guests", "Add domain guests"));

document.getElementById("apply-template-button").addEventListener("click", () => {
    const selected = templates.find((item) => item.id === templateSelect.value);
    if (!selected) {
        return;
    }
    document.getElementById("event-name").value = selected.displayName || "";
});

document.getElementById("event-add-guest").addEventListener("click", () => {
    const selectedGuestId = guestSelect.value;
    if (!selectedGuestId) {
        return;
    }
    const person = people.find((item) => item.id === selectedGuestId)
        || { id: selectedGuestId, displayName: guestSelect.selectedOptions[0]?.textContent || selectedGuestId };
    selectedGuests.set(person.id, {
        label: person.displayName || person.name || person.id,
        hospitalityGranted: true,
        hospitalityComment: ""
    });
    guestPicker.setSelected("", "");
    renderGuests();
});

addDomainGuestsButton.addEventListener("click", async () => {
    const domainId = emptyToNull(domainSelect.value);
    if (!domainId) {
        setStatus(
            translateLabel(t, "event-domain-required-for-guests", "Select a domain before adding domain guests."),
            true
        );
        return;
    }

    try {
        const targetEventId = await saveEvent({ redirectAfterSave: false });
        setStatus(translateLabel(t, "adding-domain-guests", "Adding domain guests..."), false);
        const participants = await eventApi.addParticipantsFromDomain(targetEventId, domainId);
        await syncGuestsFromParticipants(participants || []);
        setStatus(translateLabel(t, "domain-guests-added", "Domain guests added."), false);
    } catch (error) {
        setStatus(
            error.message || translateLabel(t, "domain-guests-add-failed", "Domain guests could not be added."),
            true
        );
    }
});

if (duplicateId) {
    cancelLink.href = "/events.html";
}

if (currentEventId) {
    await loadEvent(currentEventId);
} else if (duplicateId) {
    await loadEvent(duplicateId, { duplicateMode: true });
}

form.addEventListener("submit", async (event) => {
    event.preventDefault();

    try {
        const payload = buildPayload();
        await saveEvent({ redirectAfterSave: true });
        window.location.href = "/events.html";
    } catch (error) {
        setStatus(error.message || translateLabel(t, "event-save-failed", "Event save failed."), true);
    }
});

async function loadEvent(id, { duplicateMode = false } = {}) {
    setStatus(translateLabel(t, "loading", "Loading..."), false);
    try {
        const event = await eventApi.get(id);
        const value = event.event || event;
        await hydratePersonOption(hostSelect, value.hostId, event.host?.displayName);
        document.getElementById("event-name").value = value.name || "";
        document.getElementById("event-address").value = value.address || "";
        document.getElementById("event-date").value = value.eventDate || "";
        domainSelect.value = value.domainId || "";
        hostPicker.setSelected(value.hostId || personId || "", event.host?.displayName || "");
        document.getElementById("event-description").value = value.description || "";
        document.getElementById("event-url-en").value = value.urlEn || "";
        document.getElementById("event-url-nl").value = value.urlNl || "";
        document.getElementById("event-url-de").value = value.urlDe || "";
        securitySelect.value = value.indexDataSecurityId || "";
        document.getElementById("event-private").checked = Boolean(value.privacyInd);
        await syncGuestsFromParticipants(event.participants || []);
        guestPicker.setSelected("", "");
        if (duplicateMode) {
            currentEventId = null;
            routeParams.delete("id");
            window.history.replaceState({}, "", `${window.location.pathname}?${routeParams.toString()}`);
            updateSubtitle();
        }
        setStatus("", false);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "event-load-failed", "Event could not be loaded."), true);
    }
}

async function saveEvent({ redirectAfterSave }) {
    const payload = buildPayload();
    if (!payload.name || !payload.eventDate || !payload.hostId) {
        form.reportValidity();
        throw new Error(translateLabel(t, "event-save-failed", "Event save failed."));
    }

    setStatus(
        currentEventId
            ? translateLabel(t, "saving-event", "Saving event...")
            : translateLabel(t, "creating-event", "Creating event..."),
        false
    );

    const saved = currentEventId
        ? await eventApi.replace(currentEventId, payload)
        : await eventApi.create(payload);
    const targetId = saved?.event?.entityId || saved?.entityId || currentEventId;
    await eventApi.replaceParticipants(targetId, { participants: serializeSelectedGuests() });

    if (!currentEventId && targetId) {
        currentEventId = targetId;
        routeParams.set("id", currentEventId);
        window.history.replaceState({}, "", `${window.location.pathname}?${routeParams.toString()}`);
        updateSubtitle();
    }

    if (!redirectAfterSave) {
        setStatus(translateLabel(t, "event-saved", "Event saved."), false);
    }

    return targetId;
}

function buildPayload() {
    return {
        name: document.getElementById("event-name").value.trim(),
        address: emptyToNull(document.getElementById("event-address").value),
        eventDate: document.getElementById("event-date").value,
        domainId: emptyToNull(domainSelect.value),
        hostId: hostSelect.value,
        description: emptyToNull(document.getElementById("event-description").value),
        urlEn: emptyToNull(document.getElementById("event-url-en").value),
        urlNl: emptyToNull(document.getElementById("event-url-nl").value),
        urlDe: emptyToNull(document.getElementById("event-url-de").value),
        indexDataSecurityId: emptyToNull(securitySelect.value),
        privacyInd: document.getElementById("event-private").checked
    };
}

async function syncGuestsFromParticipants(participants) {
    selectedGuests.clear();
    await Promise.all((participants || []).map(async (entry) => {
        const person = entry.person;
        const participantId = person?.entityId || person?.id || entry.participant?.participantEntityId;
        if (participantId) {
            const personLabel = await resolvePersonLabel(participantId, person?.displayName);
            selectedGuests.set(participantId, {
                label: personLabel,
                hospitalityGranted: Boolean(entry.participant?.hospitalityGranted),
                hospitalityComment: entry.participant?.hospitalityComment || ""
            });
        }
    }));
    renderGuests();
}

function serializeSelectedGuests() {
    return [...selectedGuests.entries()].map(([participantId, guest]) => ({
        participantId,
        hospitalityGranted: Boolean(guest.hospitalityGranted),
        hospitalityComment: emptyToNull((guest.hospitalityComment || "").trim())
    }));
}

function populateReferenceSelect(select, items, emptyLabel, allowEmpty = false) {
    select.replaceChildren();
    if (allowEmpty || emptyLabel) {
        select.appendChild(new Option(emptyLabel, ""));
    }
    items.forEach((item) => {
        select.appendChild(new Option(item.displayName || item.name || item.id, item.id));
    });
}

function ensureOptionLabel(select, value, label) {
    if (!value || !label) {
        return;
    }

    const option = [...select.options].find((item) => item.value === value);
    if (option) {
        option.textContent = label;
        return;
    }

    select.appendChild(new Option(label, value));
}

async function hydratePersonOption(select, value, fallbackLabel) {
    const label = await resolvePersonLabel(value, fallbackLabel);
    ensureOptionLabel(select, value, label);
}

async function resolvePersonLabel(value, fallbackLabel) {
    if (!value) {
        return "";
    }
    if (fallbackLabel) {
        return fallbackLabel;
    }

    try {
        const person = await personApi.get(value);
        return person?.displayName || translateLabel(t, "person", "Person");
    } catch {
        return translateLabel(t, "person", "Person");
    }
}

function renderGuests() {
    guestList.replaceChildren();
    if (!selectedGuests.size) {
        const hint = document.createElement("p");
        hint.className = "hint";
        hint.textContent = translateLabel(t, "no-guests", "No guests selected.");
        guestList.appendChild(hint);
        return;
    }

    [...selectedGuests.entries()].forEach(([id, guest]) => {
        const card = document.createElement("article");
        card.className = "relation-card stack";

        const header = document.createElement("div");
        header.className = "relation-card-head";

        const text = document.createElement("h3");
        text.textContent = guest.label;
        header.appendChild(text);

        const removeButton = document.createElement("button");
        removeButton.type = "button";
        removeButton.className = "quiet-button";
        setIconOnlyControl(removeButton, "remove", translateLabel(t, "remove-guest", "Remove"));
        removeButton.addEventListener("click", () => {
            selectedGuests.delete(id);
            renderGuests();
        });
        header.appendChild(removeButton);
        card.appendChild(header);

        const grantedLabel = document.createElement("label");
        grantedLabel.className = "editor-checkbox";
        const grantedCheckbox = document.createElement("input");
        grantedCheckbox.type = "checkbox";
        grantedCheckbox.checked = Boolean(guest.hospitalityGranted);
        grantedCheckbox.addEventListener("change", () => {
            const current = selectedGuests.get(id);
            if (current) {
                current.hospitalityGranted = grantedCheckbox.checked;
            }
        });
        const grantedText = document.createElement("span");
        grantedText.textContent = translateLabel(t, "hospitality-granted-label", "Hospitality granted");
        grantedLabel.append(grantedCheckbox, grantedText);
        card.appendChild(grantedLabel);

        const commentLabel = document.createElement("label");
        const commentText = document.createElement("span");
        commentText.textContent = translateLabel(t, "hospitality-comment", "Hospitality comment");
        const commentField = document.createElement("textarea");
        commentField.rows = 3;
        commentField.placeholder = translateLabel(
            t,
            "hospitality-comment-placeholder",
            "Paste the hospitality message here."
        );
        commentField.value = guest.hospitalityComment || "";
        commentField.addEventListener("input", () => {
            const current = selectedGuests.get(id);
            if (current) {
                current.hospitalityComment = commentField.value;
            }
        });
        commentLabel.append(commentText, commentField);
        card.appendChild(commentLabel);

        guestList.appendChild(card);
    });
}

function updateSubtitle() {
    subtitle.textContent = currentEventId
        ? translateLabel(t, "editing-event", "Update an existing event.")
        : duplicateId
            ? translateLabel(t, "duplicate-event-subtitle", "Create a new event prefilled from an existing one.")
        : translateLabel(t, "event-editor-subtitle", "Create or update an event.");
}

function emptyToNull(value) {
    return value == null || value === "" ? null : value;
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}
