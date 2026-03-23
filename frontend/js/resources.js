import { apiGet, apiPost, createRestResource } from "/js/api.js";

export const referenceApi = {
    categories() {
        return apiGet("/api/references/categories");
    },
    tag(id) {
        return apiGet(`/api/references/tags/${encodeURIComponent(id)}`);
    },
    categoryTags(categoryId) {
        return apiGet(`/api/references/categories/${encodeURIComponent(categoryId)}/tags`);
    },
    tagDefinitions() {
        return apiGet("/api/references/tag-definitions");
    },
    people(query = "", limit = 20) {
        return apiGet("/api/references/people", {
            query: { query, limit }
        });
    },
    infoTypes() {
        return apiGet("/api/references/info-types");
    },
    languages() {
        return apiGet("/api/references/languages");
    },
    boonTypes() {
        return apiGet("/api/references/boon-types");
    }
};

export const personSearchApi = {
    search(payload) {
        return apiPost("/api/queries/person/search", payload);
    }
};

export const personApi = createRestResource("/api/person");

export const personSearchLayoutApi = {
    ...createRestResource("/api/me/person-search-layouts"),
    default() {
        return apiGet("/api/me/person-search-layouts/default");
    }
};

export const userApi = createRestResource("/api/users");

export const adminIndexApi = {
    infoTypes: createRestResource("/api/admin/index/info-types"),
    categories: createRestResource("/api/admin/index/categories"),
    tags: createRestResource("/api/admin/index/tags"),
    eventTemplates: createRestResource("/api/admin/index/event-templates"),
    boonTypes: createRestResource("/api/admin/index/boon-types"),
    languages: createRestResource("/api/admin/index/languages")
};
