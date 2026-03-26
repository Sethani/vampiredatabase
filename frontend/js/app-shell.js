import { logout } from "/js/auth.js";
import { clearCurrentUser, loadCurrentUser } from "/js/me.js";
import { buildMenu } from "/js/menu.js";
import { syncThemeForUser } from "/js/theme.js";
import { loadTranslationsMap, translateLabel, translatePage } from "/js/translation-site.js";

const TITLE_PREFIX = "Fionanet - ";

export async function initializeShell() {
    const currentPage = document.body.dataset.page || "";
    const user = await loadCurrentUser();
    await syncThemeForUser(user);

    const hasMenu = Boolean(document.getElementById("top-menu"));
    const translationsByKey = await loadTranslationsMap(currentPage, hasMenu);

    await renderMenu(user, currentPage, translationsByKey);
    await translatePage(currentPage, document, hasMenu, null, translationsByKey);

    const titleKey = document.body.dataset.translationTitleKey;
    const resolvedTitle = titleKey
        ? translateLabel(translationsByKey, titleKey, document.title)
        : document.title;
    setDocumentTitle(resolvedTitle);
    setPageReady();

    return user;
}

export function formatDocumentTitle(title) {
    const normalized = String(title || "").trim();
    if (!normalized) {
        return TITLE_PREFIX.trim();
    }
    return normalized.startsWith(TITLE_PREFIX) ? normalized : `${TITLE_PREFIX}${normalized}`;
}

export function setDocumentTitle(title) {
    document.title = formatDocumentTitle(title);
}

export function setPageReady() {
    document.getElementById("app-shell")?.removeAttribute("hidden");
    document.getElementById("app-boot")?.setAttribute("hidden", "hidden");
    document.documentElement.dataset.appState = "ready";
}

async function renderMenu(user, currentPage, translationsByKey) {
    const root = document.getElementById("top-menu");
    if (!root) {
        return;
    }

    root.innerHTML = "";

    const items = await buildMenu(user, currentPage);
    for (const item of items) {
        root.appendChild(createMenuItem(item, translationsByKey));
    }
}

function createMenuItem(item, translationsByKey) {
    const resolvedLabel = item.translationKey
        ? translateLabel(translationsByKey, item.translationKey, item.label)
        : item.label;

    if (item.type === "dropdown") {
        const wrapper = document.createElement("div");
        wrapper.className = ["menu-dropdown", item.align === "right" ? "menu-dropdown-right" : ""]
            .filter(Boolean)
            .join(" ");

        const trigger = document.createElement("button");
        trigger.type = "button";
        trigger.className = "menu-trigger";
        trigger.textContent = resolvedLabel;
        wrapper.appendChild(trigger);

        const panel = document.createElement("div");
        panel.className = "menu-panel";

        for (const child of item.children || []) {
            panel.appendChild(createMenuItem(child, translationsByKey));
        }

        wrapper.appendChild(panel);
        return wrapper;
    }

    if (item.type === "action" && item.action === "logout") {
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = resolvedLabel;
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
    link.textContent = resolvedLabel;
    if (item.external) {
        link.target = "_blank";
        link.rel = "noreferrer";
    }
    if (item.active) {
        link.classList.add("active");
    }
    return link;
}
