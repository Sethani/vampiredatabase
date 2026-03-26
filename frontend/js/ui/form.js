import { populateSelect } from "/js/ui/select.js";

export function renderFields(root, fields, context = {}) {
    root.replaceChildren();

    for (const field of fields) {
        const label = document.createElement("label");
        label.className = field.width === "full" ? "field-full" : "";

        const labelText = document.createElement("span");
        labelText.textContent = field.label;
        label.appendChild(labelText);

        const input = createInput(field, context);
        input.name = field.name;

        if (field.placeholder) {
            input.placeholder = field.placeholder;
        }
        if (field.accept) {
            input.accept = field.accept;
        }
        if (field.required) {
            input.required = true;
        }

        label.appendChild(input);
        root.appendChild(label);
    }
}

export function populateFields(root, fields, values = {}, context = {}) {
    for (const field of fields) {
        const input = root.querySelector(`[name="${field.name}"]`);
        if (!input) {
            continue;
        }

        if (field.type === "select") {
            populateSelect(input, {
                placeholder: field.placeholder || "Choose an option",
                options: resolveOptions(field, context),
                value: normalizeValue(values[field.name])
            });
            continue;
        }

        if (field.type === "checkbox") {
            input.checked = Boolean(values[field.name]);
            continue;
        }

        if (field.type === "file") {
            input.value = "";
            continue;
        }

        input.value = normalizeValue(values[field.name]);
    }
}

export function readFields(root, fields) {
    const payload = {};

    for (const field of fields) {
        const input = root.querySelector(`[name="${field.name}"]`);
        if (!input) {
            continue;
        }

        if (field.type === "checkbox") {
            payload[field.name] = input.checked;
            continue;
        }

        if (field.type === "file") {
            payload[field.name] = input.files && input.files.length > 0 ? input.files[0] : null;
            continue;
        }

        const rawValue = input.value.trim();
        payload[field.name] = convertValue(rawValue, field);
    }

    return payload;
}

function createInput(field, context) {
    if (field.type === "select") {
        const select = document.createElement("select");
        populateSelect(select, {
            placeholder: field.placeholder || "Choose an option",
            options: resolveOptions(field, context)
        });
        return select;
    }

    if (field.type === "checkbox") {
        const input = document.createElement("input");
        input.type = "checkbox";
        input.value = "true";
        return input;
    }

    const input = document.createElement(field.type === "textarea" ? "textarea" : "input");
    if (field.type !== "textarea") {
        input.type = field.type || "text";
    }
    if (field.min != null) {
        input.min = String(field.min);
    }
    if (field.step != null) {
        input.step = String(field.step);
    }
    return input;
}

function resolveOptions(field, context) {
    if (typeof field.options === "function") {
        return field.options(context) || [];
    }
    return field.options || [];
}

function convertValue(rawValue, field) {
    if (rawValue === "") {
        return null;
    }

    if (field.type === "number") {
        return Number(rawValue);
    }

    return rawValue;
}

function normalizeValue(value) {
    return value == null ? "" : String(value);
}
