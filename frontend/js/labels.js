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

export function derivePersonDisplayLabel(person, fallback = "Person") {
    if (!person) {
        return fallback;
    }

    const nestedPerson = person.person;
    if (nestedPerson?.displayName && String(nestedPerson.displayName).trim()) {
        return nestedPerson.displayName;
    }

    if (person.displayName && String(person.displayName).trim()) {
        return person.displayName;
    }

    const infos = Array.isArray(person.infos)
        ? person.infos
        : Array.isArray(nestedPerson?.infos)
            ? nestedPerson.infos
            : [];
    const baseInfos = infos
        .filter((info) => resolveInfoBaseInfo(info) && resolveInfoValue(info))
        .sort((left, right) => {
            const leftOrder = resolveInfoViewOrder(left);
            const rightOrder = resolveInfoViewOrder(right);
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

export function resolvePersonReferenceId(person) {
    return person?.entityId || person?.id || person?.person?.entityId || person?.person?.id || "";
}

function resolveInfoBaseInfo(info) {
    if (info?.indexInfo?.baseInfo != null) {
        return Boolean(info.indexInfo.baseInfo);
    }
    return false;
}

function resolveInfoViewOrder(info) {
    return info?.indexInfo?.viewOrder ?? Number.MAX_SAFE_INTEGER;
}

function resolveInfoIndexId(info) {
    return info?.indexId || info?.info?.indexId || "";
}

function resolveInfoValue(info) {
    return info?.value || info?.info?.value || "";
}

function looksMachineLabel(value) {
    return value.includes("_") || value.includes("-");
}
