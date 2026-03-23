import { referenceApi } from "/js/resources.js";
import { formatDisplayLabel } from "/js/labels.js";

export async function buildMenu(user, currentPage) {
    if (!user) {
        return [
            {
                type: "link",
                href: "/login.html",
                label: "Login",
                active: currentPage === "login"
            }
        ];
    }

    const items = [
        {
            type: "link",
            href: "/",
            label: "All People",
            active: currentPage === "home"
        }
    ];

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

    if (user.permissions?.includes("Admin")) {
        items.push({
            type: "dropdown",
            label: "Admin",
            children: [
                {
                    type: "link",
                    href: "/admin-indexes.html",
                    label: "Indexes",
                    active: currentPage === "admin-indexes"
                },
                {
                    type: "link",
                    href: "/workbench.html",
                    label: "Workbench",
                    active: currentPage === "workbench"
                },
                {
                    type: "link",
                    href: "/q/swagger-ui",
                    label: "Swagger",
                    external: true,
                    active: false
                }
            ]
        });
    }

    const userChildren = [
        {
            type: "link",
            href: "/me.html",
            label: "My Profile",
            active: currentPage === "me"
        }
    ];

    if (user.personEntityId) {
        userChildren.push({
            type: "link",
            href: `/person.html?id=${encodeURIComponent(user.personEntityId)}`,
            label: "My Person",
            active: currentPage === "person"
        });
    }

    userChildren.push({
        type: "action",
        label: "Logout",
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
