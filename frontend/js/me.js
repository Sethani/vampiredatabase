import { apiGet } from "/js/api.js";

let currentUser = undefined;

export async function loadCurrentUser(force = false) {
    if (!force && currentUser !== undefined) {
        return currentUser;
    }

    try {
        currentUser = await apiGet("/api/me");
    } catch {
        currentUser = null;
    }

    return currentUser;
}

export function clearCurrentUser() {
    currentUser = undefined;
}
