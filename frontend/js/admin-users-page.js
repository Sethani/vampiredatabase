import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { adminApi, referenceApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { formatDisplayLabel } from "/js/labels.js";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("admin-users", true);
const listRoot = document.getElementById("admin-user-list");
const title = document.getElementById("admin-users-title");
const subtitle = document.getElementById("admin-users-subtitle");
const form = document.getElementById("admin-user-form");
const status = document.getElementById("admin-user-status");
const personSearch = document.getElementById("admin-user-person-search");
const personSelect = document.getElementById("admin-user-person");
const activeCheckbox = document.getElementById("admin-user-active");
const permissionsRoot = document.getElementById("admin-user-permissions");
const securityRoot = document.getElementById("admin-user-security");

const state = {
    users: [],
    permissionOptions: [],
    securityOptions: [],
    peopleOptions: [],
    selectedUserId: null,
    selectedAccess: null
};

await Promise.all([loadReferences(), loadUsers()]);
form.addEventListener("submit", handleSave);
personSearch.addEventListener("input", handlePersonSearch);

async function loadReferences() {
    const [permissionOptions, securityOptions, peopleOptions] = await Promise.all([
        referenceApi.permissions().catch(() => []),
        referenceApi.dataSecurity().catch(() => []),
        referenceApi.people("", 50).catch(() => [])
    ]);
    state.permissionOptions = Array.isArray(permissionOptions) ? permissionOptions : [];
    state.securityOptions = Array.isArray(securityOptions) ? securityOptions : [];
    state.peopleOptions = Array.isArray(peopleOptions) ? peopleOptions : [];
}

async function loadUsers() {
    setStatus(translateLabel(t, "loading-users", "Loading users..."), false);
    state.users = await adminApi.users().catch(() => []);
    renderUserList();
    if (state.users.length > 0) {
        await selectUser(state.users[0].id);
    } else {
        setStatus(translateLabel(t, "no-users-found", "No users found."), false);
    }
}

function renderUserList() {
    listRoot.replaceChildren();
    if (!state.users.length) {
        const hint = document.createElement("p");
        hint.className = "hint";
        hint.textContent = translateLabel(t, "no-users-found", "No users found.");
        listRoot.appendChild(hint);
        return;
    }

    state.users.forEach((entry) => {
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = entry.displayName || entry.username;
        button.classList.toggle("active", entry.id === state.selectedUserId);
        button.addEventListener("click", async () => {
            await selectUser(entry.id);
        });
        listRoot.appendChild(button);
    });
}

async function selectUser(userId) {
    state.selectedUserId = userId;
    renderUserList();
    setStatus(translateLabel(t, "loading-user-access", "Loading user access..."), false);

    try {
        state.selectedAccess = await adminApi.userAccess(userId);
        renderForm();
        setStatus("", false);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "user-access-load-failed", "User access could not be loaded."), true);
    }
}

function renderForm() {
    const access = state.selectedAccess;
    if (!access?.user) {
        return;
    }

    title.textContent = access.user.displayName || access.user.username || translateLabel(t, "admin-user-editor", "Access editor");
    subtitle.textContent = access.user.username || "";
    activeCheckbox.checked = Boolean(access.user.active);
    renderPersonOptions(access.user.personEntityId);
    renderChecklist(
        permissionsRoot,
        state.permissionOptions,
        new Set(access.permissions || []),
        "permission"
    );
    renderChecklist(
        securityRoot,
        state.securityOptions,
        new Set(access.dataSecurityIds || []),
        "security"
    );
}

function renderPersonOptions(selectedId) {
    personSelect.replaceChildren();
    const blank = document.createElement("option");
    blank.value = "";
    blank.textContent = translateLabel(t, "no-linked-person", "No linked person");
    personSelect.appendChild(blank);

    state.peopleOptions.forEach((person) => {
        const option = document.createElement("option");
        option.value = person.id;
        option.textContent = formatDisplayLabel(person.displayName);
        option.selected = String(person.id) === String(selectedId || "");
        personSelect.appendChild(option);
    });
}

function renderChecklist(root, options, selectedValues, kind) {
    root.replaceChildren();
    (options || []).forEach((option) => {
        const label = document.createElement("label");
        label.className = "checklist-option";

        const checkbox = document.createElement("input");
        checkbox.type = "checkbox";
        checkbox.value = kind === "permission" ? option.displayName : option.id;
        checkbox.checked = selectedValues.has(kind === "permission" ? option.displayName : option.id);
        checkbox.dataset.kind = kind;

        const text = document.createElement("span");
        text.textContent = formatDisplayLabel(option.displayName || option.id || "");

        label.append(checkbox, text);
        root.appendChild(label);
    });
}

async function handlePersonSearch() {
    const query = personSearch.value.trim();
    state.peopleOptions = await referenceApi.people(query, 50).catch(() => state.peopleOptions);
    renderPersonOptions(state.selectedAccess?.user?.personEntityId);
}

async function handleSave(event) {
    event.preventDefault();
    if (!state.selectedUserId || !state.selectedAccess?.user) {
        return;
    }

    const permissions = [...permissionsRoot.querySelectorAll('input[type="checkbox"]:checked')].map((input) => input.value);
    const dataSecurityIds = [...securityRoot.querySelectorAll('input[type="checkbox"]:checked')].map((input) => input.value);

    setStatus(translateLabel(t, "saving-user-access", "Saving user access..."), false);

    try {
        state.selectedAccess = await adminApi.replaceUserAccess(state.selectedUserId, {
            active: activeCheckbox.checked,
            personEntityId: personSelect.value || null,
            permissions,
            dataSecurityIds
        });
        renderForm();
        setStatus(translateLabel(t, "user-access-saved", "User access saved."), false);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "user-access-save-failed", "User access could not be saved."), true);
    }
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}
