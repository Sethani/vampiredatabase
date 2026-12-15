import { apiGet, apiPost, apiPut, createRestResource } from "/js/api.js";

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
    domainTags() {
        return apiGet("/api/references/domain-tags");
    },
    people(query = "", limit = 20) {
        return apiGet("/api/references/people", {
            query: { query, limit }
        });
    },
    infoTypes() {
        return apiGet("/api/references/info-types");
    },
    searchInfoTypes() {
        return apiGet("/api/references/search/info-types");
    },
    languages() {
        return apiGet("/api/references/languages");
    },
    boonTypes() {
        return apiGet("/api/references/boon-types");
    },
    eventTemplates() {
        return apiGet("/api/references/event-templates");
    },
    dataSecurity() {
        return apiGet("/api/references/data-security");
    },
    permissions() {
        return apiGet("/api/references/permissions");
    },
    translations(translationKey, page, language = null) {
        let uri = `/api/references/site-elements/translation?page=${encodeURIComponent(page)}&translationKey=${encodeURIComponent(translationKey)}`;
        if (language != null) {
            uri += `&language=${encodeURIComponent(language)}`;
        }
        return apiGet(uri);
    },
    pageTranslations(page, language = null, options = {}) {
        let uri = `/api/references/site-elements/translations/${encodeURIComponent(page)}`;
        if (language != null) {
            uri += `?language=${encodeURIComponent(language)}`;
        }
        return apiGet(uri, options);
    }

};

export const personSearchApi = {
    search(payload) {
        return apiPost("/api/queries/person/search", payload);
    }
};

export const personApi = createRestResource("/api/person");

export const boonApi = {
    ...createRestResource("/api/boon"),
    list(options = {}) {
        return apiGet("/api/boon", options);
    },
    listByPerson(personId, options = {}) {
        return apiGet(`/api/boon/person/${encodeURIComponent(personId)}`, options);
    },
    history(id, options = {}) {
        return apiGet(`/api/boon/${encodeURIComponent(id)}/history`, options);
    }
};

export const eventApi = {
    ...createRestResource("/api/event"),
    annualAttendance(options = {}) {
        return apiGet("/api/event/attendance-overview", options);
    },
    annualAttendanceCsv(options = {}) {
        return apiGet("/api/event/attendance-overview/csv", {...options, headers: {Accept: "text/csv"}});
    },
    list(options = {}) {
        return apiGet("/api/event", options);
    },
    listByPerson(personId, options = {}) {
        return apiGet(`/api/event/person/${encodeURIComponent(personId)}`, options);
    },
    saveAttendance(id, personId, payload, options = {}) {
        return apiPut(`/api/event/${encodeURIComponent(id)}/attendance/${encodeURIComponent(personId)}`, payload, options);
    },
    listByHost(personId, options = {}) {
        return apiGet(`/api/event/host/${encodeURIComponent(personId)}`, options);
    },
    participants(id, options = {}) {
        return apiGet(`/api/event/${encodeURIComponent(id)}/participants`, options);
    },
    replaceParticipants(id, payload, options = {}) {
        return apiPut(`/api/event/${encodeURIComponent(id)}/participants`, payload, options);
    },
    addParticipantsFromDomain(id, domainId, options = {}) {
        return apiPost(
            `/api/event/${encodeURIComponent(id)}/participants/domain/${encodeURIComponent(domainId)}`,
            null,
            options
        );
    }
};

export const noteApi = {
    ...createRestResource("/api/note"),
    listByTarget(itemType, itemId, options = {}) {
        return apiGet(`/api/note/target/${encodeURIComponent(itemType)}/${encodeURIComponent(itemId)}`, options);
    }
};

export const personSearchLayoutApi = {
    ...createRestResource("/api/me/person-search-layouts"),
    default() {
        return apiGet("/api/me/person-search-layouts/default");
    }
};

export const meApi = {
    current(options = {}) {
        return apiGet("/api/me", options);
    },
    person(options = {}) {
        return apiGet("/api/me/person", options);
    },
    dataSecurity(options = {}) {
        return apiGet("/api/me/data-security", options);
    },
    replacePerson(payload, options = {}) {
        return apiPut("/api/me/person", payload, options);
    }
};

export const userApi = createRestResource("/api/users");

export const adminIndexApi = {
    infoTypes: {
        ...createRestResource("/api/admin/index/info-types"),
        reorder(ids, options = {}) {
            return apiPut("/api/admin/index/info-types/reorder", { ids }, options);
        }
    },
    categories: {
        ...createRestResource("/api/admin/index/categories"),
        reorder(ids, options = {}) {
            return apiPut("/api/admin/index/categories/reorder", { ids }, options);
        }
    },
    tags: createRestResource("/api/admin/index/tags"),
    eventTemplates: createRestResource("/api/admin/index/event-templates"),
    boonTypes: createRestResource("/api/admin/index/boon-types"),
    languages: createRestResource("/api/admin/index/languages")
};

export const adminApi = {
    users(options = {}) {
        return apiGet("/api/admin/users", options);
    },
    runSql(payload, options = {}) {
        return apiPost("/api/admin/diagnostics/sql", payload, options);
    },
    userAccess(id, options = {}) {
        return apiGet(`/api/admin/users/${encodeURIComponent(id)}/access`, options);
    },
    replaceUserAccess(id, payload, options = {}) {
        return apiPut(`/api/admin/users/${encodeURIComponent(id)}/access`, payload, options);
    },
    resetUserPassword(id, payload, options = {}) {
        return apiPost(`/api/admin/users/${encodeURIComponent(id)}/password-reset`, payload, options);
    },
    personHistory(id, options = {}) {
        return apiGet(`/api/admin/person/${encodeURIComponent(id)}/history`, options);
    },
    rollbackPerson(id, at, options = {}) {
        return apiPost(`/api/admin/person/${encodeURIComponent(id)}/rollback`, null, {
            ...options,
            query: { at }
        });
    }
};

export const adminTranslationApi = {
    list(options = {}) {
        return apiGet("/api/admin/translations", options);
    },
    saveRow(payload, options = {}) {
        return apiPut("/api/admin/translations/row", payload, options);
    },
    saveAll(payload, options = {}) {
        return apiPut("/api/admin/translations", payload, options);
    }
};
