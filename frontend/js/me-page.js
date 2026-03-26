import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { saveUserPreferences } from "/js/theme.js";
import { meApi, referenceApi, userApi } from "/js/resources.js";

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
const meUserForm = document.getElementById("me-user-form");
const meUserStatus = document.getElementById("me-user-status");
const personDisplayNameInput = document.getElementById("me-person-display-name");
const displayNameInput = document.getElementById("me-display-name");
const emailInput = document.getElementById("me-email");
const oldPasswordInput = document.getElementById("me-old-password");
const newPasswordInput = document.getElementById("me-new-password");
const rightsInput = document.getElementById("me-rights");
const dataSecurityLabel = document.getElementById("me-data-security-label");
const dataSecurityInput = document.getElementById("me-data-security");

let profile = null;
let person = null;
let languages = [];
let dataSecurityOptions = [];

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

meUserForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (!profile) {
        return;
    }

    setUserStatus(translateLabel(t, "saving-profile", "Saving profile..."));
    try {
        profile = await userApi.replace(profile.id, {
            username: profile.username,
            oldPassword: normalizeOptionalField(oldPasswordInput.value),
            password: normalizeOptionalField(newPasswordInput.value),
            displayName: normalizeOptionalField(displayNameInput.value),
            email: normalizeOptionalField(emailInput.value),
            languageId: profile.languageId,
            escapeWebsite: profile.escapeWebsite,
            stylesheet: profile.stylesheet
        });
        if (user) {
            user.displayName = profile.displayName;
        }
        oldPasswordInput.value = "";
        newPasswordInput.value = "";
        renderUserForm();
        setUserStatus(translateLabel(t, "profile-saved", "Profile saved."));
    } catch (error) {
        setUserStatus(error.message || translateLabel(t, "profile-save-failed", "Profile could not be saved."), true);
    }
});

async function loadProfile() {
    try {
        const [loadedProfile, languageOptions, loadedSecurityOptions] = await Promise.all([
            userApi.get(user.id),
            referenceApi.languages().catch(() => []),
            meApi.dataSecurity().catch(() => [])
        ]);
        profile = loadedProfile;
        languages = languageOptions;
        dataSecurityOptions = loadedSecurityOptions;
        renderPreferences();
        await loadPerson();
        setThemeStatus("");
    } catch (error) {
        setThemeStatus(error.message || translateLabel(t, "profile-load-failed", "Failed to load profile."), true);
    }
}

async function loadPerson() {
    if (!user.personEntityId) {
        person = null;
        renderUserForm();
        return;
    }

    try {
        person = await meApi.person();
        renderUserForm();
        setUserStatus("");
    } catch (error) {
        person = null;
        renderUserForm();
        setUserStatus(error.message || translateLabel(t, "linked-person-load-failed", "Linked person could not be loaded."), true);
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

function renderUserForm() {
    personDisplayNameInput.value = person?.displayName || "";
    displayNameInput.value = profile?.displayName || "";
    emailInput.value = profile?.email || "";
    rightsInput.value = formatRights(profile?.id === user.id ? user.permissions : []);

    if (dataSecurityOptions.length > 0) {
        dataSecurityLabel.hidden = false;
        dataSecurityInput.value = dataSecurityOptions
            .map((option) => option.displayName || option.name || option.id)
            .join(", ");
    } else {
        dataSecurityLabel.hidden = true;
        dataSecurityInput.value = "";
    }
}

function setThemeStatus(message, isError = false) {
    themeStatus.textContent = message;
    themeStatus.classList.toggle("error", Boolean(isError));
}

function setUserStatus(message, isError = false) {
    meUserStatus.textContent = message;
    meUserStatus.classList.toggle("error", Boolean(isError));
}

function normalizeOptionalField(value) {
    const normalized = String(value || "").trim();
    return normalized || null;
}

function formatRights(permissions) {
    const values = Array.isArray(permissions) ? permissions.filter(Boolean) : [];
    return values.join(", ");
}
