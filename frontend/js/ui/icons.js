const SVG_NS = "http://www.w3.org/2000/svg";

const ICON_PATHS = {
    add: [
        ["path", { d: "M12 5v14" }],
        ["path", { d: "M5 12h14" }]
    ],
    apply: [
        ["path", { d: "M5 12.5 9.2 16.7 19 7" }]
    ],
    back: [
        ["path", { d: "M19 12H5" }],
        ["path", { d: "m12 19-7-7 7-7" }]
    ],
    boon: [
        ["circle", { cx: "12", cy: "12", r: "8" }],
        ["path", { d: "M9 9.5c0-1 1-1.8 2.2-1.8h1.6c1.2 0 2.2.7 2.2 1.8s-.7 1.5-2.4 2l-1.2.4c-1.7.5-2.4 1.1-2.4 2.2s1 1.8 2.2 1.8h1.6c1.2 0 2.2-.8 2.2-1.8" }],
        ["path", { d: "M12 6.5v11" }]
    ],
    clear: [
        ["path", { d: "M6 6l12 12" }],
        ["path", { d: "M18 6 6 18" }]
    ],
    create: [
        ["path", { d: "M4 20h4.5L19 9.5 14.5 5 4 15.5V20z" }],
        ["path", { d: "m13.5 6.5 4 4" }]
    ],
    duplicate: [
        ["rect", { x: "9", y: "9", width: "10", height: "10", rx: "2" }],
        ["path", { d: "M15 9V7a2 2 0 0 0-2-2H7a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2h2" }]
    ],
    delete: [
        ["path", { d: "M5 7h14" }],
        ["path", { d: "M9 7V5h6v2" }],
        ["path", { d: "M8 7v12h8V7" }],
        ["path", { d: "M10 11v5" }],
        ["path", { d: "M14 11v5" }]
    ],
    edit: [
        ["path", { d: "M4 20h4.5L19 9.5 14.5 5 4 15.5V20z" }],
        ["path", { d: "m13.5 6.5 4 4" }]
    ],
    event: [
        ["rect", { x: "4", y: "5", width: "16", height: "15", rx: "2" }],
        ["path", { d: "M8 3v4" }],
        ["path", { d: "M16 3v4" }],
        ["path", { d: "M4 10h16" }]
    ],
    forward: [
        ["path", { d: "M5 12h14" }],
        ["path", { d: "m12 5 7 7-7 7" }]
    ],
    guest: [
        ["path", { d: "M16 19v-1.5a3.5 3.5 0 0 0-3.5-3.5h-3A3.5 3.5 0 0 0 6 17.5V19" }],
        ["circle", { cx: "11", cy: "8", r: "3" }],
        ["path", { d: "M18 8v6" }],
        ["path", { d: "M15 11h6" }]
    ],
    home: [
        ["path", { d: "M3 11.5 12 4l9 7.5" }],
        ["path", { d: "M5.5 10.5V20h13V10.5" }],
        ["path", { d: "M10 20v-5h4v5" }]
    ],
    history: [
        ["path", { d: "M4 12a8 8 0 1 0 2.3-5.7" }],
        ["path", { d: "M4 4v4h4" }],
        ["path", { d: "M12 8v5l3 2" }]
    ],
    folder: [
        ["path", { d: "M3.5 7.5h6l2 2H20.5v9a1.5 1.5 0 0 1-1.5 1.5H5A1.5 1.5 0 0 1 3.5 18.5z" }],
        ["path", { d: "M3.5 7.5V6A1.5 1.5 0 0 1 5 4.5h4l2 2h8A1.5 1.5 0 0 1 20.5 8" }]
    ],
    person: [
        ["circle", { cx: "12", cy: "8", r: "3.5" }],
        ["path", { d: "M5 19a7 7 0 0 1 14 0" }]
    ],
    remove: [
        ["path", { d: "M6 6l12 12" }],
        ["path", { d: "M18 6 6 18" }]
    ],
    reset: [
        ["path", { d: "M4 12a8 8 0 1 0 2.3-5.7" }],
        ["path", { d: "M4 4v4h4" }]
    ],
    rollback: [
        ["path", { d: "M4 12a8 8 0 1 0 2.3-5.7" }],
        ["path", { d: "M4 4v4h4" }],
        ["path", { d: "M12 8v5l-3 2" }]
    ],
    save: [
        ["path", { d: "M5 5h11l3 3v11H5z" }],
        ["path", { d: "M8 5v5h7V5" }],
        ["path", { d: "M8 19v-5h8v5" }]
    ],
    search: [
        ["circle", { cx: "11", cy: "11", r: "6" }],
        ["path", { d: "m20 20-4.35-4.35" }]
    ],
    settings: [
        ["circle", { cx: "12", cy: "12", r: "3" }],
        ["path", { d: "M19.4 15a1 1 0 0 0 .2 1.1l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1 1 0 0 0-1.1-.2 1 1 0 0 0-.6.9V20a2 2 0 1 1-4 0v-.2a1 1 0 0 0-.6-.9 1 1 0 0 0-1.1.2l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1 1 0 0 0 .2-1.1 1 1 0 0 0-.9-.6H4a2 2 0 1 1 0-4h.2a1 1 0 0 0 .9-.6 1 1 0 0 0-.2-1.1l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1 1 0 0 0 1.1.2 1 1 0 0 0 .6-.9V4a2 2 0 1 1 4 0v.2a1 1 0 0 0 .6.9 1 1 0 0 0 1.1-.2l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1 1 0 0 0-.2 1.1 1 1 0 0 0 .9.6H20a2 2 0 1 1 0 4h-.2a1 1 0 0 0-.9.6Z" }]
    ],
    view: [
        ["path", { d: "M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6S2 12 2 12z" }],
        ["circle", { cx: "12", cy: "12", r: "3" }]
    ]
};

export function setIconOnlyControl(element, iconName, label) {
    if (!element) {
        return element;
    }

    const text = String(label || "").trim();
    element.setAttribute("aria-label", text);
    element.setAttribute("title", text);
    element.replaceChildren(createIcon(iconName), createScreenReaderText(text));
    element.classList.add("icon-only-control");
    return element;
}

export function decorateControlWithIcon(element, iconName, label) {
    if (!element) {
        return element;
    }

    const text = String(label || "").trim();
    element.setAttribute("title", text);
    element.replaceChildren(createIcon(iconName), createInlineText(text));
    element.classList.add("icon-text-control");
    return element;
}

export function createIconLink(href, iconName, label) {
    const link = document.createElement("a");
    link.href = href;
    return setIconOnlyControl(link, iconName, label);
}

export function createIconButton(iconName, label, { className = "" } = {}) {
    const button = document.createElement("button");
    button.type = "button";
    if (className) {
        button.className = className;
    }
    return setIconOnlyControl(button, iconName, label);
}

function createIcon(iconName) {
    const svg = document.createElementNS(SVG_NS, "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("aria-hidden", "true");
    svg.setAttribute("focusable", "false");
    svg.classList.add("local-icon");

    const shapes = ICON_PATHS[iconName] || ICON_PATHS.view;
    for (const [tagName, attributes] of shapes) {
        const node = document.createElementNS(SVG_NS, tagName);
        for (const [name, value] of Object.entries(attributes)) {
            node.setAttribute(name, value);
        }
        svg.appendChild(node);
    }

    return svg;
}

function createScreenReaderText(label) {
    const span = document.createElement("span");
    span.className = "visually-hidden";
    span.textContent = label;
    return span;
}

function createInlineText(label) {
    const span = document.createElement("span");
    span.className = "icon-label";
    span.textContent = label;
    return span;
}
