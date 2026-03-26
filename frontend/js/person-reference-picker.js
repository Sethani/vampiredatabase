import { referenceApi } from "/js/resources.js";
import { translateLabel } from "/js/translation-site.js";

export function createPersonReferencePicker({
    t,
    select,
    selectedId = "",
    selectedLabel = "",
    defaultOptions = [],
    selectLabelKey = "select-person",
    selectLabelFallback = "Select a person",
    searchLabelKey = "search-person",
    searchLabelFallback = "Search person",
    matchesLabelKey = "matches",
    matchesLabelFallback = "Matches",
    searchButtonKey = "search",
    searchButtonFallback = "Search",
    clearButtonKey = "clear",
    clearButtonFallback = "Clear",
    noMatchesKey = "no-matches-found",
    noMatchesFallback = "No matches found.",
    searchLimit = 20,
    onChange = () => {}
}) {
    const state = {
        selectedId: selectedId || "",
        selectedLabel: selectedLabel || "",
        searchText: selectedLabel || "",
        options: dedupeOptions(defaultOptions, selectedId, selectedLabel)
    };

    const container = document.createElement("div");
    container.className = "stack";

    const primaryLabel = document.createElement("label");
    const primaryText = document.createElement("span");
    primaryText.textContent = translateLabel(t, selectLabelKey, selectLabelFallback);
    primaryLabel.appendChild(primaryText);

    const primarySelect = select;
    primarySelect.addEventListener("change", () => {
        const selected = state.options.find((option) => option.id === primarySelect.value);
        state.selectedId = selected?.id || "";
        state.selectedLabel = selected?.displayName || "";
        if (selected) {
            state.searchText = selected.displayName || "";
        }
        onChange(state.selectedId, state.selectedLabel);
        sync();
    });
    primaryLabel.appendChild(primarySelect);
    container.appendChild(primaryLabel);

    const searchLabel = document.createElement("label");
    const searchText = document.createElement("span");
    searchText.textContent = translateLabel(t, searchLabelKey, searchLabelFallback);
    searchLabel.appendChild(searchText);

    const searchInput = document.createElement("input");
    searchInput.type = "text";
    searchInput.addEventListener("input", () => {
        state.searchText = searchInput.value;
    });
    searchLabel.appendChild(searchInput);
    container.appendChild(searchLabel);

    const actions = document.createElement("div");
    actions.className = "toolbar";

    const searchButton = document.createElement("button");
    searchButton.type = "button";
    searchButton.textContent = translateLabel(t, searchButtonKey, searchButtonFallback);
    searchButton.addEventListener("click", async () => {
        const query = state.searchText.trim();
        const results = await referenceApi.people(query, searchLimit).catch(() => []);
        state.options = dedupeOptions(results, state.selectedId, state.selectedLabel);
        sync();
    });
    actions.appendChild(searchButton);

    const clearButton = document.createElement("button");
    clearButton.type = "button";
    clearButton.textContent = translateLabel(t, clearButtonKey, clearButtonFallback);
    clearButton.addEventListener("click", () => {
        state.selectedId = "";
        state.selectedLabel = "";
        state.searchText = "";
        state.options = dedupeOptions(defaultOptions);
        onChange("", "");
        sync();
    });
    actions.appendChild(clearButton);
    container.appendChild(actions);

    const matchesLabel = document.createElement("label");
    const matchesText = document.createElement("span");
    matchesText.textContent = translateLabel(t, matchesLabelKey, matchesLabelFallback);
    matchesLabel.appendChild(matchesText);

    const matchesSelect = document.createElement("select");
    matchesSelect.addEventListener("change", () => {
        const selected = state.options.find((option) => option.id === matchesSelect.value);
        state.selectedId = selected?.id || "";
        state.selectedLabel = selected?.displayName || "";
        if (selected) {
            state.searchText = selected.displayName || "";
        }
        onChange(state.selectedId, state.selectedLabel);
        sync();
    });
    matchesLabel.appendChild(matchesSelect);
    container.appendChild(matchesLabel);

    const noMatchesHint = document.createElement("p");
    noMatchesHint.className = "hint";
    noMatchesHint.textContent = translateLabel(t, noMatchesKey, noMatchesFallback);
    container.appendChild(noMatchesHint);

    function sync() {
        searchInput.value = state.searchText;

        populateSelect(primarySelect, state.options, translateLabel(t, selectLabelKey, selectLabelFallback), state.selectedId);
        populateSelect(matchesSelect, state.options, translateLabel(t, selectLabelKey, selectLabelFallback), state.selectedId);

        matchesLabel.hidden = state.options.length === 0;
        noMatchesHint.hidden = state.options.length !== 0;
    }

    sync();
    return {
        container,
        setSelected(value, label = "") {
            state.selectedId = value || "";
            state.selectedLabel = label || "";
            if (label) {
                state.searchText = label;
            }
            state.options = dedupeOptions(state.options, state.selectedId, state.selectedLabel);
            sync();
        }
    };
}

function populateSelect(select, options, emptyLabel, selectedId) {
    select.replaceChildren();
    select.appendChild(new Option(emptyLabel, ""));
    options.forEach((option) => {
        select.appendChild(new Option(option.displayName || option.name || option.id, option.id, false, option.id === selectedId));
    });
    select.value = selectedId || "";
}

function dedupeOptions(options, selectedId = "", selectedLabel = "") {
    const unique = new Map();
    (options || []).forEach((option) => {
        if (option?.id) {
            unique.set(option.id, {
                id: option.id,
                displayName: option.displayName || option.name || option.id
            });
        }
    });

    if (selectedId) {
        unique.set(selectedId, {
            id: selectedId,
            displayName: selectedLabel || unique.get(selectedId)?.displayName || selectedId
        });
    }

    return [...unique.values()].sort((left, right) => left.displayName.localeCompare(right.displayName));
}
