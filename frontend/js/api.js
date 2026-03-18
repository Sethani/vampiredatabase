import { getAccessToken, refreshAccessToken } from "/js/auth.js";

export async function apiFetch(path, options = {}) {
    const {
        auth = true,
        retryOnUnauthorized = true,
        headers = {},
        ...rest
    } = options;

    const requestHeaders = new Headers(headers);
    requestHeaders.set("Accept", "application/json");

    if (auth) {
        const token = getAccessToken();
        if (token) {
            requestHeaders.set("Authorization", `Bearer ${token}`);
        }
    }

    if (rest.body && !requestHeaders.has("Content-Type")) {
        requestHeaders.set("Content-Type", "application/json");
    }

    const response = await fetch(path, {
        credentials: "include",
        ...rest,
        headers: requestHeaders
    });

    if (response.status === 401 && auth && retryOnUnauthorized) {
        const refreshed = await refreshAccessToken();
        if (refreshed) {
            return apiFetch(path, { ...options, retryOnUnauthorized: false });
        }
    }

    if (!response.ok) {
        throw new Error(await readError(response));
    }

    if (response.status === 204) {
        return null;
    }

    const contentType = response.headers.get("Content-Type") || "";
    return contentType.includes("application/json") ? response.json() : response.text();
}

export function apiGet(path, options = {}) {
    return apiFetch(path, { method: "GET", ...options });
}

export function apiPost(path, body, options = {}) {
    return apiFetch(path, {
        method: "POST",
        body: body == null ? undefined : JSON.stringify(body),
        ...options
    });
}

async function readError(response) {
    const contentType = response.headers.get("Content-Type") || "";
    if (contentType.includes("application/json")) {
        const payload = await response.json();
        return payload.message || payload.error || JSON.stringify(payload);
    }

    return await response.text();
}
