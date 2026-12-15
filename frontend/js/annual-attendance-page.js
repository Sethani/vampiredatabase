import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { eventApi, referenceApi } from "/js/resources.js";
import { loadTranslationsMap, translateLabel } from "/js/translation-site.js";
import { formatDisplayLabel } from "/js/labels.js";

await guardPage();
const user = await initializeShell();
if (!user) window.location.replace("/login.html");
const t = await loadTranslationsMap("annual-attendance", true);
const tr = (key, fallback) => translateLabel(t, key, fallback);
const byId = id => document.getElementById(id);
const domain = byId("attendance-domain");
const year = byId("attendance-year");
const table = byId("attendance-table");
const status = byId("attendance-status");
const filterForm = byId("attendance-filters");
const EVENT_WINDOW = 16;
let response = null;
let page = 0;
let eventOffset = 0;
let generation = 0;
let loading = false;
let exporting = false;
const params = new URLSearchParams(location.search);
year.value = validYear(params.get("year")) ? params.get("year") : String(new Date().getFullYear());

filterForm.addEventListener("submit", event => {
    event.preventDefault();
    page = 0;
    eventOffset = 0;
    load();
});
byId("attendance-year-previous").addEventListener("click", () => changeYear(-1));
byId("attendance-year-next").addEventListener("click", () => changeYear(1));
for (const [suffix, direction] of [["previous", -1], ["next", 1]]) {
    byId(`attendance-events-${suffix}`).addEventListener("click", () => { eventOffset += direction * EVENT_WINDOW; render(); });
    byId(`attendance-people-${suffix}`).addEventListener("click", () => { page += direction; load(); });
}
domain.addEventListener("change", () => { page = 0; eventOffset = 0; load(); });
byId("attendance-download").addEventListener("click", downloadCsv);

try {
    const domains = await referenceApi.domainTags();
    domain.replaceChildren();
    for (const item of domains) domain.add(new Option(formatDisplayLabel(item.displayName), item.id));
    if (domains.some(item => item.id === params.get("domainId"))) domain.value = params.get("domainId");
    await load();
} catch (error) {
    status.textContent = error.message || tr("attendance-load-failed", "Attendance could not be loaded.");
    status.classList.add("error");
    response = null;
    render();
}

function validYear(value) {
    return /^\d{1,4}$/.test(String(value)) && Number(value) >= 1 && Number(value) <= 9998;
}

function changeYear(delta) {
    if (!validYear(year.value)) { year.reportValidity(); return; }
    year.value = String(Math.max(1, Math.min(9998, Number(year.value) + delta)));
    page = 0;
    eventOffset = 0;
    load();
}

async function load() {
    if (!domain.value) {
        response = null;
        status.textContent = tr("no-domains", "No domains are available.");
        render();
        return;
    }
    if (!validYear(year.value)) { year.reportValidity(); return; }
    const request = ++generation;
    loading = true;
    response = null;
    render();
    status.classList.remove("error");
    status.textContent = tr("loading", "Loading...");
    const query = {domainId: domain.value, year: Number(year.value), page, size: 50};
    try {
        const result = await eventApi.annualAttendance({query});
        if (request !== generation) return;
        response = result;
        page = result.people.page;
        const url = new URL(location.href);
        url.search = new URLSearchParams({domainId: query.domainId, year: String(query.year)}).toString();
        history.replaceState(null, "", url);
        status.textContent = !result.events.length ? tr("no-events-in-year", "No visible events in this domain and year.")
            : !result.people.totalElements ? tr("no-guest-attendance", "No visible guest attendance. Events are shown below.")
                : tr("attendance-read-only", "Read-only overview. Totals count distinct visible events attended as a guest.");
    } catch (error) {
        if (request !== generation) return;
        response = null;
        status.classList.add("error");
        status.textContent = error.message || tr("attendance-load-failed", "Attendance could not be loaded.");
    } finally {
        if (request === generation) { loading = false; render(); }
    }
}

function cell(tag, text, className) {
    const node = document.createElement(tag);
    node.textContent = text;
    if (className) node.className = className;
    return node;
}

async function downloadCsv() {
    if (!response || exporting || loading) return;
    const selection = {domainId: response.domainId, year: response.year};
    const request = generation;
    exporting = true;
    render();
    try {
        const csv = await eventApi.annualAttendanceCsv({query: selection});
        if (generation !== request) return;
        const url = URL.createObjectURL(new Blob(["\ufeff", csv.replace(/^\ufeff/, "")], {type: "text/csv;charset=utf-8"}));
        const link = document.createElement("a");
        link.href = url;
        link.download = `attendance-${selection.year}-${selection.domainId}.csv`;
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 30000);
    } catch (error) {
        if (generation === request) {
            status.classList.add("error");
            status.textContent = error.message || tr("csv-download-failed", "CSV could not be downloaded.");
        }
    } finally { exporting = false; render(); }
}

function render() {
    table.replaceChildren();
    const events = response?.events || [];
    eventOffset = Math.max(0, Math.min(eventOffset, Math.max(0, Math.ceil(events.length / EVENT_WINDOW) - 1) * EVENT_WINDOW));
    const visible = events.slice(eventOffset, eventOffset + EVENT_WINDOW);
    const caption = document.createElement("caption");
    caption.textContent = `${tr("annual-attendance", "Annual attendance")} \u00b7 ${response?.year || year.value}`;
    table.appendChild(caption);
    const head = document.createElement("thead");
    const header = document.createElement("tr");
    for (const [label, name] of [[tr("person", "Person"), "attendance-name"], [tr("total", "Total"), "attendance-total"]]) {
        const node = cell("th", label, name); node.scope = "col"; header.appendChild(node);
    }
    for (const item of visible) {
        const node = cell("th", ""); node.scope = "col";
        const link = document.createElement("a");
        link.href = `/event.html?id=${encodeURIComponent(item.entityId)}`;
        link.textContent = `${item.eventDate} \u00b7 ${item.name || tr("event", "Event")}`;
        link.title = `${link.textContent} \u00b7 ${item.entityId}`;
        node.dataset.eventId = item.entityId;
        node.appendChild(link); header.appendChild(node);
    }
    head.appendChild(header); table.appendChild(head);
    const body = document.createElement("tbody");
    for (const person of response?.people.content || []) {
        const row = document.createElement("tr"); row.dataset.personId = person.entityId;
        const name = cell("th", "", "attendance-name"); name.scope = "row";
        const link = document.createElement("a");link.href = `/person.html?id=${encodeURIComponent(person.entityId)}`;
        link.textContent = person.displayName; link.title = `${person.displayName} \u00b7 ${person.entityId}`;
        name.appendChild(link);row.appendChild(name);
        row.appendChild(cell("td", String(person.total), "attendance-total"));
        const attended = new Set(person.attendedEventIds);
        for (const event of visible) {
            const node = cell("td", attended.has(event.entityId) ? "\u2713" : "");
            if (attended.has(event.entityId)) node.setAttribute("aria-label", tr("attended-as-guest", "Attended as a guest"));
            row.appendChild(node);
        }
        body.appendChild(row);
    }
    table.appendChild(body);
    byId("attendance-events-range").textContent = `${events.length ? eventOffset + 1 : 0}\u2013${Math.min(eventOffset + EVENT_WINDOW, events.length)} / ${events.length} ${tr("events", "events")}`;
    byId("attendance-people-range").textContent = `${response?.people.totalElements ? page * response.people.size + 1 : 0}\u2013${response ? Math.min((page + 1) * response.people.size, response.people.totalElements) : 0} / ${response?.people.totalElements || 0} ${tr("people", "people")}`;
    byId("attendance-events-previous").disabled = loading || eventOffset === 0;
    byId("attendance-events-next").disabled = loading || eventOffset + EVENT_WINDOW >= events.length;
    byId("attendance-people-previous").disabled = loading || page === 0;
    byId("attendance-people-next").disabled = loading || !response || page + 1 >= response.people.totalPages;
    byId("attendance-table-shell").setAttribute("aria-busy", String(loading));
    byId("attendance-download").disabled = loading || exporting || !response;
    byId("attendance-download").textContent = exporting ? tr("preparing-csv", "Preparing CSV…") : tr("download-csv", "Download CSV");
}
