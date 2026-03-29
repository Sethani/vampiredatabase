import { referenceApi } from "/js/resources.js";
import { formatDisplayLabel } from "/js/labels.js";

export async function buildMenu(user, currentPage) {
    if (!user) {
        return [
            {
                type: "link",
                href: "/login.html",
                label: "Login",
                translationKey: "login",
                icon: "person",
                active: currentPage === "login"
            }
        ];
    }

    const items = [
        {
            type: "link",
            href: "/",
            label: "All People",
            translationKey: "all-people",
            icon: "home",
            active: currentPage === "home"
        },
        {
            type: "link",
            href: "/boons.html",
            label: "Boons",
            translationKey: "boons",
            icon: "boon",
            active: currentPage === "boons"
        },
        {
            type: "link",
            href: "/events.html",
            label: "Events",
            translationKey: "events",
            icon: "event",
            active: currentPage === "events"
        }
    ];
    const isAdmin = user.permissions?.includes("Admin");
    const isDeveloper = user.permissions?.includes("Developer");
    const canEditPeople = user.permissions?.includes("Write") || isAdmin;
    const canEditEvents = user.permissions?.includes("Keeper") || isAdmin;

    if (user.active) {
        const categories = await referenceApi.categories().catch(() => []);
        const visibleMenuCategories = categories.filter((category) => category.menu !== false);
        const categoryMenus = await Promise.all(
            visibleMenuCategories.map(async (category) => ({
                type: "dropdown",
                label: formatDisplayLabel(category.displayName),
                children: (await referenceApi.categoryTags(category.id).catch(() => []))
                    .map((tag) => ({
                        type: "link",
                        href: `/?categoryId=${encodeURIComponent(category.id)}&tagIndexId=${encodeURIComponent(tag.id)}`,
                        label: formatDisplayLabel(tag.displayName),
                        active: false
                    }))
            }))
        );
        const categoryChildren = categoryMenus.filter((category) => category.children.length > 0);

        if (categoryChildren.length > 0) {
            items.push({
                type: "dropdown",
                label: "Categories",
                translationKey: "categories",
                icon: "folder",
                children: categoryChildren
            });
        }
    }

    if (isAdmin || isDeveloper) {
        const adminChildren = [
            {
                type: "link",
                href: "/admin-translations.html",
                label: "Translations",
                translationKey: "translations",
                icon: "settings",
                active: currentPage === "admin-translations"
            },
        ];

        if (isDeveloper) {
            adminChildren.push({
                type: "link",
                href: "/admin-sql.html",
                label: "SQL Diagnostics",
                icon: "view",
                active: currentPage === "admin-sql"
            });
        }

        if (isAdmin) {
            adminChildren.unshift(
                {
                    type: "link",
                    href: "/admin-users.html",
                    label: "Users",
                    translationKey: "users",
                    icon: "person",
                    active: currentPage === "admin-users"
                },
                {
                    type: "link",
                    href: "/admin-indexes.html",
                    label: "Indexes",
                    translationKey: "indexes",
                    icon: "settings",
                    active: currentPage === "admin-indexes"
                },
                {
                    type: "link",
                    href: "/q/swagger-ui",
                    label: "Swagger",
                    translationKey: "swagger",
                    icon: "view",
                    external: true,
                    active: false
                }
            );
        }

        items.push({
            type: "dropdown",
            label: isAdmin ? "Admin" : "Developer",
            translationKey: isAdmin ? "admin" : "developer",
            icon: "settings",
            children: adminChildren
        });
    }

    const userChildren = [
        {
            type: "link",
            href: "/me.html",
            label: "My Profile",
            translationKey: "my-profile",
            icon: "person",
            active: currentPage === "me"
        }
    ];

    if (canEditPeople) {
        userChildren.push({
            type: "link",
            href: "/person-editor.html",
            label: "Create Person",
            translationKey: "create-person",
            icon: "create",
            active: currentPage === "person-editor"
        });
    }

    if (canEditEvents) {
        userChildren.push({
            type: "link",
            href: "/boon-editor.html",
            label: "Create Boon",
            translationKey: "create-boon",
            icon: "boon",
            active: currentPage === "boon-editor"
        });
        userChildren.push({
            type: "link",
            href: user.personEntityId
                ? `/event-editor.html?personId=${encodeURIComponent(user.personEntityId)}`
                : "/event-editor.html",
            label: "Create Event",
            translationKey: "create-event",
            icon: "event",
            active: currentPage === "event-editor"
        });
    }

    if (user.personEntityId) {
        userChildren.push({
            type: "link",
            href: `/person.html?id=${encodeURIComponent(user.personEntityId)}`,
            label: "My Person",
            translationKey: "my-person",
            icon: "person",
            active: currentPage === "person"
        });
        userChildren.push({
            type: "link",
            href: `/person.html?id=${encodeURIComponent(user.personEntityId)}#boons`,
            label: "My Boons",
            translationKey: "my-boons",
            icon: "boon",
            active: false
        });
        userChildren.push({
            type: "link",
            href: `/person.html?id=${encodeURIComponent(user.personEntityId)}#events`,
            label: "My Events",
            translationKey: "my-events",
            icon: "event",
            active: false
        });
    }

    userChildren.push({
        type: "action",
        label: "Logout",
        translationKey: "sign-out",
        icon: "clear",
        action: "logout"
    });

    items.push({
        type: "dropdown",
        label: user.displayName || user.username,
        icon: "person",
        align: "right",
        children: userChildren
    });

    return items;
}
