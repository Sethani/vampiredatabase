export function formatDisplayLabel(value) {
    if (!value) {
        return "";
    }

    const text = String(value).trim();
    if (text.length === 0) {
        return "";
    }

    if (looksMachineLabel(text)) {
        return text
            .replace(/[_-]+/g, " ")
            .replace(/\s+/g, " ")
            .trim()
            .replace(/\b\w/g, (character) => character.toUpperCase());
    }

    return text;
}

function looksMachineLabel(value) {
    return value.includes("_") || value.includes("-");
}
