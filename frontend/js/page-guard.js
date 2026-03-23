import { loadCurrentUser } from "/js/me.js";

export async function guardPage() {
    const requiredPermission = document.body.dataset.requiredPermission;
    const requiredPermissionAny = (document.body.dataset.requiredPermissionAny || "")
        .split(",")
        .map((value) => value.trim())
        .filter(Boolean);
    const authenticatedOnly = document.body.dataset.authenticatedOnly === "true";
    const activeOnly = document.body.dataset.activeOnly === "true";
    const user = await loadCurrentUser();

    if (authenticatedOnly && !user) {
        window.location.href = "/login.html";
        return;
    }

    if (activeOnly && user && user.active === false) {
        window.location.href = "/forbidden.html";
        return;
    }

    if (!requiredPermission) {
        if (requiredPermissionAny.length === 0) {
            return;
        }
    }

    if (requiredPermissionAny.length > 0) {
        if (!user) {
            window.location.href = "/login.html";
            return;
        }

        if (!requiredPermissionAny.some((permission) => user.permissions.includes(permission))) {
            window.location.href = "/forbidden.html";
        }
        return;
    }

    if (!user) {
        window.location.href = "/login.html";
        return;
    }

    if (!user.permissions.includes(requiredPermission)) {
        window.location.href = "/forbidden.html";
    }
}
