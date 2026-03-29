import { initializeShell, setDocumentTitle } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { boonApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { formatDisplayLabel } from "/js/labels.js";
import { renderTable } from "/js/ui/table.js";
import { decorateControlWithIcon } from "/js/ui/icons.js";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("boon", true);
const params = new URLSearchParams(window.location.search);
const boonId = params.get("id");
const at = params.get("at");

const title = document.getElementById("boon-title");
const subtitle = document.getElementById("boon-subtitle");
const actions = document.getElementById("boon-actions");
const status = document.getElementById("boon-status");
const details = document.getElementById("boon-details");
const historyList = document.getElementById("boon-history-list");

if (!boonId) {
    setStatus(translateLabel(t, "boon-id-required", "A boon id is required."), true);
} else {
    await loadBoon();
}

async function loadBoon() {
    setStatus(translateLabel(t, "loading-boon", "Loading boon..."), false);
    try {
        const [current, history] = await Promise.all([
            boonApi.get(boonId, at ? { query: { at } } : {}),
            boonApi.history(boonId).catch(() => [])
        ]);
        renderCurrent(current);
        renderHistory(Array.isArray(history) ? history : []);
        setStatus("", false);
    } catch (error) {
        setStatus(error.message || translateLabel(t, "boon-load-failed", "Boon could not be loaded."), true);
    }
}

function renderCurrent(item) {
    const boon = item.boon || {};
    title.textContent = formatDisplayLabel(item.indexBoon?.name || translateLabel(t, "boon", "Boon"));
    setDocumentTitle(title.textContent);
    subtitle.textContent = at
        ? translateLabel(t, "boon-history-point-subtitle", "Viewing a historical boon revision.")
        : translateLabel(t, "boon-history-subtitle", "Current boon details and visible history.");

    actions.replaceChildren();
    const debtorId = resolvePersonReferenceId(item.debtor);
    const creditorId = resolvePersonReferenceId(item.creditor);
    if (debtorId) {
        actions.appendChild(createLink(
            translateLabel(t, "debtor", "Debtor"),
            `/person.html?id=${encodeURIComponent(debtorId)}`
        ));
    }
    if (creditorId) {
        actions.appendChild(createLink(
            translateLabel(t, "creditor", "Creditor"),
            `/person.html?id=${encodeURIComponent(creditorId)}`
        ));
    }
    if (user.permissions?.includes("Keeper") || user.permissions?.includes("Admin")) {
        actions.appendChild(createLink(
            translateLabel(t, "edit-boon", "Edit boon"),
            `/boon-editor.html?id=${encodeURIComponent(boon.entityId)}`,
            "edit"
        ));
        actions.appendChild(createLink(
            translateLabel(t, "duplicate-boon", "Duplicate boon"),
            `/boon-editor.html?duplicateId=${encodeURIComponent(boon.entityId)}`,
            "duplicate"
        ));
    }

    details.replaceChildren(createDetailList([
        [translateLabel(t, "boon", "Boon"), formatDisplayLabel(item.indexBoon?.name || translateLabel(t, "boon", "Boon"))],
        [translateLabel(t, "size", "Size"), formatSize(item.indexBoon?.size)],
        [translateLabel(t, "granted-at", "Granted at"), formatDate(boon.grantedAt)],
        [translateLabel(t, "fulfilled-at", "Fulfilled at"), formatDate(boon.fulfilledAt)],
        [translateLabel(t, "debtor", "Debtor"), personLabel(item.debtor)],
        [translateLabel(t, "creditor", "Creditor"), personLabel(item.creditor)]
    ]));
}

function renderHistory(items) {
    const rows = [...items]
        .sort((left, right) => new Date(right.boon?.lastEdit?.editedAt || 0) - new Date(left.boon?.lastEdit?.editedAt || 0));

    renderTable(historyList, {
        caption: translateLabel(t, "boon-history-caption", "Visible revisions of this boon."),
        rows,
        emptyMessage: translateLabel(t, "no-boon-history", "No visible boon history."),
        columns: [
            {
                header: translateLabel(t, "boon", "Boon"),
                render: (item) => formatDisplayLabel(item.indexBoon?.name || translateLabel(t, "boon", "Boon"))
            },
            {
                header: translateLabel(t, "size", "Size"),
                render: (item) => formatSize(item.indexBoon?.size)
            },
            {
                header: translateLabel(t, "edited-at", "Edited at"),
                render: (item) => formatDateTime(item.boon?.lastEdit?.editedAt)
            },
            {
                header: translateLabel(t, "debtor", "Debtor"),
                render: (item) => personLabel(item.debtor)
            },
            {
                header: translateLabel(t, "creditor", "Creditor"),
                render: (item) => personLabel(item.creditor)
            },
            {
                header: translateLabel(t, "revision", "Revision"),
                render: (item) => createLink(
                    translateLabel(t, "view-revision", "View revision"),
                    `/boon.html?id=${encodeURIComponent(item.boon.entityId)}&at=${encodeURIComponent(item.boon.lastEdit.editedAt)}`
                )
            }
        ]
    });
}

function personLabel(person) {
    return derivePersonDisplayLabel(person, translateLabel(t, "person", "Person"));
}

function derivePersonDisplayLabel(person, fallback = "Person") {
    if (!person) {
        return fallback;
    }

    if (person.displayName && String(person.displayName).trim()) {
        return person.displayName;
    }

    const infos = Array.isArray(person.infos) ? person.infos : [];
    const baseInfos = infos
        .filter((info) => Boolean(info?.indexInfo?.baseInfo) && resolveInfoValue(info))
        .sort((left, right) => {
            const leftOrder = left?.indexInfo?.viewOrder ?? Number.MAX_SAFE_INTEGER;
            const rightOrder = right?.indexInfo?.viewOrder ?? Number.MAX_SAFE_INTEGER;
            if (leftOrder !== rightOrder) {
                return leftOrder - rightOrder;
            }
            return String(resolveInfoIndexId(left)).localeCompare(String(resolveInfoIndexId(right)));
        });

    if (baseInfos.length > 0) {
        const grouped = new Map();
        baseInfos.forEach((entry) => {
            const key = resolveInfoIndexId(entry);
            const values = grouped.get(key) || [];
            const value = String(resolveInfoValue(entry) || "").trim();
            if (value && !values.includes(value)) {
                values.push(value);
                grouped.set(key, values);
            }
        });

        const joined = [...grouped.values()]
            .map((values) => values.join("/"))
            .filter(Boolean)
            .join(" ")
            .trim();

        if (joined) {
            return joined;
        }
    }

    return fallback;
}

function resolvePersonReferenceId(person) {
    return person?.entityId || person?.id || person?.person?.entityId || person?.person?.id || "";
}

function resolveInfoIndexId(info) {
    return info?.indexId || info?.info?.indexId || "";
}

function resolveInfoValue(info) {
    return info?.value || info?.info?.value || "";
}

function createLink(label, href, iconName = "") {
    const link = document.createElement("a");
    link.href = href;
    if (iconName) {
        return decorateControlWithIcon(link, iconName, label);
    }
    link.textContent = label;
    return link;
}

function createMeta(text) {
    const paragraph = document.createElement("p");
    paragraph.className = "relation-meta";
    paragraph.textContent = text;
    return paragraph;
}

function createDetailList(entries) {
    const list = document.createElement("div");
    list.className = "detail-list";

    entries.forEach(([label, value]) => {
        const row = document.createElement("div");
        row.className = "detail-row";

        const labelElement = document.createElement("div");
        labelElement.className = "detail-label";
        labelElement.textContent = label;
        row.appendChild(labelElement);

        const valueElement = document.createElement("div");
        valueElement.className = "detail-value";
        valueElement.textContent = value;
        row.appendChild(valueElement);

        list.appendChild(row);
    });

    return list;
}

function createHint(text) {
    const paragraph = document.createElement("p");
    paragraph.className = "hint";
    paragraph.textContent = text;
    return paragraph;
}

function formatDate(value) {
    if (!value) {
        return translateLabel(t, "unknown", "Unknown");
    }
    const dateValue = String(value).slice(0, 10);
    return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(`${dateValue}T12:00:00`));
}

function formatDateTime(value) {
    if (!value) {
        return translateLabel(t, "unknown", "Unknown");
    }
    return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}

function formatSize(value) {
    return Number.isFinite(value) ? String(value) : translateLabel(t, "unknown", "Unknown");
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}
