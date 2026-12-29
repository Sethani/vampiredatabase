import { referenceApi } from "/js/resources.js";

export const translate = async (translationKey, page, language = null) => {
    const response = await referenceApi.translations(translationKey, page, language);
    return response.translation;
};

export const loadTranslationsMap = async (
    page,
    hasMenu = false,
    language = null,
    requestOptions = {}
) => {
    const requests = [
        getTranslations("global", language, requestOptions),
        getTranslations(page, language, requestOptions)
    ];

    if (hasMenu) {
        requests.push(getTranslations("menu", language, requestOptions));
    }

    const results = await Promise.all(requests);

    const translationsByKey = new Map();

    for (const list of results) {
        for (const item of list) {
            translationsByKey.set(item.translationKey, item.translation);
        }
    }

    return translationsByKey;
};

export const translateLabel = (translationsByKey, translationKey, fallback = "") => {
    if (!translationKey) {
        return fallback;
    }
    return translationsByKey.get(translationKey) ?? fallback ?? translationKey;
};

export const translatePage = async (
    page,
    root = document,
    hasMenu = false,
    language = null,
    translationsByKey = null
) => {
    const resolvedTranslations =
        translationsByKey ?? await loadTranslationsMap(page, hasMenu, language);

    for (const element of root.querySelectorAll("[data-translation-key]")) {
        const key = element.dataset.translationKey;
        if (!key) continue;

        const translation = resolvedTranslations.get(key);
        if (translation == null) continue;

        element.textContent = translation;
    }

    for (const element of root.querySelectorAll("[data-translation-placeholder-key]")) {
        const key = element.dataset.translationPlaceholderKey;
        if (!key) continue;

        const translation = resolvedTranslations.get(key);
        if (translation == null) continue;

        element.placeholder = translation;
    }

    for (const element of root.querySelectorAll("[data-translation-aria-label-key]")) {
        const key = element.dataset.translationAriaLabelKey;
        if (!key) continue;

        const translation = resolvedTranslations.get(key);
        if (translation == null) continue;

        element.setAttribute("aria-label", translation);
    }

    for (const element of root.querySelectorAll("[data-translation-title-key]")) {
        const key = element.dataset.translationTitleKey;
        if (!key) continue;

        const translation = resolvedTranslations.get(key);
        if (translation == null) continue;

        element.title = translation;
    }

    return resolvedTranslations;
};

const cache = new Map();

async function getTranslations(page, language, requestOptions) {
    // A caller-owned signal/authorization policy must not reuse another request.
    if (Object.keys(requestOptions).length) {
        return referenceApi.pageTranslations(page, language, requestOptions);
    }
    const key = `${page}:${language ?? "default"}`;

    if (!cache.has(key)) {
        cache.set(key, referenceApi.pageTranslations(page, language));
    }

    return cache.get(key);
}
