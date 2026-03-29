export const MAX_BOON_SORT_RULES = 3;
export const DEFAULT_BOON_SORT = "status:asc,grantedAt:desc,debtor:asc";

export const DEFAULT_BOON_SORT_RULES = [
    { field: "status", direction: "asc" },
    { field: "grantedAt", direction: "desc" },
    { field: "debtor", direction: "asc" }
];

export const BOON_SORT_FIELDS = [
    { value: "status", labelKey: "boon-sort-field-status", fallback: "Status" },
    { value: "type", labelKey: "boon-sort-field-type", fallback: "Boon" },
    { value: "debtor", labelKey: "boon-sort-field-debtor", fallback: "Debtor" },
    { value: "creditor", labelKey: "boon-sort-field-creditor", fallback: "Creditor" },
    { value: "grantedAt", labelKey: "boon-sort-field-granted-at", fallback: "Granted at" },
    { value: "fulfilledAt", labelKey: "boon-sort-field-fulfilled-at", fallback: "Fulfilled at" },
    { value: "size", labelKey: "boon-sort-field-size", fallback: "Size" }
];

export const BOON_SORT_DIRECTIONS = [
    { value: "asc", labelKey: "boon-sort-direction-asc", fallback: "Ascending" },
    { value: "desc", labelKey: "boon-sort-direction-desc", fallback: "Descending" }
];

export function defaultBoonSortRules() {
    return DEFAULT_BOON_SORT_RULES.map((rule) => ({ ...rule }));
}

export function normalizeBoonSortRules(value) {
    const candidates = Array.isArray(value) ? value : [];
    const normalized = candidates
        .map((rule) => ({
            field: normalizeField(rule?.field),
            direction: normalizeDirection(rule?.direction)
        }))
        .filter((rule) => Boolean(rule.field))
        .slice(0, MAX_BOON_SORT_RULES);

    return normalized.length ? normalized : defaultBoonSortRules();
}

export function serializeBoonSortRules(value) {
    return normalizeBoonSortRules(value)
        .map((rule) => `${rule.field}:${rule.direction}`)
        .join(",");
}

export function sortBoons(boons, sort = DEFAULT_BOON_SORT) {
    const rules = String(sort || "").includes(":")
        ? normalizeBoonSortRules(
            String(sort)
                .split(",")
                .map((rule) => {
                    const [field, direction = "asc"] = rule.split(":");
                    return { field, direction };
                })
        )
        : defaultBoonSortRules();

    return [...(Array.isArray(boons) ? boons : [])].sort((left, right) => compareByRules(left, right, rules));
}

export function summarizeBoonSortRules(value, t, translateLabel) {
    return normalizeBoonSortRules(value)
        .map((rule) => `${fieldLabel(rule.field, t, translateLabel)} ${directionLabel(rule.direction, t, translateLabel)}`)
        .join(" • ");
}

export function boonSortFieldOptions(t, translateLabel) {
    return BOON_SORT_FIELDS.map((field) => ({
        value: field.value,
        label: translateLabel(t, field.labelKey, field.fallback)
    }));
}

export function boonSortDirectionOptions(t, translateLabel) {
    return BOON_SORT_DIRECTIONS.map((direction) => ({
        value: direction.value,
        label: translateLabel(t, direction.labelKey, direction.fallback)
    }));
}

function fieldLabel(value, t, translateLabel) {
    const field = BOON_SORT_FIELDS.find((entry) => entry.value === value);
    return translateLabel(t, field?.labelKey || "boon-sort-field", field?.fallback || "Field");
}

function directionLabel(value, t, translateLabel) {
    const direction = BOON_SORT_DIRECTIONS.find((entry) => entry.value === value);
    return translateLabel(t, direction?.labelKey || "boon-sort-direction", direction?.fallback || "Ascending");
}

function normalizeField(value) {
    return BOON_SORT_FIELDS.some((field) => field.value === value) ? value : "";
}

function normalizeDirection(value) {
    return value === "desc" ? "desc" : "asc";
}

function compareByRules(left, right, rules) {
    for (const rule of rules) {
        const result = compareRule(left, right, rule);
        if (result !== 0) {
            return result;
        }
    }
    return 0;
}

function compareRule(left, right, rule) {
    const result = compareValue(valueForField(left, rule.field), valueForField(right, rule.field));
    return rule.direction === "desc" ? -result : result;
}

function valueForField(item, field) {
    switch (field) {
        case "status":
            return item?.boon?.fulfilledAt ? 1 : 0;
        case "type":
            return String(item?.indexBoon?.name || "");
        case "debtor":
            return String(item?.debtor?.displayName || "");
        case "creditor":
            return String(item?.creditor?.displayName || "");
        case "grantedAt":
            return item?.boon?.grantedAt || "";
        case "fulfilledAt":
            return item?.boon?.fulfilledAt || "";
        case "size":
            return Number(item?.indexBoon?.size || 0);
        default:
            return "";
    }
}

function compareValue(left, right) {
    if (typeof left === "number" || typeof right === "number") {
        return Number(left || 0) - Number(right || 0);
    }
    return String(left || "").localeCompare(String(right || ""), undefined, { sensitivity: "base" });
}
