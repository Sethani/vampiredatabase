import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { saveUserPreferences } from "/js/theme.js";
import { meApi, referenceApi, userApi } from "/js/resources.js";
import { formatDisplayLabel } from "/js/labels.js";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("me", true);
const themeForm = document.getElementById("theme-form");
const themeSelect = document.getElementById("theme-select");
const languageSelect = document.getElementById("language-select");
const themeStatus = document.getElementById("theme-status");
const mePersonForm = document.getElementById("me-person-form");
const mePersonStatus = document.getElementById("me-person-status");

let profile = null;
let person = null;
let languages = [];
let infoTypes = [];

await loadProfile();

themeForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (!profile) {
        return;
    }

    setThemeStatus(translateLabel(t, "saving-preferences", "Saving preferences..."));
    try {
        profile = await saveUserPreferences(profile, {
            languageId: languageSelect.value,
            stylesheet: themeSelect.value
        });
        if (user) {
            user.languageId = profile.languageId;
            user.stylesheet = profile.stylesheet;
        }
        renderPreferences();
        setThemeStatus(translateLabel(t, "preferences-saved", "Preferences saved."));
    } catch (error) {
        setThemeStatus(error.message || translateLabel(t, "preferences-save-failed", "Saving preferences failed."), true);
    }
});

mePersonForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (!person) {
        return;
    }

    setPersonStatus(translateLabel(t, "saving-my-information", "Saving my information..."));
    try {
        const payload = {
            indexDataSecurityId: person.indexDataSecurityId ?? null,
            privacyInd: Boolean(person.privacyInd),
            infos: (person.infos || []).map((info) => ({
                id: info.id,
                indexId: info.indexId,
                value: mePersonForm.querySelector(`[name="info-${info.id}"]`)?.value ?? info.value,
                indexDataSecurityId: info.indexDataSecurityId ?? null,
                privacyInd: Boolean(info.privacyInd)
            })),
            tags: []
        };
        person = await meApi.replacePerson(payload);
        renderPersonForm();
        setPersonStatus(translateLabel(t, "my-information-saved", "My information saved."));
    } catch (error) {
        setPersonStatus(error.message || translateLabel(t, "my-information-save-failed", "My information could not be saved."), true);
    }
});

async function loadProfile() {
    try {
        const [loadedProfile, languageOptions, loadedInfoTypes] = await Promise.all([
            userApi.get(user.id),
            referenceApi.languages().catch(() => []),
            referenceApi.infoTypes().catch(() => [])
        ]);
        profile = loadedProfile;
        languages = languageOptions;
        infoTypes = loadedInfoTypes;
        renderPreferences();
        await loadPerson();
        setThemeStatus("");
    } catch (error) {
        setThemeStatus(error.message || translateLabel(t, "profile-load-failed", "Failed to load profile."), true);
    }
}

async function loadPerson() {
    if (!user.personEntityId) {
        renderNoPersonState();
        return;
    }

    try {
        person = await meApi.person();
        renderPersonForm();
        setPersonStatus("");
    } catch (error) {
        renderNoPersonState(error.message || translateLabel(t, "my-information-load-failed", "My information could not be loaded."));
    }
}

function renderPreferences() {
    renderLanguageOptions();
    themeSelect.value = String(profile.stylesheet || "").trim().toLowerCase() === "warm"
        ? "warm"
        : "business";
    languageSelect.value = profile.languageId || "EN";
}

function renderLanguageOptions() {
    languageSelect.replaceChildren();
    for (const language of languages) {
        const option = document.createElement("option");
        option.value = language.id;
        option.textContent = language.displayName;
        languageSelect.appendChild(option);
    }
}

function renderPersonForm() {
    mePersonForm.replaceChildren();
    if (!person?.infos?.length) {
        renderNoPersonState(translateLabel(t, "no-editable-information", "No editable information is currently linked to your account."));
        return;
    }

    const infoLabelById = new Map(infoTypes.map((item) => [item.id, formatDisplayLabel(item.displayName)]));
    person.infos.forEach((info) => {
        const label = document.createElement("label");
        const text = document.createElement("span");
        text.textContent = infoLabelById.get(info.indexId) || translateLabel(t, "information", "Information");
        const input = document.createElement("input");
        input.type = "text";
        input.name = `info-${info.id}`;
        input.value = info.value || "";
        label.append(text, input);
        mePersonForm.appendChild(label);
    });

    const toolbar = document.createElement("div");
    toolbar.className = "toolbar";
    const button = document.createElement("button");
    button.type = "submit";
    button.textContent = translateLabel(t, "save-my-information", "Save my information");
    toolbar.appendChild(button);
    mePersonForm.appendChild(toolbar);
}

function renderNoPersonState(message = null) {
    mePersonForm.replaceChildren();
    const hint = document.createElement("p");
    hint.className = "hint";
    hint.textContent = message || translateLabel(t, "no-linked-person", "No linked person is available for self-editing.");
    mePersonForm.appendChild(hint);
}

function setThemeStatus(message, isError = false) {
    themeStatus.textContent = message;
    themeStatus.classList.toggle("error", Boolean(isError));
}

function setPersonStatus(message, isError = false) {
    mePersonStatus.textContent = message;
    mePersonStatus.classList.toggle("error", Boolean(isError));
}
