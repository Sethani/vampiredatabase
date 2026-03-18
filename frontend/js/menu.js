const BASE_ITEMS = [
    { href: "/", label: "Home", page: "home" },
    { href: "/login.html", label: "Login", page: "login", anonymousOnly: true },
    { href: "/protected.html", label: "Protected", page: "protected", permission: "app:read" },
    { href: "/q/swagger-ui", label: "Swagger", page: "swagger", external: true }
];

export function buildMenu(user, currentPage) {
    return BASE_ITEMS.filter((item) => {
        if (item.anonymousOnly) {
            return !user;
        }

        if (!item.permission) {
            return true;
        }

        return user?.permissions?.includes(item.permission);
    }).map((item) => ({
        ...item,
        active: !item.external && item.page === currentPage
    }));
}
