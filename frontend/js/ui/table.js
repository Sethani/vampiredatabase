export function renderTable(root, config) {
    root.replaceChildren(createTable(config));
    return root;
}

export function createTable({
    columns = [],
    rows = [],
    caption = "",
    emptyMessage = "No rows",
    className = "",
    onRowClick = null
}) {
    const wrapper = document.createElement("div");
    wrapper.className = ["data-table-shell", className].filter(Boolean).join(" ");

    const table = document.createElement("table");
    table.className = "data-table";

    if (caption) {
        const captionElement = document.createElement("caption");
        captionElement.textContent = caption;
        table.appendChild(captionElement);
    }

    const headerRow = document.createElement("tr");
    const visibleColumns = columns.filter((column) => !column.hidden);

    for (const column of visibleColumns) {
        const th = document.createElement("th");
        th.scope = "col";
        if (column.headerClassName) {
            th.className = column.headerClassName;
        }
        appendCellContent(th, renderHeader(column));
        headerRow.appendChild(th);
    }

    const thead = document.createElement("thead");
    thead.appendChild(headerRow);
    table.appendChild(thead);

    const tbody = document.createElement("tbody");

    if (rows.length === 0) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");
        cell.colSpan = Math.max(visibleColumns.length, 1);
        cell.className = "table-empty";
        cell.textContent = emptyMessage;
        row.appendChild(cell);
        tbody.appendChild(row);
    } else {
        rows.forEach((item, rowIndex) => {
            const row = document.createElement("tr");
            if (typeof onRowClick === "function") {
                row.classList.add("is-clickable");
                row.tabIndex = 0;
                row.addEventListener("click", (event) => {
                    if (isInteractiveTarget(event.target)) {
                        return;
                    }
                    void onRowClick(item, rowIndex, event);
                });
                row.addEventListener("keydown", (event) => {
                    if (event.key !== "Enter" && event.key !== " ") {
                        return;
                    }
                    if (isInteractiveTarget(event.target)) {
                        return;
                    }
                    event.preventDefault();
                    void onRowClick(item, rowIndex, event);
                });
            }
            for (const column of visibleColumns) {
                const cell = document.createElement("td");
                if (column.cellClassName) {
                    cell.className = column.cellClassName;
                }

                const rendered = renderCell(column, item, rowIndex);
                appendCellContent(cell, rendered);
                row.appendChild(cell);
            }
            tbody.appendChild(row);
        });
    }

    table.appendChild(tbody);
    wrapper.appendChild(table);
    return wrapper;
}

function renderHeader(column) {
    if (typeof column.headerRender === "function") {
        return column.headerRender(column);
    }

    return column.header || column.key || "";
}

function renderCell(column, item, rowIndex) {
    if (typeof column.render === "function") {
        return column.render(item, rowIndex);
    }

    if (typeof column.value === "function") {
        return column.value(item, rowIndex);
    }

    if (typeof column.key === "string" && column.key.length > 0) {
        return readPath(item, column.key);
    }

    return "";
}

function appendCellContent(cell, value) {
    if (value == null) {
        cell.textContent = "";
        return;
    }

    if (value instanceof Node) {
        cell.appendChild(value);
        return;
    }

    if (Array.isArray(value)) {
        cell.textContent = value.join(", ");
        return;
    }

    cell.textContent = String(value);
}

function isInteractiveTarget(target) {
    return target instanceof Element
        && Boolean(target.closest("a, button, input, select, textarea, summary, [role='button']"));
}

function readPath(item, path) {
    return path.split(".").reduce((current, segment) => current?.[segment], item);
}
