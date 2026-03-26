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
            active: currentPage === "home"
        },
        {
            type: "link",
            href: "/boons.html",
            label: "Boons",
            translationKey: "boons",
            active: currentPage === "boons"
        },
        {
            type: "link",
            href: "/events.html",
            label: "Events",
            translationKey: "events",
            active: currentPage === "events"
        }
    ];
    const isAdmin = user.permissions?.includes("Admin");
    const isDeveloper = user.permissions?.includes("Developer");
    const canEditPeople = user.permissions?.includes("Write") || isAdmin;
    const canEditEvents = user.permissions?.includes("Keeper") || isAdmin;

    if (user.active) {
        const categories = await referenceApi.categories().catch(() => []);
        const categoryMenus = await Promise.all(
            categories.map(async (category) => ({
                type: "dropdown",
                label: formatDisplayLabel(category.displayName),
                children: (await referenceApi.categoryTags(category.id).catch(() => [])).map((tag) => ({
                    type: "link",
                    href: `/?categoryId=${encodeURIComponent(category.id)}&tagIndexId=${encodeURIComponent(tag.id)}`,
                    label: formatDisplayLabel(tag.displayName),
                    active: false
                }))
            }))
        );

        items.push(...categoryMenus.filter((category) => category.children.length > 0));
    }

    if (isAdmin || isDeveloper) {
        const adminChildren = [
            {
                type: "link",
                href: "/admin-translations.html",
                label: "Translations",
                translationKey: "translations",
                active: currentPage === "admin-translations"
            }
        ];

        if (isAdmin) {
            adminChildren.unshift(
                ...(canEditPeople ? [{
                    type: "link",
                    href: "/person-editor.html",
                    label: "Create Person",
                    active: currentPage === "person-editor"
                }] : []),
                ...(canEditEvents ? [{
                    type: "link",
                    href: "/event-editor.html",
                    label: "Create Event",
                    active: currentPage === "event-editor"
                }] : []),
                {
                    type: "link",
                    href: "/admin-users.html",
                    label: "Users",
                    translationKey: "users",
                    active: currentPage === "admin-users"
                },
                {
                    type: "link",
                    href: "/admin-indexes.html",
                    label: "Indexes",
                    translationKey: "indexes",
                    active: currentPage === "admin-indexes"
                },
                {
                    type: "link",
                    href: "/workbench.html",
                    label: "Workbench",
                    translationKey: "workbench",
                    active: currentPage === "workbench"
                },
                {
                    type: "link",
                    href: "/q/swagger-ui",
                    label: "Swagger",
                    translationKey: "swagger",
                    external: true,
                    active: false
                }
            );
        }

        items.push({
            type: "dropdown",
            label: isAdmin ? "Admin" : "Developer",
            translationKey: isAdmin ? "admin" : "developer",
            children: adminChildren
        });
    }

    const userChildren = [
        {
            type: "link",
            href: "/me.html",
            label: "My Profile",
            translationKey: "my-profile",
            active: currentPage === "me"
        }
    ];

    if (canEditPeople) {
        userChildren.push({
            type: "link",
            href: "/person-editor.html",
            label: "Create Person",
            active: currentPage === "person-editor"
        });
    }

    if (canEditEvents) {
        userChildren.push({
            type: "link",
            href: "/boon-editor.html",
            label: "Create Boon",
            translationKey: "create-boon",
            active: currentPage === "boon-editor"
        });
    }

    if (user.personEntityId) {
        userChildren.push({
            type: "link",
            href: `/person.html?id=${encodeURIComponent(user.personEntityId)}`,
            label: "My Person",
            translationKey: "my-person",
            active: currentPage === "person"
        });
        userChildren.push({
            type: "link",
            href: `/person.html?id=${encodeURIComponent(user.personEntityId)}#boons`,
            label: "My Boons",
            translationKey: "my-boons",
            active: false
        });
        userChildren.push({
            type: "link",
            href: `/person.html?id=${encodeURIComponent(user.personEntityId)}#events`,
            label: "My Events",
            translationKey: "my-events",
            active: false
        });
        if (canEditEvents) {
            userChildren.push({
                type: "link",
                href: "/boons.html",
                label: "All Boons",
                translationKey: "boons",
                active: currentPage === "boons"
            });
            userChildren.push({
                type: "link",
                href: `/event-editor.html?personId=${encodeURIComponent(user.personEntityId)}`,
                label: "Create Event",
                active: currentPage === "event-editor"
            });
        }
    } else if (canEditEvents) {
        userChildren.push({
            type: "link",
            href: "/boons.html",
            label: "All Boons",
            translationKey: "boons",
            active: currentPage === "boons"
        });
        userChildren.push({
            type: "link",
            href: "/event-editor.html",
            label: "Create Event",
            active: currentPage === "event-editor"
        });
    }

    userChildren.push({
        type: "action",
        label: "Logout",
        translationKey: "sign-out",
        action: "logout"
    });

    items.push({
        type: "dropdown",
        label: user.displayName || user.username,
        align: "right",
        children: userChildren
    });

    return items;
}
