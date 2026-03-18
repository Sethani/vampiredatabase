import { loadCurrentUser } from "/js/me.js";

export async function guardPage() {
    const requiredPermission = document.body.dataset.requiredPermission;
    if (!requiredPermission) {
        return;
    }

    const user = await loadCurrentUser();
    if (!user) {
        window.location.href = "/login.html";
        return;
    }

    if (!user.permissions.includes(requiredPermission)) {
        window.location.href = "/forbidden.html";
    }
}
