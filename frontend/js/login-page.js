import { login } from "/js/auth.js";
import { setDocumentTitle, setPageReady } from "/js/app-shell.js";
import { loadCurrentUser } from "/js/me.js";
import { userApi } from "/js/resources.js";
import { applyAnonymousTheme } from "/js/theme.js";
import { loadTranslationsMap, translateLabel, translatePage } from "/js/translation-site.js";

const HOME_PATH = "/";
const PAGE = "login";

const params = new URLSearchParams(window.location.search);
const language =
    params.get("language")
    ?? navigator.language?.slice(0, 2).toUpperCase()
    ?? "EN";
const normalizedLanguage = String(language).toUpperCase();

applyAnonymousTheme();
let translationsByKey = new Map();

const form = document.getElementById("login-form");
const registerForm = document.getElementById("register-form");
const submitButton = document.getElementById("login-submit");
const registerSubmitButton = document.getElementById("register-submit");
const status = document.getElementById("login-status");
const registerStatus = document.getElementById("register-status");
const loginModeButton = document.getElementById("show-login");
const registerModeButton = document.getElementById("show-register");
let activeMode = "login";

document.querySelectorAll("[data-lang]").forEach(btn => {
    btn.addEventListener("click", () => {
        const lang = btn.dataset.lang;
        const url = new URL(window.location.href);
        url.searchParams.set("language", lang);
        window.location.href = url.toString();
    });
});

loginModeButton.addEventListener("click", () => {
    switchMode("login");
});

registerModeButton.addEventListener("click", () => {
    switchMode("register");
});

form.addEventListener("submit", async (event) => {
    event.preventDefault();

    const formData = new FormData(form);
    const credentials = {
        username: String(formData.get("username") || "").trim(),
        password: String(formData.get("password") || "")
    };

    if (!credentials.username || !credentials.password) {
        setStatus(status, translateLabel(translationsByKey, "username-and-password-required", "Username and password are required."), true);
        return;
    }

    setBusy(submitButton, true, "signing-in", "sign-in");
    setStatus(status, "", false);

    try {
        await login(credentials);
        window.location.replace(HOME_PATH);
    } catch (error) {
        setBusy(submitButton, false, "signing-in", "sign-in");
        setStatus(status, error.message || translateLabel(translationsByKey, "login-failed", "Login failed."), true);
    }
});

registerForm.addEventListener("submit", async (event) => {
    event.preventDefault();

    const formData = new FormData(registerForm);
    const password = String(formData.get("password") || "");
    const passwordRepeat = String(formData.get("passwordRepeat") || "");
    const payload = {
        username: String(formData.get("username") || "").trim(),
        password,
        displayName: normalizeOptionalField(formData.get("displayName")),
        email: normalizeOptionalField(formData.get("email")),
        languageId: normalizedLanguage
    };

    if (!payload.username || !payload.password) {
        setStatus(registerStatus, translateLabel(translationsByKey, "username-and-password-required", "Username and password are required."), true);
        return;
    }
    if (password !== passwordRepeat) {
        setStatus(
            registerStatus,
            translateLabel(translationsByKey, "passwords-do-not-match", "Passwords do not match."),
            true);
        return;
    }
    if (!isStrongPassword(password)) {
        setStatus(
            registerStatus,
            translateLabel(
                translationsByKey,
                "password-strength-requirements",
                "Password must be at least 8 characters and include a letter, a number, and a special character."),
            true);
        return;
    }
    if (payload.email && !isValidEmail(payload.email)) {
        setStatus(
            registerStatus,
            translateLabel(translationsByKey, "enter-valid-email-address", "Enter a valid email address."),
            true);
        return;
    }

    setBusy(registerSubmitButton, true, "creating-account", "sign-up");
    setStatus(registerStatus, "", false);

    try {
        await userApi.create(payload, { auth: false });
        registerForm.reset();
        setBusy(registerSubmitButton, false, "creating-account", "sign-up");
        setStatus(registerStatus, translateLabel(translationsByKey, "account-created", "Account created. You can sign in now."), false);
        switchMode("login");
        form.elements.username.value = payload.username;
        form.elements.password.focus();
    } catch (error) {
        setBusy(registerSubmitButton, false, "creating-account", "sign-up");
        setStatus(registerStatus, error.message || translateLabel(translationsByKey, "sign-up-failed", "Sign up failed."), true);
    }
});

setDocumentTitle(document.title);
setPageReady();
switchMode(activeMode);

// Optional translations and session recovery must never block the form handlers.
void initializeTranslations();
void loadCurrentUser().then(existingUser => {
    if (existingUser) window.location.replace(HOME_PATH);
});

async function initializeTranslations() {
    try {
        translationsByKey = await loadTranslationsMap(PAGE, false, normalizedLanguage, {
            auth: false,
            signal: AbortSignal.timeout(10000)
        });
        await translatePage(PAGE, document, false, null, translationsByKey);
        const titleKey = document.body.dataset.translationTitleKey;
        if (titleKey) setDocumentTitle(translateLabel(translationsByKey, titleKey, document.title));
    } catch {
        // The HTML contains usable English labels. Keep authentication available.
        const notice = document.getElementById("login-translation-status");
        notice.textContent = "Translations are temporarily unavailable. You can still sign in.";
        notice.hidden = false;
    }
}

function switchMode(mode) {
    activeMode = mode === "register" ? "register" : "login";
    const loginActive = activeMode === "login";

    form.classList.toggle("hidden", !loginActive);
    registerForm.classList.toggle("hidden", loginActive);

    loginModeButton.classList.toggle("active", loginActive);
    registerModeButton.classList.toggle("active", !loginActive);
    loginModeButton.setAttribute("aria-pressed", String(loginActive));
    registerModeButton.setAttribute("aria-pressed", String(!loginActive));

    const targetInput = loginActive
        ? form.querySelector('input[name="username"]')
        : registerForm.querySelector('input[name="username"]');
    targetInput?.focus();
}

function setBusy(button, busy, busyKey, idleKey) {
    button.disabled = busy;
    button.textContent = translateLabel(
        translationsByKey,
        busy ? busyKey : idleKey,
        button.textContent
    );
}

function setStatus(element, message, error) {
    element.textContent = message;
    element.classList.toggle("error", Boolean(error));
}

function normalizeOptionalField(value) {
    const normalized = String(value || "").trim();
    return normalized || null;
}

function isStrongPassword(value) {
    return String(value).length >= 8
        && /[A-Za-z]/.test(value)
        && /\d/.test(value)
        && /[^A-Za-z0-9]/.test(value);
}

function isValidEmail(value) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(String(value).trim());
}
