export function asSelectOptions(items, {
    valueKey = "id",
    labelKey = "displayName"
} = {}) {
    return items.map((item) => ({
        value: item?.[valueKey],
        label: item?.[labelKey] ?? String(item?.[valueKey] ?? "")
    }));
}

export function groupOptions(items, groupBy, {
    valueKey = "id",
    labelKey = "displayName",
    sortGroups = true
} = {}) {
    const groups = new Map();

    for (const item of items) {
        const label = groupBy(item) || "Other";
        if (!groups.has(label)) {
            groups.set(label, []);
        }
        groups.get(label).push({
            value: item?.[valueKey],
            label: item?.[labelKey] ?? String(item?.[valueKey] ?? "")
        });
    }

    const entries = [...groups.entries()].map(([label, options]) => ({ label, options }));
    return sortGroups ? entries.sort((left, right) => left.label.localeCompare(right.label)) : entries;
}

export function populateSelect(select, {
    placeholder = "",
    options = [],
    groups = [],
    multiple = false,
    value = null,
    values = []
} = {}) {
    select.replaceChildren();
    select.multiple = multiple;

    if (placeholder && !multiple) {
        const placeholderOption = document.createElement("option");
        placeholderOption.value = "";
        placeholderOption.textContent = placeholder;
        select.appendChild(placeholderOption);
    }

    if (groups.length > 0) {
        for (const group of groups) {
            const optGroup = document.createElement("optgroup");
            optGroup.label = group.label;
            for (const option of group.options || []) {
                optGroup.appendChild(createOption(option));
            }
            select.appendChild(optGroup);
        }
    } else {
        for (const option of options) {
            select.appendChild(createOption(option));
        }
    }

    const selectedValues = new Set(
        multiple
            ? values.map(String)
            : value == null || value === "" ? [] : [String(value)]
    );

    for (const option of select.querySelectorAll("option")) {
        option.selected = selectedValues.has(option.value);
    }

    return select;
}

export function createSelect(config = {}) {
    const select = document.createElement("select");
    return populateSelect(select, config);
}

export function selectedValues(select) {
    return [...select.selectedOptions]
        .map((option) => option.value)
        .filter(Boolean);
}

function createOption(option) {
    const element = document.createElement("option");
    element.value = option.value == null ? "" : String(option.value);
    element.textContent = option.label ?? element.value;
    element.disabled = Boolean(option.disabled);
    return element;
}
