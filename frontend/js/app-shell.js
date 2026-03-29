import { logout } from "/js/auth.js";
import { clearCurrentUser, loadCurrentUser } from "/js/me.js";
import { buildMenu } from "/js/menu.js";
import { syncThemeForUser } from "/js/theme.js";
import { loadTranslationsMap, translateLabel, translatePage } from "/js/translation-site.js";
import { decorateControlWithIcon } from "/js/ui/icons.js";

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

    ensureMobileMenuToggle(root, translationsByKey);
    root.innerHTML = "";
    root.classList.remove("is-mobile-open");

    const items = await buildMenu(user, currentPage);
    for (const item of items) {
        root.appendChild(createMenuItem(item, translationsByKey));
    }
}

function ensureMobileMenuToggle(root, translationsByKey) {
    const parent = root.parentElement;
    if (!parent) {
        return;
    }

    let toggle = document.getElementById("mobile-menu-toggle");
    if (!toggle) {
        toggle = document.createElement("button");
        toggle.type = "button";
        toggle.id = "mobile-menu-toggle";
        toggle.className = "mobile-menu-toggle";
        toggle.setAttribute("aria-expanded", "false");
        toggle.innerHTML = '<span class="mobile-menu-toggle-icon" aria-hidden="true">☰</span>';
        parent.appendChild(toggle);

        toggle.addEventListener("click", (event) => {
            event.stopPropagation();
            const open = root.classList.toggle("is-mobile-open");
            toggle.setAttribute("aria-expanded", String(open));
        });

        document.addEventListener("click", (event) => {
            if (!root.classList.contains("is-mobile-open")) {
                return;
            }
            if (root.contains(event.target) || toggle.contains(event.target)) {
                return;
            }
            root.classList.remove("is-mobile-open");
            toggle.setAttribute("aria-expanded", "false");
        });

        window.addEventListener("resize", () => {
            if (window.innerWidth > 720) {
                root.classList.remove("is-mobile-open");
                toggle.setAttribute("aria-expanded", "false");
            }
        });
    }

    toggle.setAttribute("aria-label", translateLabel(translationsByKey, "menu", "Menu"));
    toggle.setAttribute("title", translateLabel(translationsByKey, "menu", "Menu"));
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
        applyMenuIcon(trigger, item.icon, resolvedLabel);
        trigger.setAttribute("aria-expanded", "false");
        wrapper.appendChild(trigger);

        const panel = document.createElement("div");
        panel.className = "menu-panel";
        panel.setAttribute("hidden", "hidden");

        const stack = [{
            label: resolvedLabel,
            children: item.children || []
        }];

        const closeDropdown = () => {
            stack.splice(1);
            wrapper.classList.remove("is-open");
            trigger.setAttribute("aria-expanded", "false");
            panel.setAttribute("hidden", "hidden");
            renderDropdownLevel();
        };

        const openDropdown = () => {
            wrapper.classList.add("is-open");
            trigger.setAttribute("aria-expanded", "true");
            panel.removeAttribute("hidden");
            renderDropdownLevel();
        };

        const renderDropdownLevel = () => {
            panel.replaceChildren();

            if (stack.length > 1) {
                const header = document.createElement("div");
                header.className = "menu-panel-header";

                const backButton = document.createElement("button");
                backButton.type = "button";
                backButton.className = "menu-back-button";
                applyMenuIcon(backButton, "back", translateLabel(translationsByKey, "back", "Back"));
                backButton.addEventListener("click", (event) => {
                    event.stopPropagation();
                    stack.pop();
                    renderDropdownLevel();
                });

                const title = document.createElement("div");
                title.className = "menu-panel-title";
                title.textContent = stack[stack.length - 1].label;

                header.append(backButton, title);
                panel.appendChild(header);
            }

            for (const child of stack[stack.length - 1].children) {
                if (child.type === "dropdown") {
                    const navButton = document.createElement("button");
                    navButton.type = "button";
                    navButton.className = "menu-nav-button";
                    const childLabel = child.translationKey
                        ? translateLabel(translationsByKey, child.translationKey, child.label)
                        : child.label;
                    applyMenuIcon(navButton, child.icon, childLabel);
                    navButton.addEventListener("click", (event) => {
                        event.stopPropagation();
                        stack.push({
                            label: childLabel,
                            children: child.children || []
                        });
                        renderDropdownLevel();
                    });
                    panel.appendChild(navButton);
                    continue;
                }

                panel.appendChild(createLeafMenuItem(child, translationsByKey, closeDropdown));
            }
        };

        trigger.addEventListener("click", (event) => {
            event.stopPropagation();
            if (wrapper.classList.contains("is-open")) {
                closeDropdown();
            } else {
                openDropdown();
            }
        });

        document.addEventListener("click", (event) => {
            if (!wrapper.contains(event.target)) {
                closeDropdown();
            }
        });

        wrapper.addEventListener("keydown", (event) => {
            if (event.key === "Escape") {
                closeDropdown();
                trigger.focus();
            }
        });

        renderDropdownLevel();
        wrapper.appendChild(panel);
        return wrapper;
    }

    return createLeafMenuItem(item, translationsByKey);
}

function createLeafMenuItem(item, translationsByKey, onSelect = null) {
    const resolvedLabel = item.translationKey
        ? translateLabel(translationsByKey, item.translationKey, item.label)
        : item.label;

    if (item.type === "action" && item.action === "logout") {
        const button = document.createElement("button");
        button.type = "button";
        button.className = "menu-action";
        applyMenuIcon(button, item.icon, resolvedLabel);
        button.addEventListener("click", async () => {
            onSelect?.();
            await logout();
            clearCurrentUser();
            window.location.href = "/login.html";
        });
        return button;
    }

    const link = document.createElement("a");
    link.href = item.href;
    applyMenuIcon(link, item.icon, resolvedLabel);
    if (item.external) {
        link.target = "_blank";
        link.rel = "noreferrer";
    }
    if (item.active) {
        link.classList.add("active");
    }
    link.addEventListener("click", () => {
        onSelect?.();
    });
    return link;
}

function applyMenuIcon(element, iconName, label) {
    if (iconName) {
        decorateControlWithIcon(element, iconName, label);
        element.classList.add("menu-item-with-icon");
        return;
    }
    element.textContent = label;
}
