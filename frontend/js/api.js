import { getAccessToken, refreshAccessToken } from "/js/auth.js";

export class ApiError extends Error {
    constructor(message, { status, payload, path } = {}) {
        super(message);
        this.name = "ApiError";
        this.status = status;
        this.payload = payload;
        this.path = path;
    }
}

export async function apiFetch(path, options = {}) {
    const {
        auth = true,
        retryOnUnauthorized = true,
        query,
        body,
        headers = {},
        ...rest
    } = options;

    const requestPath = withQuery(path, query);
    const requestHeaders = new Headers(headers);
    if (!requestHeaders.has("Accept")) requestHeaders.set("Accept", "application/json");

    if (auth) {
        const token = getAccessToken();
        if (token) {
            requestHeaders.set("Authorization", `Bearer ${token}`);
        }
    }

    const requestBody = serializeBody(body, requestHeaders);

    // The browser must add the multipart boundary for FormData uploads.
    if (requestBody && !(requestBody instanceof FormData) && !requestHeaders.has("Content-Type")) {
        requestHeaders.set("Content-Type", "application/json");
    }

    const response = await fetch(requestPath, {
        credentials: "include",
        ...rest,
        body: requestBody,
        headers: requestHeaders
    });

    if (response.status === 401 && auth && retryOnUnauthorized) {
        const refreshed = await refreshAccessToken();
        if (refreshed) {
            return apiFetch(path, { ...options, retryOnUnauthorized: false });
        }
    }

    if (!response.ok) {
        await readError(response, requestPath);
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
        body,
        ...options
    });
}

export function apiPut(path, body, options = {}) {
    return apiFetch(path, {
        method: "PUT",
        body,
        ...options
    });
}

export function apiDelete(path, options = {}) {
    return apiFetch(path, {
        method: "DELETE",
        ...options
    });
}

export function createRestResource(basePath) {
    return {
        list(options = {}) {
            return apiGet(basePath, options);
        },
        get(id, options = {}) {
            return apiGet(`${basePath}/${encodeURIComponent(id)}`, options);
        },
        create(payload, options = {}) {
            return apiPost(basePath, payload, options);
        },
        replace(id, payload, options = {}) {
            return apiPut(`${basePath}/${encodeURIComponent(id)}`, payload, options);
        },
        remove(id, options = {}) {
            return apiDelete(`${basePath}/${encodeURIComponent(id)}`, options);
        }
    };
}

function withQuery(path, query) {
    if (!query || Object.keys(query).length === 0) {
        return path;
    }

    const url = new URL(path, window.location.origin);

    for (const [key, value] of Object.entries(query)) {
        if (value == null || value === "") {
            continue;
        }

        if (Array.isArray(value)) {
            for (const item of value) {
                if (item != null && item !== "") {
                    url.searchParams.append(key, String(item));
                }
            }
            continue;
        }

        url.searchParams.set(key, String(value));
    }

    return `${url.pathname}${url.search}`;
}

function serializeBody(body, headers) {
    if (body == null) {
        return undefined;
    }

    if (body instanceof FormData || body instanceof URLSearchParams || typeof body === "string" || body instanceof Blob) {
        return body;
    }

    if (!headers.has("Content-Type")) {
        headers.set("Content-Type", "application/json");
    }

    return JSON.stringify(body);
}

async function readError(response, path) {
    const contentType = response.headers.get("Content-Type") || "";
    if (contentType.includes("application/json")) {
        const payload = await response.json();
        throw new ApiError(payload.message || payload.error || JSON.stringify(payload), {
            status: response.status,
            payload,
            path
        });
    }

    const message = await response.text();
    throw new ApiError(message || response.statusText, {
        status: response.status,
        payload: null,
        path
    });
}
