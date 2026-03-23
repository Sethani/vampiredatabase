import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { saveUserPreferences } from "/js/theme.js";
import { referenceApi, userApi } from "/js/resources.js";

await guardPage();
const user = await initializeShell();

const output = document.getElementById("me-output");
const themeForm = document.getElementById("theme-form");
const themeSelect = document.getElementById("theme-select");
const languageSelect = document.getElementById("language-select");
const themeStatus = document.getElementById("theme-status");

let profile = null;
let languages = [];

if (!user) {
    window.location.replace("/login.html");
}

await loadProfile();

themeForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (!profile) {
        return;
    }

    setStatus("Saving preferences...");
    try {
        profile = await saveUserPreferences(profile, {
            languageId: languageSelect.value,
            stylesheet: themeSelect.value
        });
        if (user) {
            user.languageId = profile.languageId;
            user.stylesheet = profile.stylesheet;
        }
        renderProfile();
        setStatus("Preferences saved.");
    } catch (error) {
        setStatus(error.message || "Saving preferences failed.", true);
    }
});

async function loadProfile() {
    try {
        const [loadedProfile, languageOptions] = await Promise.all([
            userApi.get(user.id),
            referenceApi.languages().catch(() => [])
        ]);
        profile = loadedProfile;
        languages = languageOptions;
        renderProfile();
        setStatus("");
    } catch (error) {
        output.textContent = error.message || "Failed to load profile.";
        setStatus(error.message || "Failed to load profile.", true);
    }
}

function renderProfile() {
    renderLanguageOptions();
    themeSelect.value = String(profile.stylesheet || "").trim().toLowerCase() === "warm"
        ? "warm"
        : "business";
    languageSelect.value = profile.languageId || "EN";
    output.textContent = JSON.stringify(profile, null, 2);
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

function setStatus(message, isError = false) {
    themeStatus.textContent = message;
    themeStatus.classList.toggle("error", Boolean(isError));
}
