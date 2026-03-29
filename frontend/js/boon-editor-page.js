import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { createPersonReferencePicker } from "/js/person-reference-picker.js";
import { boonApi, personApi, referenceApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";

await guardPage();
const user = await initializeShell();
const t = await loadTranslationsMap("boon-editor", true);

const routeParams = new URLSearchParams(window.location.search);
const boonId = routeParams.get("id");
const duplicateId = routeParams.get("duplicateId");
const personId = routeParams.get("personId") || user?.personEntityId || "";

const subtitle = document.getElementById("boon-editor-subtitle");
const form = document.getElementById("boon-form");
const status = document.getElementById("boon-editor-status");
const cancelLink = document.getElementById("boon-cancel");
const boonTypeSelect = document.getElementById("boon-type");
const debtorSelect = document.getElementById("boon-debtor");
const creditorSelect = document.getElementById("boon-creditor");
const debtorPickerMount = document.getElementById("boon-debtor-picker");
const creditorPickerMount = document.getElementById("boon-creditor-picker");
const securitySelect = document.getElementById("boon-security");

const [boonTypes, people, securityOptions] = await Promise.all([
    referenceApi.boonTypes().catch(() => []),
    referenceApi.people("", 500).catch(() => []),
    referenceApi.dataSecurity().catch(() => [])
]);

populateReferenceSelect(boonTypeSelect, boonTypes, translateLabel(t, "select-boon-type", "Select a boon type"));
populateReferenceSelect(securitySelect, securityOptions, translateLabel(t, "standard-access", "Standard access"), true);

const debtorPicker = createPersonReferencePicker({
    t,
    select: debtorSelect,
    selectedId: personId,
    defaultOptions: people,
    onChange: (value) => {
        if (!boonId && value) {
            cancelLink.href = `/person.html?id=${encodeURIComponent(value)}#boons`;
        }
    }
});
debtorPickerMount.replaceChildren(debtorPicker.container);

const creditorPicker = createPersonReferencePicker({
    t,
    select: creditorSelect,
    defaultOptions: people
});
creditorPickerMount.replaceChildren(creditorPicker.container);

if (personId) {
    debtorPicker.setSelected(personId, "");
    cancelLink.href = `/person.html?id=${encodeURIComponent(personId)}#boons`;
}

subtitle.textContent = boonId
    ? translateLabel(t, "editing-boon", "Update an existing boon.")
    : duplicateId
        ? translateLabel(t, "duplicate-boon-subtitle", "Create a new boon prefilled from an existing one.")
        : translateLabel(t, "boon-editor-subtitle", "Create or update a boon.");

if (duplicateId) {
    cancelLink.href = `/boon.html?id=${encodeURIComponent(duplicateId)}`;
}

if (boonId) {
    await loadBoon(boonId);
} else if (duplicateId) {
    await loadBoon(duplicateId, { duplicateMode: true });
}

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const payload = {
        debtorId: debtorSelect.value,
        creditorId: creditorSelect.value,
        indexId: boonTypeSelect.value,
        grantedAt: toOffsetDateTime(document.getElementById("boon-granted-at").value),
        fulfilledAt: toOffsetDateTime(document.getElementById("boon-fulfilled-at").value),
        indexDataSecurityId: emptyToNull(securitySelect.value),
        privacyInd: document.getElementById("boon-private").checked
    };

    setStatus(
        boonId
            ? translateLabel(t, "saving-boon", "Saving boon...")
            : translateLabel(t, "creating-boon", "Creating boon..."),
        false
    );

    try {
        await (boonId ? boonApi.replace(boonId, payload) : boonApi.create(payload));
        window.location.href = `/person.html?id=${encodeURIComponent(payload.debtorId)}#boons`;
    } catch (error) {
        setStatus(error.message || translateLabel(t, "boon-save-failed", "Boon save failed."), true);
    }
});

async function loadBoon(id, { duplicateMode = false } = {}) {
    setStatus(translateLabel(t, "loading", "Loading..."), false);
    try {
        const boon = await boonApi.get(id);
        const value = boon.boon || boon;
        await Promise.all([
            hydratePersonOption(debtorSelect, value.debtorId, derivePersonDisplayLabel(boon.debtor, "")),
            hydratePersonOption(creditorSelect, value.creditorId, derivePersonDisplayLabel(boon.creditor, ""))
        ]);
        boonTypeSelect.value = value.indexId || "";
        debtorPicker.setSelected(value.debtorId || personId || "", derivePersonDisplayLabel(boon.debtor, ""));
        creditorPicker.setSelected(value.creditorId || "", derivePersonDisplayLabel(boon.creditor, ""));
        document.getElementById("boon-granted-at").value = toDateValue(value.grantedAt);
        document.getElementById("boon-fulfilled-at").value = toDateValue(value.fulfilledAt);
        securitySelect.value = value.indexDataSecurityId || "";
        document.getElementById("boon-private").checked = Boolean(value.privacyInd);
        if (duplicateMode) {
            setStatus("", false);
            return;
        }
        setStatus("", false);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "boon-load-failed", "Boon could not be loaded."), true);
    }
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

function populateReferenceSelect(select, items, emptyLabel, allowEmpty = false) {
    select.replaceChildren();
    if (allowEmpty || emptyLabel) {
        select.appendChild(new Option(emptyLabel, ""));
    }
    items.forEach((item) => {
        select.appendChild(new Option(item.displayName || item.name || item.id, item.id));
    });
}

async function hydratePersonOption(select, value, fallbackLabel) {
    if (!value) {
        return;
    }

    if (fallbackLabel) {
        ensureOptionLabel(select, value, fallbackLabel);
        return;
    }

    try {
        const person = await personApi.get(value);
        ensureOptionLabel(select, value, person?.displayName);
    } catch {
        // Leave the existing label in place if the person cannot be resolved here.
    }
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

function emptyToNull(value) {
    return value == null || value === "" ? null : value;
}

function toOffsetDateTime(value) {
    return value ? `${value}T12:00:00Z` : null;
}

function toDateValue(value) {
    if (!value) {
        return "";
    }
    return String(value).slice(0, 10);
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}
