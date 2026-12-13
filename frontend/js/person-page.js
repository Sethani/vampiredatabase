import { initializeShell, setDocumentTitle } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { buildTagDefinitionMap, collectBadgeMatchesFromTags, createBadgeStrip } from "/js/badges.js";
import { DEFAULT_BOON_SORT, sortBoons } from "/js/boon-sorting.js";
import { derivePersonDisplayLabel, formatDisplayLabel } from "/js/labels.js";
import { boonApi, eventApi, personApi, referenceApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { decorateControlWithIcon } from "/js/ui/icons.js";

await guardPage();
const user = await initializeShell();
if (!user) {
    window.location.replace("/login.html");
}

const t = await loadTranslationsMap("person", true);
const routeParams = new URLSearchParams(window.location.search);
const personId = routeParams.get("id");

const title = document.getElementById("person-title");
const subtitle = document.getElementById("person-subtitle");
const status = document.getElementById("person-status");
const badgeCard = document.getElementById("person-badge-card");
const badgeList = document.getElementById("person-badge-list");
const infoList = document.getElementById("person-info-list");
const tagList = document.getElementById("person-tag-list");
const boonList = document.getElementById("person-boon-list");
const eventList = document.getElementById("person-event-list");
const attendanceForm = document.getElementById("person-attendance-form");
const attendanceFields = document.getElementById("person-attendance-fields");
const attendanceEvent = document.getElementById("person-attendance-event");
const attendanceRegistered = document.getElementById("person-attendance-registered");
const attendanceHospitality = document.getElementById("person-attendance-hospitality");
const attendanceComment = document.getElementById("person-attendance-comment");
const attendanceStatus = document.getElementById("person-attendance-status");
let attendanceEvents = [];
let personEvents = [];

attendanceEvent.addEventListener("change", fillAttendanceEditor);
attendanceRegistered.addEventListener("change", updateAttendanceControls);
attendanceForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (!attendanceEvent.value || !canEditBoonsAndEvents()) return;
    attendanceFields.disabled = true;
    attendanceStatus.textContent = translateLabel(t, "saving-attendance", "Saving attendance...");
    try {
        const updated = await eventApi.saveAttendance(attendanceEvent.value, personId, {
            attending: attendanceRegistered.checked,
            hospitalityGranted: attendanceHospitality.checked,
            hospitalityComment: attendanceComment.value.trim() || null
        });
        attendanceEvents = attendanceEvents.map(item => item.event.entityId === updated.event.entityId ? updated : item);
        personEvents = personEvents.filter(item => item.event.entityId !== updated.event.entityId);
        if (updated.event.hostId === personId || attendanceFor(updated)) personEvents.push(updated);
        renderEvents(personEvents, personId);
        fillAttendanceEditor();
        attendanceStatus.textContent = translateLabel(t, "attendance-saved", "Attendance saved.");
    } catch (error) {
        attendanceStatus.textContent = error.message || translateLabel(t, "attendance-error", "Attendance could not be saved.");
    } finally {
        attendanceFields.disabled = false;
    }
});

function attendanceFor(item) {
    return item?.participants?.find(entry => entry.participant.participantEntityId === personId)?.participant;
}

function updateAttendanceControls() {
    attendanceHospitality.disabled = !attendanceRegistered.checked;
    attendanceComment.disabled = !attendanceRegistered.checked;
}

function fillAttendanceEditor() {
    const item = attendanceEvents.find(item => item.event.entityId === attendanceEvent.value);
    const participant = attendanceFor(item);
    attendanceRegistered.checked = Boolean(participant);
    attendanceHospitality.checked = participant ? participant.hospitalityGranted : true;
    attendanceComment.value = participant?.hospitalityComment || "";
    updateAttendanceControls();
}

async function loadAttendance(id) {
    try {
        personEvents = await eventApi.listByPerson(id);
        renderEvents(personEvents, id);
        if (canEditBoonsAndEvents()) {
            attendanceEvents = await eventApi.list();
            attendanceEvent.replaceChildren(new Option(translateLabel(t, "select-attendance-event", "Select an event"), ""));
            sortEvents(attendanceEvents).forEach(item => attendanceEvent.appendChild(
                new Option(`${formatDate(item.event.eventDate)} — ${item.event.name}`, item.event.entityId)));
            attendanceForm.classList.remove("hidden");
            fillAttendanceEditor();
        }
    } catch (error) {
        attendanceStatus.textContent = error.message || translateLabel(t, "attendance-load-error", "Event attendance could not be loaded.");
    }
}

function sortEvents(events) {
    return [...events].sort((a, b) => String(b.event.eventDate || "").localeCompare(String(a.event.eventDate || ""))
        || String(a.event.name).localeCompare(String(b.event.name)));
}

const actionBar = document.getElementById("person-action-bar");

const [infoTypes, tagDefinitions] = await Promise.all([
    referenceApi.infoTypes().catch(() => []),
    referenceApi.tagDefinitions().catch(() => [])
]);
const infoOrder = new Map(infoTypes.map((item, index) => [item.id, index]));
const infoLabelById = new Map(infoTypes.map((item) => [item.id, formatDisplayLabel(item.displayName)]));
const tagDefinitionById = buildTagDefinitionMap(tagDefinitions);

renderActionButtons();

if (!personId) {
    setStatus(translateLabel(t, "no-person-selected", "No person selected."), true);
    subtitle.textContent = translateLabel(t, "person-id-required", "A person id is required.");
    renderEmptyState();
} else {
    await loadPerson(personId);
}

async function loadPerson(id) {
    setStatus(translateLabel(t, "loading-person-details-status", "Loading person details..."), false);
    subtitle.textContent = user.personEntityId === id
        ? translateLabel(t, "your-person-record", "Your person record.")
        : translateLabel(t, "current-visible-information-relationships", "Current visible information and relationships.");

    try {
        const [person, boons] = await Promise.all([
            personApi.get(id, { query: { recursionDepth: 1 } }),
            boonApi.listByPerson(id).catch(() => [])
        ]);
        renderPerson(person);
        renderBoons(boons || [], id);
        await loadAttendance(id);
        setStatus("", false);
    } catch (error) {
        renderEmptyState();
        subtitle.textContent = translateLabel(t, "person-details-unavailable", "Person details unavailable.");
        setStatus(
            error.message || translateLabel(t, "person-details-could-not-be-loaded", "Person details could not be loaded."),
            true
        );
    }
}

function renderPerson(person) {
    const pageTitle = person.displayName || (user.personEntityId === person.id
        ? translateLabel(t, "my-person", "My Person")
        : translateLabel(t, "person", "Person"));
    title.textContent = pageTitle;
    setDocumentTitle(pageTitle);
    subtitle.textContent = user.personEntityId === person.id
        ? translateLabel(t, "your-person-record", "Your person record.")
        : translateLabel(t, "current-visible-information-relationships", "Current visible information and relationships.");

    renderInfos(person.infos || []);
    renderBadges(person.tags || []);
    renderTags(person.tags || []);
}

function renderBadges(tags) {
    badgeList.replaceChildren();
    const badges = collectBadgeMatchesFromTags(tags, tagDefinitionById);
    badgeCard.classList.toggle("hidden", badges.length === 0);
    if (badges.length === 0) {
        return;
    }

    badgeList.appendChild(createBadgeStrip(badges, "badge-strip badge-strip-person"));
}

function renderInfos(infos) {
    infoList.replaceChildren();

    if (!Array.isArray(infos) || infos.length === 0) {
        infoList.appendChild(createHintParagraph(translateLabel(t, "no-information-visible", "No information is currently visible on this person.")));
        return;
    }

    const sortedInfos = [...infos].sort((left, right) => {
        const leftOrder = infoOrder.has(left.indexId) ? infoOrder.get(left.indexId) : Number.MAX_SAFE_INTEGER;
        const rightOrder = infoOrder.has(right.indexId) ? infoOrder.get(right.indexId) : Number.MAX_SAFE_INTEGER;
        return leftOrder - rightOrder;
    });

    sortedInfos.forEach((info) => {
        const row = document.createElement("article");
        row.className = "detail-row";

        const label = document.createElement("div");
        label.className = "detail-label";
        label.textContent = infoLabelById.get(info.indexId) || translateLabel(t, "info", "Info");
        row.appendChild(label);

        const value = document.createElement("div");
        value.className = "detail-value";
        value.textContent = info.value || "";
        row.appendChild(value);
        appendPrivacyOwnerHint(row, info, "field-owner", "Private field of");

        infoList.appendChild(row);
    });
}

function renderTags(tags) {
    tagList.replaceChildren();

    if (!Array.isArray(tags) || tags.length === 0) {
        tagList.appendChild(createHintParagraph(translateLabel(t, "no-tags-visible", "No tags are currently visible on this person.")));
        return;
    }

    const list = document.createElement("ul");
    list.className = "tag-tree";
    tags.forEach((tag) => list.appendChild(renderTagNode(tag)));
    tagList.appendChild(list);
}

function renderBoons(boons, currentPersonId) {
    boonList.replaceChildren();

    if (!Array.isArray(boons) || boons.length === 0) {
        boonList.appendChild(createHintParagraph(translateLabel(t, "no-boons-visible", "No boons are currently visible for this person.")));
        return;
    }

    sortBoons(boons, DEFAULT_BOON_SORT).forEach((item) => boonList.appendChild(renderBoonCard(item, currentPersonId)));
}

function renderEvents(events, currentPersonId) {
    eventList.replaceChildren();

    if (!Array.isArray(events) || events.length === 0) {
        eventList.appendChild(createHintParagraph(translateLabel(t, "no-events-visible", "No events are currently visible for this person.")));
        return;
    }

    sortEvents(events).forEach((item) => eventList.appendChild(renderEventCard(item, currentPersonId)));
}

function renderTagNode(tag) {
    const item = document.createElement("li");
    const node = document.createElement("article");
    node.className = "tag-node";
    const hasChildren = Array.isArray(tag.children) && tag.children.length > 0;

    const line = document.createElement("div");
    line.className = "tag-line";
    line.appendChild(createTagLink(tag.indexId, tag.name));

    const target = tag.target;
    if (target?.type === "tag" && target.name) {
        line.appendChild(document.createTextNode(` ${localizedOwnershipWord()} `));
        line.appendChild(createTagLink(target.id, target.name));
    } else if (target?.type === "person" && target.id) {
        line.appendChild(document.createTextNode(": "));
        line.appendChild(createPersonLink(target.id, derivePersonDisplayLabel(target.person || target, translateLabel(t, "person", "Person"))));
    } else if (hasChildren) {
        line.appendChild(document.createTextNode(` ${localizedOwnershipWord()}:`));
    }

    node.appendChild(line);
    appendPrivacyOwnerHint(node, tag, "tag-owner", "Private tag of");

    if (hasChildren) {
        const children = document.createElement("ul");
        tag.children.forEach((child) => children.appendChild(renderTagNode(child)));
        node.appendChild(children);
    }

    item.appendChild(node);
    return item;
}

function renderBoonCard(item, currentPersonId) {
    const article = document.createElement("article");
    article.className = "relation-card";

    const heading = document.createElement("div");
    heading.className = "relation-card-head";

    const titleText = document.createElement("h3");
    titleText.appendChild(createActionLink(
        formatDisplayLabel(item.indexBoon?.name || translateLabel(t, "boon", "Boon")),
        `/boon.html?id=${encodeURIComponent(item.boon.entityId)}`
    ));
    heading.appendChild(titleText);

    if (canEditBoonsAndEvents()) {
        heading.appendChild(createIconActionLink(
            translateLabel(t, "edit-boon", "Edit boon"),
            `/boon-editor.html?id=${encodeURIComponent(item.boon.entityId)}&personId=${encodeURIComponent(currentPersonId)}`,
            "edit"
        ));
    }

    article.appendChild(heading);

    article.appendChild(createMetaLine(
        `${personLabel(item.debtor)} ${String.fromCharCode(8594)} ${personLabel(item.creditor)}`
    ));
    article.appendChild(createMetaLine(
        `${translateLabel(t, "granted-at", "Granted at")}: ${formatBoonDate(item.boon.grantedAt)}`
    ));

    if (item.boon.fulfilledAt) {
        article.appendChild(createMetaLine(
            `${translateLabel(t, "fulfilled-at", "Fulfilled at")}: ${formatBoonDate(item.boon.fulfilledAt)}`
        ));
    }

    return article;
}

function renderEventCard(item, currentPersonId) {
    const article = document.createElement("article");
    article.className = "relation-card";

    const heading = document.createElement("div");
    heading.className = "relation-card-head";

    const titleText = document.createElement("h3");
    titleText.appendChild(createActionLink(
        item.event?.name || translateLabel(t, "event", "Event"),
        `/event.html?id=${encodeURIComponent(item.event.entityId)}`
    ));
    heading.appendChild(titleText);

    if (canEditBoonsAndEvents()) {
        heading.appendChild(createIconActionLink(
            translateLabel(t, "edit-event", "Edit event"),
            `/event-editor.html?id=${encodeURIComponent(item.event.entityId)}&personId=${encodeURIComponent(currentPersonId)}`,
            "edit"
        ));
    }

    article.appendChild(heading);
    if (item.event.hostId === currentPersonId) {
        article.appendChild(createMetaLine(translateLabel(t, "host", "Host")));
    }
    const attendance = attendanceFor(item);
    if (attendance) {
        article.appendChild(createMetaLine(translateLabel(t, "attendance-registered", "Registered as guest")));
        article.appendChild(createMetaLine(attendance.hospitalityGranted
            ? translateLabel(t, "hospitality-granted", "Hospitality granted")
            : translateLabel(t, "hospitality-denied", "Hospitality denied")));
        if (attendance.hospitalityComment) article.appendChild(createMetaLine(attendance.hospitalityComment));
    }
    if (canEditBoonsAndEvents()) {
        const editAttendance = document.createElement("button");
        editAttendance.type = "button";
        editAttendance.className = "quiet-button";
        editAttendance.textContent = translateLabel(t, "edit-attendance", "Edit attendance");
        editAttendance.addEventListener("click", () => {
            attendanceEvent.value = item.event.entityId;
            fillAttendanceEditor();
            attendanceEvent.focus();
            attendanceForm.scrollIntoView({block: "nearest"});
        });
        article.appendChild(editAttendance);
    }
    article.appendChild(createMetaLine(
        `${translateLabel(t, "event-date", "Event date")}: ${formatDate(item.event?.eventDate)}`
    ));

    if (item.domain?.displayName) {
        article.appendChild(createMetaLine(
            `${translateLabel(t, "event-domain", "Domain")}: ${formatDisplayLabel(item.domain.displayName)}`
        ));
    }
    if (item.event?.address) {
        article.appendChild(createMetaLine(
            `${translateLabel(t, "event-address", "Address")}: ${item.event.address}`
        ));
    }
    if (item.participants?.length) {
        const participantNames = item.participants
            .map((participant) => derivePersonDisplayLabel(participant?.person || participant, ""))
            .filter(Boolean);
        article.appendChild(createMetaLine(
            participantNames.length
                ? `${translateLabel(t, "participants", "Participants")}: ${participantNames.join(", ")}`
                : `${translateLabel(t, "participants", "Participants")}: ${item.participants.length}`
        ));
    }
    if (item.event?.description) {
        const description = document.createElement("p");
        description.className = "hint";
        description.textContent = item.event.description;
        article.appendChild(description);
    }

    return article;
}

function renderActionButtons() {
    actionBar.replaceChildren();

    if (user.permissions?.includes("Write") || user.permissions?.includes("Admin")) {
        if (personId) {
            actionBar.appendChild(createIconActionLink(
                translateLabel(t, "edit-person", "Edit person"),
                `/person-editor.html?id=${encodeURIComponent(personId)}`,
                "edit"
            ));
            actionBar.appendChild(createIconActionLink(
                translateLabel(t, "duplicate-person", "Duplicate person"),
                `/person-editor.html?duplicateId=${encodeURIComponent(personId)}`,
                "duplicate"
            ));
        }
        actionBar.appendChild(createIconActionLink(
            translateLabel(t, "create-person", "Create person"),
            "/person-editor.html",
            "create"
        ));
    }

    if (canEditBoonsAndEvents() && personId) {
        actionBar.appendChild(createIconActionLink(
            translateLabel(t, "create-boon", "Create boon"),
            `/boon-editor.html?personId=${encodeURIComponent(personId)}`,
            "boon"
        ));
        actionBar.appendChild(createIconActionLink(
            translateLabel(t, "create-event", "Create event"),
            `/event-editor.html?personId=${encodeURIComponent(personId)}`,
            "event"
        ));
    }

    if (user.permissions?.includes("Admin") && personId) {
        actionBar.appendChild(createIconActionLink(
            translateLabel(t, "person-history", "Person history"),
            `/admin-person-history.html?id=${encodeURIComponent(personId)}`,
            "history"
        ));
    }

    if (actionBar.children.length === 0) {
        actionBar.appendChild(createHintParagraph(translateLabel(t, "no-actions-available", "No actions are available on this account.")));
    }
}

function renderEmptyState() {
    badgeCard.classList.add("hidden");
    badgeList.replaceChildren();
    infoList.replaceChildren(createHintParagraph(translateLabel(t, "person-details-could-not-be-loaded", "Person details could not be loaded.")));
    tagList.replaceChildren(createHintParagraph(translateLabel(t, "person-details-could-not-be-loaded", "Person details could not be loaded.")));
    boonList.replaceChildren(createHintParagraph(translateLabel(t, "no-boons-visible", "No boons are currently visible for this person.")));
    eventList.replaceChildren(createHintParagraph(translateLabel(t, "no-events-visible", "No events are currently visible for this person.")));
}

function canEditBoonsAndEvents() {
    return user.permissions?.includes("Keeper") || user.permissions?.includes("Admin");
}

function personLabel(person) {
    return derivePersonDisplayLabel(person, translateLabel(t, "person", "Person"));
}

function createActionLink(label, href) {
    const link = document.createElement("a");
    link.href = href;
    link.textContent = label;
    return link;
}

function createIconActionLink(label, href, iconName) {
    const link = document.createElement("a");
    link.href = href;
    return decorateControlWithIcon(link, iconName, label);
}

function createPersonLink(id, label) {
    const link = document.createElement("a");
    link.href = `/person.html?id=${encodeURIComponent(id)}`;
    link.textContent = label;
    return link;
}

function createTagLink(indexId, label) {
    const link = document.createElement("a");
    link.href = `/?tagIndexId=${encodeURIComponent(indexId)}`;
    link.textContent = formatDisplayLabel(label || "");
    return link;
}

function createHintParagraph(message) {
    const paragraph = document.createElement("p");
    paragraph.className = "hint";
    paragraph.textContent = message;
    return paragraph;
}

function createMetaLine(message) {
    const paragraph = document.createElement("p");
    paragraph.className = "relation-meta";
    paragraph.textContent = message;
    return paragraph;
}

function formatDate(value) {
    if (!value) {
        return translateLabel(t, "unknown", "Unknown");
    }
    return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(`${value}T00:00:00`));
}

function formatDateTime(value) {
    if (!value) {
        return translateLabel(t, "unknown", "Unknown");
    }
    return new Intl.DateTimeFormat(undefined, {
        dateStyle: "medium",
        timeStyle: "short"
    }).format(new Date(value));
}

function formatBoonDate(value) {
    if (!value) {
        return translateLabel(t, "unknown", "Unknown");
    }
    const dateValue = String(value).slice(0, 10);
    return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(`${dateValue}T12:00:00`));
}

function localizedOwnershipWord() {
    const languageId = String(user?.languageId || "EN").toUpperCase();
    return languageId === "NL" ? "van" : translateLabel(t, "of", "of");
}

function isPrivacyPierced(item) {
    return Boolean(item?.privacyInd && item?.lastEdit?.userId && item.lastEdit.userId !== user?.id);
}

function appendPrivacyOwnerHint(container, item, translationKey, fallbackLabel) {
    if (!isPrivacyPierced(item)) {
        return;
    }
    container.appendChild(
        createMetaLine(
            `${translateLabel(t, translationKey, fallbackLabel)}: ${item.lastEdit.displayName || item.lastEdit.username || translateLabel(t, "unknown", "Unknown")}`
        )
    );
}

function setStatus(message, isError) {
    status.textContent = message;
    status.classList.toggle("error", Boolean(isError));
}
