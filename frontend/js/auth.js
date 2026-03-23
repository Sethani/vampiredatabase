const ACCESS_TOKEN_KEY = "vd.accessToken";

export function getAccessToken() {
    return window.sessionStorage.getItem(ACCESS_TOKEN_KEY);
}

export function setAccessToken(token) {
    if (token) {
        window.sessionStorage.setItem(ACCESS_TOKEN_KEY, token);
    } else {
        window.sessionStorage.removeItem(ACCESS_TOKEN_KEY);
    }
}

export async function login(credentials) {
    const response = await fetch("/api/auth/login", {
        method: "POST",
        credentials: "include",
        headers: {
            "Accept": "application/json",
            "Content-Type": "application/json"
        },
        body: JSON.stringify(credentials)
    });

    if (!response.ok) {
        throw new Error(await readErrorMessage(response));
    }

    const payload = await response.json();
    setAccessToken(payload.accessToken);
    return payload;
}

export async function refreshAccessToken() {
    const response = await fetch("/api/auth/refresh", {
        method: "POST",
        credentials: "include",
        headers: {
            "Accept": "application/json"
        }
    });

    if (!response.ok) {
        setAccessToken(null);
        return false;
    }

    const payload = await response.json();
    setAccessToken(payload.accessToken);
    return true;
}

export async function logout() {
    await fetch("/api/auth/logout", {
        method: "POST",
        credentials: "include",
        headers: {
            "Accept": "application/json"
        }
    });

    setAccessToken(null);
}

async function readErrorMessage(response) {
    const contentType = response.headers.get("content-type") || "";

    if (contentType.includes("application/json")) {
        const payload = await response.json().catch(() => null);
        if (payload?.message) {
            return payload.message;
        }
        if (payload?.error) {
            return payload.error;
        }
    }

    const text = await response.text();
    return text || `Request failed with status ${response.status}`;
}
