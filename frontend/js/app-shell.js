import { logout } from "/js/auth.js";
import { clearCurrentUser, loadCurrentUser } from "/js/me.js";
import { buildMenu } from "/js/menu.js";

export async function initializeShell() {
    const currentPage = document.body.dataset.page || "";
    const user = await loadCurrentUser();
    renderMenu(user, currentPage);
}

function renderMenu(user, currentPage) {
    const root = document.getElementById("top-menu");
    if (!root) {
        return;
    }

    root.innerHTML = "";

    for (const item of buildMenu(user, currentPage)) {
        const link = document.createElement("a");
        link.href = item.href;
        link.textContent = item.label;
        if (item.active) {
            link.classList.add("active");
        }
        root.appendChild(link);
    }

    if (user) {
        const userTag = document.createElement("span");
        userTag.textContent = `${user.username} [L${user.clearanceLevel}]`;
        root.appendChild(userTag);

        const button = document.createElement("button");
        button.type = "button";
        button.textContent = "Logout";
        button.addEventListener("click", async () => {
            await logout();
            clearCurrentUser();
            window.location.href = "/";
        });
        root.appendChild(button);
    }
}
