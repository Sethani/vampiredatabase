import { userApi } from "/js/resources.js";

const DEFAULT_THEME = "business";
const THEME_LINK_ID = "theme-stylesheet";

export function applyAnonymousTheme() {
    applyTheme(DEFAULT_THEME);
}

export async function syncThemeForUser(user) {
    if (!user?.id) {
        applyTheme(DEFAULT_THEME);
        return null;
    }

    if (user.stylesheet) {
        const currentTheme = normalizeTheme(user.stylesheet);
        applyTheme(currentTheme);
        writeCachedTheme(user.id, currentTheme);
    }

    const cachedTheme = readCachedTheme(user.id);
    if (cachedTheme) {
        applyTheme(cachedTheme);
    } else {
        applyTheme(DEFAULT_THEME);
    }

    try {
        const profile = await userApi.get(user.id);
        const theme = normalizeTheme(profile.stylesheet);
        applyTheme(theme);
        writeCachedTheme(user.id, theme);
        return profile;
    } catch {
        applyTheme(cachedTheme || DEFAULT_THEME);
        return null;
    }
}

export async function saveThemePreference(profile, theme) {
    return saveUserPreferences(profile, {
        stylesheet: normalizeTheme(theme)
    });
}

export async function saveUserPreferences(profile, updates) {
    const normalizedTheme = normalizeTheme(updates?.stylesheet ?? profile.stylesheet);
    const updatedProfile = await userApi.replace(profile.id, {
        username: profile.username,
        displayName: profile.displayName,
        email: profile.email,
        languageId: updates?.languageId ?? profile.languageId,
        escapeWebsite: profile.escapeWebsite,
        stylesheet: normalizedTheme
    });

    applyTheme(normalizedTheme);
    writeCachedTheme(profile.id, normalizedTheme);
    return updatedProfile;
}

export function normalizeTheme(value) {
    const normalized = String(value || "").trim().toLowerCase();
    return normalized === "warm" ? "warm" : DEFAULT_THEME;
}

function applyTheme(theme) {
    const link = document.getElementById(THEME_LINK_ID);
    if (!link) {
        return;
    }

    const normalizedTheme = normalizeTheme(theme);
    if (link.getAttribute("href") !== `/css/theme-${normalizedTheme}.css`) {
        link.setAttribute("href", `/css/theme-${normalizedTheme}.css`);
    }
    document.documentElement.dataset.theme = normalizedTheme;
}

function readCachedTheme(userId) {
    try {
        return normalizeTheme(window.localStorage.getItem(cacheKey(userId)));
    } catch {
        return null;
    }
}

function writeCachedTheme(userId, theme) {
    try {
        window.localStorage.setItem(cacheKey(userId), normalizeTheme(theme));
    } catch {
        // Ignore storage failures.
    }
}

function cacheKey(userId) {
    return `vd.theme.${userId}`;
}
