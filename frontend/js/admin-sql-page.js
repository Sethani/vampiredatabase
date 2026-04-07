import { initializeShell } from "/js/app-shell.js";
import { guardPage } from "/js/page-guard.js";
import { adminApi } from "/js/resources.js";

const form = document.getElementById("sql-diagnostics-form");
const input = document.getElementById("sql-diagnostics-input");
const dryRunCheckbox = document.getElementById("sql-diagnostics-dry-run");
const submitButton = document.getElementById("sql-diagnostics-submit");
const statusRoot = document.getElementById("sql-diagnostics-status");
const metaRoot = document.getElementById("sql-diagnostics-meta");
const resultRoot = document.getElementById("sql-diagnostics-result");

await guardPage();
await initializeShell();

form?.addEventListener("submit", (event) => {
    event.preventDefault();
    void runQuery();
});

async function runQuery() {
    const sql = input?.value?.trim() || "";
    if (!sql) {
        setStatus("Enter a SQL query first.", true);
        return;
    }
    const mutating = isMutatingSql(sql);
    const dryRun = Boolean(dryRunCheckbox?.checked);
    const confirmMutating = !mutating || window.confirm(
        dryRun
            ? "Run this mutating SQL as a dry run? The statement will execute inside a transaction and be rolled back."
            : "Run this mutating SQL against the live database? This will commit if it succeeds."
    );
    if (!confirmMutating) {
        setStatus("Query canceled.");
        return;
    }

    setBusy(true);
    setStatus(mutating && dryRun ? "Running dry run..." : "Running query...");
    metaRoot.textContent = "Waiting for response...";

    try {
        const result = await adminApi.runSql({
            sql,
            dryRun,
            confirmMutating
        });
        renderResult(result);
        setStatus(buildStatusMessage(result));
    } catch (error) {
        metaRoot.textContent = "Query failed.";
        resultRoot.replaceChildren(renderMessage(error.message || "Query failed."));
        setStatus(error.message || "Query failed.", true);
    } finally {
        setBusy(false);
    }
}

function renderResult(result) {
    const columns = Array.isArray(result?.columns) ? result.columns : [];
    const rows = Array.isArray(result?.rows) ? result.rows : [];
    const statementType = String(result?.statementType || "unknown").toUpperCase();
    const modeLabel = result?.mutating
        ? (result?.dryRun ? "dry run" : "committed")
        : "read-only";
    metaRoot.textContent = `${statementType} • ${modeLabel} • ${result?.rowCount ?? rows.length} row(s) in ${result?.durationMs ?? 0} ms${result?.truncated ? " (truncated)" : ""}`;

    if (columns.length === 0) {
        resultRoot.replaceChildren(renderMessage(`Statement completed. Affected rows: ${result?.rowCount ?? 0}.`));
        return;
    }

    if (rows.length === 0) {
        resultRoot.replaceChildren(renderMessage("The query returned zero rows."));
        return;
    }

    const shell = document.createElement("div");
    shell.className = "data-table-shell";

    const table = document.createElement("table");
    table.className = "data-table";

    const thead = document.createElement("thead");
    const headRow = document.createElement("tr");
    for (const column of columns) {
        const th = document.createElement("th");
        th.textContent = column;
        headRow.appendChild(th);
    }
    thead.appendChild(headRow);
    table.appendChild(thead);

    const tbody = document.createElement("tbody");
    for (const row of rows) {
        const tr = document.createElement("tr");
        for (const column of columns) {
            const td = document.createElement("td");
            td.textContent = formatCell(row?.[column]);
            tr.appendChild(td);
        }
        tbody.appendChild(tr);
    }
    table.appendChild(tbody);
    shell.appendChild(table);
    resultRoot.replaceChildren(shell);
}

function formatCell(value) {
    if (value == null) {
        return "";
    }
    if (typeof value === "object") {
        return JSON.stringify(value);
    }
    return String(value);
}

function renderMessage(message) {
    const hint = document.createElement("p");
    hint.className = "hint";
    hint.textContent = message;
    return hint;
}

function buildStatusMessage(result) {
    if (result?.mutating && result?.dryRun) {
        return result?.truncated
            ? "Dry run complete. Results were truncated and no changes were committed."
            : "Dry run complete. No changes were committed.";
    }
    return result?.truncated ? "Query complete. Results were truncated." : "Query complete.";
}

function isMutatingSql(sql) {
    const normalized = normalizeSql(sql);
    if (!normalized) {
        return false;
    }
    const first = normalized.split(" ", 1)[0];
    if (first === "insert" || first === "update" || first === "delete") {
        return true;
    }
    if (first !== "with") {
        return false;
    }
    return /\b(insert|update|delete)\b/.test(normalized);
}

function normalizeSql(sql) {
    return String(sql || "")
        .replace(/\/\*[\s\S]*?\*\//g, " ")
        .replace(/--.*$/gm, " ")
        .replace(/'(?:''|[^'])*'/g, " ? ")
        .replace(/\s+/g, " ")
        .trim()
        .toLowerCase();
}

function setStatus(message, isError = false) {
    statusRoot.textContent = message;
    statusRoot.classList.toggle("error", Boolean(isError));
}

function setBusy(busy) {
    submitButton.disabled = busy;
    submitButton.textContent = busy ? "Running..." : "Run query";
    input.disabled = busy;
    if (dryRunCheckbox) {
        dryRunCheckbox.disabled = busy;
    }
}
