import { logout } from "/js/auth.js";
import { clearCurrentUser, loadCurrentUser } from "/js/me.js";
import { buildMenu } from "/js/menu.js";
import { syncThemeForUser } from "/js/theme.js";

export async function initializeShell() {
    const currentPage = document.body.dataset.page || "";
    const user = await loadCurrentUser();
    await syncThemeForUser(user);
    await renderMenu(user, currentPage);
    return user;
}

async function renderMenu(user, currentPage) {
    const root = document.getElementById("top-menu");
    if (!root) {
        return;
    }

    root.innerHTML = "";

    const items = await buildMenu(user, currentPage);
    for (const item of items) {
        root.appendChild(createMenuItem(item));
    }
}

function createMenuItem(item) {
    if (item.type === "dropdown") {
        const wrapper = document.createElement("div");
        wrapper.className = ["menu-dropdown", item.align === "right" ? "menu-dropdown-right" : ""]
            .filter(Boolean)
            .join(" ");

        const trigger = document.createElement("button");
        trigger.type = "button";
        trigger.className = "menu-trigger";
        trigger.textContent = item.label;
        wrapper.appendChild(trigger);

        const panel = document.createElement("div");
        panel.className = "menu-panel";

        for (const child of item.children || []) {
            panel.appendChild(createMenuItem(child));
        }

        wrapper.appendChild(panel);
        return wrapper;
    }

    if (item.type === "action" && item.action === "logout") {
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = item.label;
        button.className = "menu-action";
        button.addEventListener("click", async () => {
            await logout();
            clearCurrentUser();
            window.location.href = "/login.html";
        });
        return button;
    }

    const link = document.createElement("a");
    link.href = item.href;
    link.textContent = item.label;
    if (item.external) {
        link.target = "_blank";
        link.rel = "noreferrer";
    }
    if (item.active) {
        link.classList.add("active");
    }
    return link;
}
