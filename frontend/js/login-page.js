import { login } from "/js/auth.js";
import { loadCurrentUser } from "/js/me.js";
import { applyAnonymousTheme } from "/js/theme.js";

const HOME_PATH = "/";

applyAnonymousTheme();

const form = document.getElementById("login-form");
const submitButton = document.getElementById("login-submit");
const status = document.getElementById("login-status");

const existingUser = await loadCurrentUser();
if (existingUser) {
    window.location.replace(HOME_PATH);
}

form.addEventListener("submit", async (event) => {
    event.preventDefault();

    const formData = new FormData(form);
    const credentials = {
        username: String(formData.get("username") || "").trim(),
        password: String(formData.get("password") || "")
    };

    if (!credentials.username || !credentials.password) {
        setStatus("Username and password are required.", true);
        return;
    }

    setBusy(true);
    setStatus("", false);

    try {
        await login(credentials);
        window.location.replace(HOME_PATH);
    } catch (error) {
        setBusy(false);
        setStatus(error.message || "Login failed.", true);
    }
});

function setBusy(busy) {
    submitButton.disabled = busy;
    submitButton.textContent = busy ? "Signing in..." : "Sign in";
}

function setStatus(message, error) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(error));
}
