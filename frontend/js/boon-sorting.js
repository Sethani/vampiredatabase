import { derivePersonDisplayLabel, formatDisplayLabel } from "/js/labels.js";

export const DEFAULT_BOON_SORT = "open-size-date";

export function sortBoons(boons, mode = DEFAULT_BOON_SORT) {
    const comparator = comparatorFor(mode);
    return [...(Array.isArray(boons) ? boons : [])]
        .map((item, index) => ({ item, index }))
        .sort((left, right) => {
            const compared = comparator(left.item, right.item);
            return compared !== 0 ? compared : left.index - right.index;
        })
        .map(({ item }) => item);
}

export function boonSortOptions(t, translateLabel) {
    return [
        {
            value: DEFAULT_BOON_SORT,
            label: translateLabel(t, "boon-sort-open-size-date", "Open first, then size and granted date")
        },
        {
            value: "granted-newest",
            label: translateLabel(t, "boon-sort-granted-newest", "Granted date, newest first")
        },
        {
            value: "granted-oldest",
            label: translateLabel(t, "boon-sort-granted-oldest", "Granted date, oldest first")
        },
        {
            value: "size-largest",
            label: translateLabel(t, "boon-sort-size-largest", "Boon size, largest first")
        },
        {
            value: "size-smallest",
            label: translateLabel(t, "boon-sort-size-smallest", "Boon size, smallest first")
        },
        {
            value: "type-az",
            label: translateLabel(t, "boon-sort-type-az", "Boon type, A to Z")
        },
        {
            value: "type-za",
            label: translateLabel(t, "boon-sort-type-za", "Boon type, Z to A")
        },
        {
            value: "fulfilled-recent",
            label: translateLabel(t, "boon-sort-fulfilled-recent", "Fulfilled state, recently fulfilled first")
        }
    ];
}

function comparatorFor(mode) {
    switch (mode) {
        case "granted-newest":
            return chain(compareGrantedAtDesc, compareTypeAsc, comparePeopleAsc);
        case "granted-oldest":
            return chain(compareGrantedAtAsc, compareTypeAsc, comparePeopleAsc);
        case "size-largest":
            return chain(compareSizeDesc, compareTypeAsc, compareGrantedAtDesc, comparePeopleAsc);
        case "size-smallest":
            return chain(compareSizeAsc, compareTypeAsc, compareGrantedAtDesc, comparePeopleAsc);
        case "type-za":
            return chain(compareTypeDesc, compareSizeDesc, compareGrantedAtDesc, comparePeopleAsc);
        case "fulfilled-recent":
            return chain(compareFulfillmentRecent, compareSizeDesc, compareGrantedAtDesc, compareTypeAsc, comparePeopleAsc);
        case "type-az":
            return chain(compareTypeAsc, compareSizeDesc, compareGrantedAtDesc, comparePeopleAsc);
        case DEFAULT_BOON_SORT:
        default:
            return chain(compareOpenFirst, compareSizeDesc, compareTypeAsc, compareGrantedAtDesc, comparePeopleAsc);
    }
}

function chain(...comparators) {
    return (left, right) => {
        for (const comparator of comparators) {
            const result = comparator(left, right);
            if (result !== 0) {
                return result;
            }
        }
        return 0;
    };
}

function compareOpenFirst(left, right) {
    return fulfillmentRank(left) - fulfillmentRank(right);
}

function compareFulfillmentRecent(left, right) {
    const fulfilledComparison = fulfillmentRank(right) - fulfillmentRank(left);
    if (fulfilledComparison !== 0) {
        return fulfilledComparison;
    }
    return compareDateDesc(left?.boon?.fulfilledAt, right?.boon?.fulfilledAt);
}

function compareSizeDesc(left, right) {
    return numberValue(right?.indexBoon?.size) - numberValue(left?.indexBoon?.size);
}

function compareSizeAsc(left, right) {
    return numberValue(left?.indexBoon?.size) - numberValue(right?.indexBoon?.size);
}

function compareTypeAsc(left, right) {
    return typeLabel(left).localeCompare(typeLabel(right), undefined, { sensitivity: "base" });
}

function compareTypeDesc(left, right) {
    return typeLabel(right).localeCompare(typeLabel(left), undefined, { sensitivity: "base" });
}

function compareGrantedAtDesc(left, right) {
    return compareDateDesc(left?.boon?.grantedAt, right?.boon?.grantedAt);
}

function compareGrantedAtAsc(left, right) {
    return compareDateAsc(left?.boon?.grantedAt, right?.boon?.grantedAt);
}

function comparePeopleAsc(left, right) {
    const debtorComparison = personLabel(left?.debtor).localeCompare(personLabel(right?.debtor), undefined, { sensitivity: "base" });
    if (debtorComparison !== 0) {
        return debtorComparison;
    }
    return personLabel(left?.creditor).localeCompare(personLabel(right?.creditor), undefined, { sensitivity: "base" });
}

function compareDateDesc(left, right) {
    return epochValue(right) - epochValue(left);
}

function compareDateAsc(left, right) {
    return epochValue(left) - epochValue(right);
}

function fulfillmentRank(item) {
    return item?.boon?.fulfilledAt ? 1 : 0;
}

function numberValue(value) {
    return Number.isFinite(Number(value)) ? Number(value) : 0;
}

function epochValue(value) {
    const epoch = value ? Date.parse(value) : Number.NaN;
    return Number.isFinite(epoch) ? epoch : 0;
}

function typeLabel(item) {
    return formatDisplayLabel(item?.indexBoon?.name || "");
}

function personLabel(person) {
    return derivePersonDisplayLabel(person, "Person");
}
