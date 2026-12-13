import crypto from "node:crypto";
import fs from "node:fs";
import { fileURLToPath } from "node:url";
import path from "node:path";

const repoRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
let inputPath;
let outputPath;

function externalPath(value) {
  const resolved = fs.realpathSync(value);
  for (let current = resolved; ; current = path.dirname(current)) {
    if (fs.existsSync(path.join(current, '.git')) || current === repoRoot) {
      throw new Error('Private imports must stay outside Git checkouts');
    }
    if (path.dirname(current) === current) break;
  }
  return resolved;
}

const OLD_OPEN_END = "9999-12-31 00:00:00+00";
const IMPORTED_AT = "2026-03-23 00:00:00+00";

const contentSecurityNameMap = new Map([
  [null, null],
  ["Read", null],
  ["Edit", null],
  ["Admin", null],
  ["Private", "Private"],
  ["Taboo", "Private"],
  ["Utrecht taboo", "Utrecht taboo"],
]);

const userGrantMap = new Map([
  ["Read", { kind: "permission", name: "Read" }],
  ["Edit", { kind: "permission", name: "Write" }],
  ["Admin", { kind: "permission", name: "Admin" }],
  ["Private", { kind: "data_security", name: "Private" }],
  ["Taboo", { kind: "data_security", name: "Private" }],
  ["Utrecht taboo", { kind: "data_security", name: "Utrecht taboo" }],
]);

const infoTypeMap = new Map([
  ["first name", { name: "first_name", display: { EN: "First name", NL: "Voornaam", DE: "Vorname" } }],
  ["last name", { name: "last_name", display: { EN: "Last name", NL: "Achternaam", DE: "Nachname" } }],
  ["email", { name: "email_address", display: { EN: "Email address", NL: "E-mailadres", DE: "E-Mail-Adresse" } }],
  ["phone number", { name: "phone_number", display: { EN: "Phone number", NL: "Telefoonnummer", DE: "Telefonnummer" } }],
  ["notes", { name: "note", display: { EN: "Note", NL: "Notitie", DE: "Notiz" } }],
  ["alias", { name: "alias", display: { EN: "Alias", NL: "Alias", DE: "Alias" } }],
  ["skills", { name: "skills", display: { EN: "Skills", NL: "Vaardigheden", DE: "Fähigkeiten" } }],
  ["prefix", null],
  ["middle name", null],
]);

const categoryDisplayMap = new Map([
  ["relationship", { EN: "Relationship", NL: "Relatie", DE: "Beziehung" }],
]);

const baselineIndexInfoNames = new Set([
  "first_name",
  "last_name",
  "note",
  "email_address",
  "phone_number",
  "appearance",
  "alias",
  "skills",
]);

const legacyFactionSkipNames = new Set([
  "sect",
  "domain",
  "clan",
  "order",
  "gang",
  "barony",
  "bishopric",
]);

const legacyFactionDropNames = new Set([
  "amsterdam",
  "cappadocian",
  "hannover-braunschweig",
  "mexico city",
  "ravnos",
  "salubri",
  "tilburg",
  "unknown",
]);

const baselineIndexTagKeys = new Set([
  "anarchs|sect",
  "camarilla|sect",
  "independent|sect",
  "sabbat|sect",
  "assamite|clan",
  "brujah|clan",
  "gangrel|clan",
  "giovanni|clan",
  "hecata|clan",
  "lasombra|clan",
  "malkavian|clan",
  "nosferatu|clan",
  "settite|clan",
  "toreador|clan",
  "tremere|clan",
  "tzimisce|clan",
  "ventrue|clan",
  "berlin|domain",
  "bremen|domain",
  "haarlem|domain",
  "hamburg|domain",
  "ostfriesland|domain",
  "rotterdam|domain",
  "saarbrucken|domain",
  "sachsen|domain",
  "thuringen|domain",
  "utrecht|domain",
  "westfalen_lippe|domain",
  "military_cross|faction",
  "utrecht_lion|faction",
  "bronze_knight|title",
  "first_degree|title",
  "golden_knight|title",
  "herold|title",
  "keeper|title",
  "lord_protector|title",
  "prince|title",
  "scourge|title",
  "second_degree|title",
  "seneschal|title",
  "sheriff|title",
  "silver_knight|title",
  "assistent_herold|title",
  "assistent_keeper|title",
  "assistent_scourge|title",
  "assistent_sheriff|title",
  "citizen|citizen_status",
  "claimant|citizen_status",
  "guest|citizen_status",
  "pretendant|citizen_status",
  "visitor|citizen_status",
  "ancilla|age_status",
  "childe|age_status",
  "elder|age_status",
  "ghoul|age_status",
  "neonate|age_status",
  "bonded|blood_bond",
  "domitor|blood_bond",
  "childe|lineage",
  "sire|lineage",
]);

const legacyTitleDropKeys = new Set([
  "keeper|gangrel",
  "master|gangrel",
  "student|gangrel",
]);

const factionCanonicalNameMap = new Map([
  ["camarilla", "camarilla"],
  ["anarchs", "anarchs"],
  ["sabat", "sabbat"],
  ["sabbat", "sabbat"],
  ["independent", "independent"],
  ["setite", "settite"],
  ["order of the utrecht lion", "utrecht_lion"],
  ["order of the military cross", "military_cross"],
]);

const titleCanonicalNameMap = new Map([
  ["prince|domain", "prince"],
  ["elder|age", "elder"],
  ["ancilla|age", "ancilla"],
  ["neonate|age", "neonate"],
  ["childe|age", "childe"],
  ["ghoul|age", "ghoul"],
  ["guest|domain", "guest"],
  ["citizen|domain", "citizen"],
  ["deputy|domain", "assistent_sheriff"],
  ["keeper of elysium|domain", "keeper"],
  ["assistant sheriff|domain", "assistent_sheriff"],
  ["assistant scourge|domain", "assistent_scourge"],
  ["assistant herald|domain", "assistent_herold"],
  ["assistant keeper|domain", "assistent_keeper"],
  ["herald|domain", "herold"],
  ["scourge|domain", "scourge"],
  ["sherrif|domain", "sheriff"],
  ["senechal|domain", "seneschal"],
  ["cross first class|order", "first_degree"],
  ["cross second class|order", "second_degree"],
  ["gold knight|order", "golden_knight"],
  ["silver knight|order", "silver_knight"],
  ["bronze knight|order", "bronze_knight"],
  ["autarchis|sect", "autarchis"],
]);

const relationshipCanonicalMap = new Map([
  ["sire", { name: "sire", categoryName: "lineage", display: "Sire" }],
  ["childe", { name: "childe", categoryName: "lineage", display: "Childe" }],
  ["ancilla", { name: "ancilla", categoryName: "age_status", display: "Ancilla" }],
  ["elder", { name: "elder", categoryName: "age_status", display: "Elder" }],
  ["ghoul", { name: "ghoul", categoryName: "age_status", display: "Ghoul" }],
  ["domitor", { name: "domitor", categoryName: "blood_bond", display: "Domitor" }],
  ["thrall", { name: "thrall", categoryName: "blood_bond", display: "Thrall" }],
  ["regnant", { name: "regnant", categoryName: "blood_bond", display: "Regnant" }],
  ["family", { name: "family", categoryName: "relationship", display: "Family" }],
]);

const directionalRelationshipPairs = new Map([
  ["childe|sire", { child: "childe", parent: "sire" }],
  ["sire|childe", { child: "childe", parent: "sire" }],
  ["ghoul|domitor", { child: "ghoul", parent: "domitor" }],
  ["domitor|ghoul", { child: "ghoul", parent: "domitor" }],
  ["thrall|regnant", { child: "thrall", parent: "regnant" }],
  ["regnant|thrall", { child: "thrall", parent: "regnant" }],
  ["ancilla|elder", { child: "ancilla", parent: "elder" }],
  ["elder|ancilla", { child: "ancilla", parent: "elder" }],
]);

function main() {
  const args = process.argv.slice(2);
  if (args.length !== 4 || args[0] !== '--input' || args[2] !== '--output-directory') {
    throw new Error('Usage: node scripts/generate-legacy-seed.mjs --input PRIVATE_DUMP --output-directory PRIVATE_DIRECTORY');
  }
  inputPath = externalPath(args[1]);
  const outputDirectory = externalPath(args[3]);
  if (!fs.statSync(inputPath).isFile() || !fs.statSync(outputDirectory).isDirectory()) {
    throw new Error('Expected an external input file and existing protected output directory');
  }
  outputPath = path.join(outputDirectory, 'V1__import_legacy_dump.sql');
  const correctionPath = path.join(outputDirectory, 'V2__convert_legacy_private_security_to_privacy.sql');
  if (fs.existsSync(outputPath) || fs.existsSync(correctionPath)) {
    throw new Error('Refusing to overwrite an existing migration chain');
  }
  const sql = fs.readFileSync(inputPath, "utf8");
  const tables = parseInsertStatements(sql);
  const securityTypes = indexBy(tables.aa_security_types ?? [], "security_type_id");
  const users = tables.aa_users ?? [];
  const userSecurity = tables.ab_user_security ?? [];
  const infoTypes = tables.ba_customizable_info_types ?? [];
  const factionTypes = tables.ba_faction_types ?? [];
  const titleTypes = tables.ba_title_types ?? [];
  const relationshipTypes = tables.ba_relationship_types ?? [];
  const relationshipConnections = tables.bb_relationship_connections ?? [];
  const people = tables.db_persons ?? [];
  const infos = tables.db_customizable_info ?? [];
  const factions = tables.db_factions ?? [];
  const titles = tables.db_titles ?? [];
  const relationships = tables.db_relationships ?? [];

  const infoTypeById = indexBy(infoTypes, "info_type_id");
  const factionTypeById = indexBy(factionTypes, "faction_id");
  const titleTypeById = indexBy(titleTypes, "title_type_id");
  const relationshipTypeById = indexBy(relationshipTypes, "relationship_type_id");
  const prefixTypeIds = new Set(
    infoTypes
      .filter((row) => normalizeKey(row.name) === "prefix")
      .map((row) => row.info_type_id)
  );

  const categorySpecs = new Map();
  const indexInfoSpecs = new Map();
  const indexTagSpecs = new Map();
  const userPermissionRows = [];
  const userDataSecurityRows = [];
  const personRows = [];
  const metadataRows = [];
  const infoRows = [];
  const tagRows = [];

  const tagSecurityNamesUsed = new Set();
  const factionInternalByLegacyId = new Map();
  const relationshipInternalByLegacyId = new Map();
  const prefixesByPersonId = collectPrefixes(infos, prefixTypeIds);

  ensureIndexInfo(indexInfoSpecs, "alias", { EN: "Alias", NL: "Alias", DE: "Alias" });
  ensureIndexInfo(indexInfoSpecs, "skills", { EN: "Skills", NL: "Vaardigheden", DE: "Fähigkeiten" });

  for (const row of infoTypes) {
    const mapped = infoTypeMap.get(normalizeKey(row.name));
    if (!mapped) {
      continue;
    }
    ensureIndexInfo(indexInfoSpecs, mapped.name, mapped.display);
  }

  for (const row of factionTypes) {
    const mapped = mapFactionType(row, securityTypes);
    if (!mapped) {
      continue;
    }
    factionInternalByLegacyId.set(row.faction_id, mapped.name);
    upsertIndexTagSpec(indexTagSpecs, mapped);
    if (mapped.securityName) {
      tagSecurityNamesUsed.add(mapped.securityName);
    }
  }

  for (const row of titleTypes) {
    const mapped = mapTitleType(row, securityTypes, categorySpecs);
    if (!mapped) {
      continue;
    }
    upsertIndexTagSpec(indexTagSpecs, mapped);
    if (mapped.securityName) {
      tagSecurityNamesUsed.add(mapped.securityName);
    }
  }

  for (const row of relationshipTypes) {
    const mapped = mapRelationshipType(row, securityTypes, categorySpecs);
    if (!mapped) {
      continue;
    }
    relationshipInternalByLegacyId.set(row.relationship_type_id, mapped.name);
    upsertIndexTagSpec(indexTagSpecs, mapped);
    if (mapped.securityName) {
      tagSecurityNamesUsed.add(mapped.securityName);
    }
  }

  applyRelationshipConnections(indexTagSpecs, relationshipConnections, relationshipInternalByLegacyId);

  for (const row of users) {
    const grants = userSecurity.filter((it) => it.user_id === row.user_id);
    for (const grantRow of grants) {
      const securityRow = securityTypes.get(grantRow.security_type_id);
      if (!securityRow) {
        continue;
      }
      const mappedGrant = userGrantMap.get(securityRow.name);
      if (!mappedGrant) {
        continue;
      }
      if (mappedGrant.kind === "permission") {
        userPermissionRows.push({ userId: row.user_id, permissionName: mappedGrant.name });
      } else {
        userDataSecurityRows.push({ userId: row.user_id, securityName: mappedGrant.name });
        tagSecurityNamesUsed.add(mappedGrant.name);
      }
    }
  }

  for (const row of people) {
    personRows.push({
      id: row.person_id,
      entityId: row.person_id,
      securityName: mapSecurityName(row.security_type_id, securityTypes),
      currentInd: row.seen_until == null,
    });
    metadataRows.push(
      buildMetadataRow("person", row.person_id, row.seen_from, row.made_by_id, row.seen_until, row.deleted_by_id)
    );
  }

  for (const row of infos) {
    const infoType = infoTypeById.get(row.info_type_id);
    if (!infoType) {
      continue;
    }
    const mappedType = infoTypeMap.get(normalizeKey(infoType.name));
    if (!mappedType) {
      continue;
    }
    const cleanedValue = cleanText(row.data);
    if (!cleanedValue) {
      continue;
    }
    const effectiveValue =
      mappedType.name === "last_name"
        ? applyLegacyPrefix(cleanedValue, prefixesByPersonId.get(row.person_id))
        : cleanedValue;
    infoRows.push({
      id: row.info_id,
      entityId: row.info_id,
      indexName: mappedType.name,
      personEntityId: row.person_id,
      value: effectiveValue,
      securityName: mapSecurityName(row.security_type_id, securityTypes),
      currentInd: row.seen_until == null,
    });
    metadataRows.push(
      buildMetadataRow("info", row.info_id, row.seen_from, row.made_by_id, row.seen_until, row.deleted_by_id)
    );
  }

  for (const row of factions) {
    const internalName = factionInternalByLegacyId.get(row.faction_id);
    const typeRow = factionTypeById.get(row.faction_id);
    if (!internalName || !typeRow) {
      continue;
    }
    const mappedType = mapFactionType(typeRow, securityTypes);
    tagRows.push({
      id: row.person_faction_id,
      entityId: row.person_faction_id,
      indexName: internalName,
      indexCategoryName: mappedType.categoryName,
      personEntityId: row.person_id,
      relatedTagEntityId: null,
      relatedIndexName: null,
      relatedIndexCategoryName: null,
      securityName: mapSecurityName(row.security_type_id, securityTypes),
      currentInd: row.seen_until == null,
    });
    metadataRows.push(
      buildMetadataRow("tag", row.person_faction_id, row.seen_from, row.made_by_id, row.seen_until, row.deleted_by_id)
    );
  }

  for (const row of titles) {
    const typeRow = titleTypeById.get(row.title_type_id);
    if (!typeRow) {
      continue;
    }
    const mappedType = mapTitleType(typeRow, securityTypes, categorySpecs);
    if (!mappedType) {
      continue;
    }
    const relatedFactionInternal = row.faction_id ? factionInternalByLegacyId.get(row.faction_id) : null;
    const relatedFactionType = row.faction_id ? factionTypeById.get(row.faction_id) : null;
    const fixedRelation = mappedTitleDefaultRelation(typeRow);
    const fallbackRelatedIndexName = mappedType.relatedIndexName ?? fixedRelation?.name ?? null;
    const fallbackRelatedIndexCategoryName = mappedType.relatedIndexCategoryName ?? fixedRelation?.categoryName ?? null;
    if (row.faction_id && !relatedFactionInternal && !fallbackRelatedIndexName) {
      continue;
    }
    tagRows.push({
      id: row.title_id,
      entityId: row.title_id,
      indexName: mappedType.name,
      indexCategoryName: mappedType.categoryName,
      personEntityId: row.person_id,
      relatedTagEntityId: null,
      relatedIndexName: relatedFactionInternal ?? fallbackRelatedIndexName,
      relatedIndexCategoryName:
        relatedFactionInternal && relatedFactionType
          ? mapFactionType(relatedFactionType, securityTypes)?.categoryName ?? null
          : fallbackRelatedIndexCategoryName,
      securityName: mapSecurityName(row.security_type_id, securityTypes),
      currentInd: row.seen_until == null,
    });
    metadataRows.push(
      buildMetadataRow("tag", row.title_id, row.seen_from, row.made_by_id, row.seen_until, row.deleted_by_id)
    );
  }

  for (const row of relationships) {
    const typeA = relationshipTypeById.get(row.relationship_type_id_a);
    const typeB = relationshipTypeById.get(row.relationship_type_id_b);
    if (!typeA || !typeB) {
      continue;
    }
    const mappedA = mapRelationshipType(typeA, securityTypes, categorySpecs);
    const mappedB = mapRelationshipType(typeB, securityTypes, categorySpecs);
    if (!mappedA || !mappedB) {
      continue;
    }
    const securityName = mapSecurityName(row.security_type_id, securityTypes);
    const pairKey = `${mappedA.name}|${mappedB.name}`;
    const directionalPair = directionalRelationshipPairs.get(pairKey);
    if (directionalPair) {
      const childOnA = mappedA.name === directionalPair.child;
      const parentTagId = deriveUuid(`${row.relationship_id}:parent`);
      const childTagId = deriveUuid(`${row.relationship_id}:child`);
      tagRows.push({
        id: parentTagId,
        entityId: parentTagId,
        indexName: directionalPair.parent,
        indexCategoryName: mappedA.name === directionalPair.parent ? mappedA.categoryName : mappedB.categoryName,
        personEntityId: childOnA ? row.person_id_b : row.person_id_a,
        relatedTagEntityId: null,
        relatedIndexName: null,
        relatedIndexCategoryName: null,
        securityName,
        currentInd: row.seen_until == null,
      });
      tagRows.push({
        id: childTagId,
        entityId: childTagId,
        indexName: directionalPair.child,
        indexCategoryName: mappedA.name === directionalPair.child ? mappedA.categoryName : mappedB.categoryName,
        personEntityId: childOnA ? row.person_id_a : row.person_id_b,
        relatedTagEntityId: parentTagId,
        relatedIndexName: null,
        relatedIndexCategoryName: null,
        securityName,
        currentInd: row.seen_until == null,
      });
      metadataRows.push(
        buildMetadataRow("tag", parentTagId, row.seen_from, row.made_by_id, row.seen_until, row.deleted_by_id)
      );
      metadataRows.push(
        buildMetadataRow("tag", childTagId, row.seen_from, row.made_by_id, row.seen_until, row.deleted_by_id)
      );
      continue;
    }

    const tagAId = deriveUuid(`${row.relationship_id}:a`);
    const tagBId = deriveUuid(`${row.relationship_id}:b`);
    tagRows.push({
      id: tagAId,
      entityId: tagAId,
      indexName: mappedA.name,
      indexCategoryName: mappedA.categoryName,
      personEntityId: row.person_id_a,
      relatedTagEntityId: tagBId,
      relatedIndexName: null,
      relatedIndexCategoryName: null,
      securityName,
      currentInd: row.seen_until == null,
    });
    tagRows.push({
      id: tagBId,
      entityId: tagBId,
      indexName: mappedB.name,
      indexCategoryName: mappedB.categoryName,
      personEntityId: row.person_id_b,
      relatedTagEntityId: tagAId,
      relatedIndexName: null,
      relatedIndexCategoryName: null,
      securityName,
      currentInd: row.seen_until == null,
    });
    metadataRows.push(buildMetadataRow("tag", tagAId, row.seen_from, row.made_by_id, row.seen_until, row.deleted_by_id));
    metadataRows.push(buildMetadataRow("tag", tagBId, row.seen_from, row.made_by_id, row.seen_until, row.deleted_by_id));
  }

  const rendered = renderSql({
    users,
    personRows,
    infoRows,
    tagRows,
    metadataRows,
    categorySpecs,
    indexInfoSpecs,
    indexTagSpecs,
    dedupedUserPermissions: dedupeBy(userPermissionRows, (row) => `${row.userId}|${row.permissionName}`),
    dedupedUserDataSecurity: dedupeBy(userDataSecurityRows, (row) => `${row.userId}|${row.securityName}`),
    securityNamesUsed: [...tagSecurityNamesUsed].sort(),
  });

  fs.writeFileSync(outputPath, rendered, { encoding: 'utf8', mode: 0o600, flag: 'wx' });
  fs.copyFileSync(path.join(repoRoot, 'scripts/legacy-import/V2__convert_legacy_private_security_to_privacy.sql'), correctionPath, fs.constants.COPYFILE_EXCL);
  fs.chmodSync(correctionPath, 0o600);

  console.log('Generated external migration chain; no database connection was made');
  console.log(`Legacy users: ${users.length}`);
  console.log(`Legacy persons: ${personRows.length}`);
  console.log(`Legacy infos imported: ${infoRows.length}`);
  console.log(`Legacy tags imported: ${tagRows.length}`);
  console.log(`Legacy metadata imported: ${metadataRows.length}`);
  console.log(`Imported index infos: ${indexInfoSpecs.size}`);
  console.log(`Imported index tags: ${indexTagSpecs.size}`);
}

function parseInsertStatements(sql) {
  const tables = {};
  let cursor = 0;
  while (cursor < sql.length) {
    const start = sql.indexOf("INSERT INTO `", cursor);
    if (start === -1) {
      break;
    }
    const end = findStatementEnd(sql, start);
    const statement = sql.slice(start, end).trim();
    cursor = end + 1;
    const match = /^INSERT INTO `([^`]+)` \(([\s\S]*?)\) VALUES\s*([\s\S]*)$/i.exec(statement);
    if (!match) {
      continue;
    }
    const [, tableName, columnBlock, valuesBlock] = match;
    const columns = columnBlock
      .split(",")
      .map((column) => column.replace(/[` \r\n\t]/g, ""))
      .filter(Boolean);
    let rows;
    try {
      rows = parseValuesBlock(valuesBlock);
    } catch (error) {
      throw new Error(`Failed parsing INSERT for ${tableName}: ${error.message}`);
    }
    const renderedRows = rows.map((row) =>
      Object.fromEntries(columns.map((column, index) => [column, row[index] ?? null]))
    );
    tables[tableName] = (tables[tableName] ?? []).concat(renderedRows);
  }
  return tables;
}

function findStatementEnd(sql, start) {
  let inString = false;
  for (let i = start; i < sql.length; i += 1) {
    const character = sql[i];
    if (character === "\\") {
      i += 1;
      continue;
    }
    if (character === "'") {
      if (inString && sql[i + 1] === "'") {
        i += 1;
        continue;
      }
      inString = !inString;
      continue;
    }
    if (character === ";" && !inString) {
      return i;
    }
  }
  return sql.length;
}

function parseValuesBlock(input) {
  const rows = [];
  let i = 0;
  while (i < input.length) {
    while (i < input.length && /[\s,]/.test(input[i])) {
      i += 1;
    }
    if (input[i] !== "(") {
      i += 1;
      continue;
    }
    i += 1;
    const row = [];
    while (i < input.length) {
      while (i < input.length && /\s/.test(input[i])) {
        i += 1;
      }
      if (input[i] === "'") {
        const { value, nextIndex } = parseQuotedValue(input, i);
        row.push(value);
        i = nextIndex;
      } else {
        let token = "";
        while (i < input.length && input[i] !== "," && input[i] !== ")") {
          token += input[i];
          i += 1;
        }
        row.push(parseToken(token.trim()));
      }
      while (i < input.length && /\s/.test(input[i])) {
        i += 1;
      }
      if (input[i] === ",") {
        i += 1;
        continue;
      }
      if (input[i] === ")") {
        i += 1;
        rows.push(row);
        break;
      }
    }
  }
  return rows;
}

function parseQuotedValue(input, startIndex) {
  let i = startIndex + 1;
  let value = "";
  while (i < input.length) {
    const character = input[i];
    if (character === "\\") {
      const next = input[i + 1];
      if (next == null) {
        break;
      }
      value += decodeEscape(next);
      i += 2;
      continue;
    }
    if (character === "'") {
      if (input[i + 1] === "'") {
        value += "'";
        i += 2;
        continue;
      }
      return { value, nextIndex: i + 1 };
    }
    value += character;
    i += 1;
  }
  throw new Error(`Unterminated quoted value near index ${startIndex}`);
}

function decodeEscape(character) {
  switch (character) {
    case "n":
      return "\n";
    case "r":
      return "\r";
    case "t":
      return "\t";
    case "\\":
      return "\\";
    case "'":
      return "'";
    default:
      return character;
  }
}

function parseToken(token) {
  if (!token || /^null$/i.test(token)) {
    return null;
  }
  if (/^-?\d+$/.test(token) || /^-?\d+\.\d+$/.test(token)) {
    return Number(token);
  }
  return token;
}

function normalizeKey(value) {
  return String(value ?? "").trim().toLowerCase().replace(/\s+/g, " ");
}

function toSnake(value) {
  return String(value ?? "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/&/g, " and ")
    .replace(/[^a-z0-9]+/g, "_")
    .replace(/^_+|_+$/g, "")
    .replace(/_+/g, "_");
}

function cleanText(value) {
  if (value == null) {
    return null;
  }
  const cleaned = String(value)
    .replace(/\r\n/g, "\n")
    .replace(/\r/g, "\n")
    .replace(/[ \t]+$/gm, "")
    .trim();
  return cleaned === "" ? null : cleaned;
}

function collectPrefixes(infos, prefixTypeIds) {
  const result = new Map();
  for (const row of infos) {
    if (!prefixTypeIds.has(row.info_type_id)) {
      continue;
    }
    const cleaned = cleanText(row.data);
    if (!cleaned) {
      continue;
    }
    const bucket = result.get(row.person_id) ?? [];
    bucket.push(cleaned);
    result.set(row.person_id, bucket);
  }
  return result;
}

function applyLegacyPrefix(lastName, prefixes) {
  if (!prefixes || prefixes.length === 0) {
    return lastName;
  }
  const distinctPrefixes = [...new Set(prefixes.map((value) => value.trim()).filter(Boolean))];
  if (distinctPrefixes.length === 0) {
    return lastName;
  }
  const prefixText = distinctPrefixes.join("/");
  const normalizedLastName = normalizeKey(lastName);
  const normalizedPrefix = normalizeKey(prefixText);
  if (normalizedLastName.startsWith(`${normalizedPrefix} `) || normalizedLastName === normalizedPrefix) {
    return lastName;
  }
  return `${prefixText} ${lastName}`;
}

function mapSecurityName(securityTypeId, securityTypes) {
  const securityName = securityTypes.get(securityTypeId)?.name ?? null;
  return contentSecurityNameMap.get(securityName) ?? null;
}

function ensureCategory(categorySpecs, name, display) {
  if (!categorySpecs.has(name)) {
    categorySpecs.set(name, { name, display });
  }
}

function ensureIndexInfo(indexInfoSpecs, name, display) {
  if (!indexInfoSpecs.has(name)) {
    indexInfoSpecs.set(name, { name, display });
  }
}

function mapFactionType(row, securityTypes) {
  const categoryName = mapFactionCategory(row.faction_type);
  if (!categoryName) {
    return null;
  }
  const normalizedName = normalizeKey(row.name);
  if (
    !normalizedName ||
    normalizedName === normalizeKey(row.faction_type) ||
    legacyFactionSkipNames.has(normalizedName) ||
    legacyFactionDropNames.has(normalizedName)
  ) {
    return null;
  }
  const internalName = factionCanonicalNameMap.get(normalizedName) ?? toSnake(row.name);
  return {
    name: internalName,
    display: row.name,
    categoryName,
    securityName: mapSecurityName(row.security_type_id, securityTypes),
    rankPoints: 0,
    relatedCategoryName: null,
    relatedIndexName: null,
    relatedIndexCategoryName: null,
    parentName: null,
    displayOrder: 1000,
  };
}

function mapFactionCategory(factionType) {
  switch (normalizeKey(factionType)) {
    case "sect":
      return "sect";
    case "clan":
      return "clan";
    case "domain":
    case "barony":
    case "bishopric":
      return "domain";
    case "order":
    case "gang":
      return "faction";
    default:
      return "faction";
  }
}

function mapTitleType(row, securityTypes, categorySpecs) {
  const dropdownKey = normalizeKey(row.dropdown_type);
  const labelKey = normalizeKey(row.name);
  if (legacyTitleDropKeys.has(`${labelKey}|${dropdownKey}`)) {
    return null;
  }

  if (labelKey === "autarchis") {
    return {
      name: "autarchis",
      display: row.name,
      categoryName: "sect",
      securityName: mapSecurityName(row.security_type_id, securityTypes),
      rankPoints: Number(row.points ?? 0),
      relatedCategoryName: null,
      relatedIndexName: null,
      relatedIndexCategoryName: null,
      parentName: null,
      displayOrder: 1100,
    };
  }

  if (labelKey === "justicar") {
    return {
      name: "justicar_clan",
      display: row.name,
      categoryName: "title",
      securityName: mapSecurityName(row.security_type_id, securityTypes),
      rankPoints: Number(row.points ?? 0),
      relatedCategoryName: "clan",
      relatedIndexName: null,
      relatedIndexCategoryName: null,
      parentName: null,
      displayOrder: 1200,
    };
  }

  if (labelKey === "archon") {
    return {
      name: "archon_justicar",
      display: row.name,
      categoryName: "title",
      securityName: mapSecurityName(row.security_type_id, securityTypes),
      rankPoints: Number(row.points ?? 0),
      relatedCategoryName: null,
      relatedIndexName: "justicar_clan",
      relatedIndexCategoryName: "title",
      parentName: null,
      displayOrder: 1200,
    };
  }

  let categoryName = "title";
  if (dropdownKey === "age") {
    categoryName = "age_status";
  } else if (dropdownKey === "domain" && ["visitor", "guest", "citizen", "pretendant", "claimant"].includes(labelKey)) {
    categoryName = "citizen_status";
  }

  const canonicalKey = `${labelKey}|${dropdownKey}`;
  const internalName =
    titleCanonicalNameMap.get(canonicalKey) ??
    (categoryName === "title" ? `${toSnake(row.name)}_${toSnake(row.dropdown_type)}` : toSnake(row.name));

  const fixedRelation = mappedTitleDefaultRelation(row);
  return {
    name: internalName,
    display: row.name,
    categoryName,
    securityName: mapSecurityName(row.security_type_id, securityTypes),
    rankPoints: Number(row.points ?? 0),
    relatedCategoryName: fixedRelation ? null : mapDropdownToRelatedCategory(dropdownKey, categoryName),
    relatedIndexName: fixedRelation?.name ?? null,
    relatedIndexCategoryName: fixedRelation?.categoryName ?? null,
    parentName: null,
    displayOrder: 1200,
  };
}

function mapDropdownToRelatedCategory(dropdownKey, categoryName) {
  if (categoryName === "title" || categoryName === "citizen_status") {
    if (dropdownKey === "domain") {
      return "domain";
    }
    if (dropdownKey === "order" || dropdownKey === "order_") {
      return "faction";
    }
    if (dropdownKey === "sect" || dropdownKey === "sect_") {
      return "sect";
    }
  }
  return null;
}

function mappedTitleDefaultRelation(legacyTitleType) {
  const dropdownKey = normalizeKey(legacyTitleType.dropdown_type);
  if (dropdownKey === "gangrel") {
    return { name: "gangrel", categoryName: "clan" };
  }
  if (dropdownKey === "tremere") {
    return { name: "tremere", categoryName: "clan" };
  }
  return null;
}

function mapRelationshipType(row, securityTypes, categorySpecs) {
  const entry = relationshipCanonicalMap.get(normalizeKey(row.name));
  if (!entry) {
    return null;
  }
  if (entry.categoryName === "relationship") {
    ensureCategory(categorySpecs, "relationship", categoryDisplayMap.get("relationship"));
  }
  return {
    name: entry.name,
    display: entry.display,
    categoryName: entry.categoryName,
    securityName: mapSecurityName(row.security_type_id, securityTypes),
    rankPoints: 0,
    relatedCategoryName: null,
    relatedIndexName: null,
    relatedIndexCategoryName: null,
    parentName: null,
    displayOrder: 1300,
  };
}

function applyRelationshipConnections(indexTagSpecs, relationshipConnections, relationshipInternalByLegacyId) {
  for (const row of relationshipConnections) {
    const a = relationshipInternalByLegacyId.get(row.relationship_type_id_a);
    const b = relationshipInternalByLegacyId.get(row.relationship_type_id_b);
    if (!a || !b) {
      continue;
    }
    const aSpec = indexTagSpecs.get(a);
    const bSpec = indexTagSpecs.get(b);
    if (aSpec) {
      aSpec.relatedIndexName = bSpec?.name ?? b;
      aSpec.relatedIndexCategoryName = bSpec?.categoryName ?? null;
    }
    if (bSpec && a !== b) {
      bSpec.relatedIndexName = aSpec?.name ?? a;
      bSpec.relatedIndexCategoryName = aSpec?.categoryName ?? null;
    }
  }
}

function upsertIndexTagSpec(indexTagSpecs, spec) {
  if (baselineIndexTagKeys.has(`${spec.name}|${spec.categoryName}`)) {
    return;
  }
  if (!indexTagSpecs.has(spec.name)) {
    indexTagSpecs.set(spec.name, spec);
    return;
  }
  const existing = indexTagSpecs.get(spec.name);
  existing.relatedCategoryName ??= spec.relatedCategoryName ?? null;
  existing.relatedIndexName ??= spec.relatedIndexName ?? null;
  existing.relatedIndexCategoryName ??= spec.relatedIndexCategoryName ?? null;
  existing.parentName ??= spec.parentName ?? null;
  existing.securityName ??= spec.securityName ?? null;
}

function buildMetadataRow(itemType, itemId, seenFrom, createdBy, seenUntil, deletedBy) {
  return {
    id: deriveUuid(`${itemType}:${itemId}:metadata`),
    itemType,
    itemId,
    seenFrom: formatTimestamp(seenFrom),
    seenUntil: formatTimestamp(seenUntil) ?? OLD_OPEN_END,
    createdBy,
    deletedBy,
  };
}

function formatTimestamp(value) {
  if (!value) {
    return null;
  }
  return `${String(value).replace(" ", "T")}+00`;
}

function deriveUuid(input) {
  const hash = crypto.createHash("sha1").update(input).digest("hex");
  return [
    hash.slice(0, 8),
    hash.slice(8, 12),
    `5${hash.slice(13, 16)}`,
    ((parseInt(hash.slice(16, 18), 16) & 0x3f) | 0x80).toString(16).padStart(2, "0") + hash.slice(18, 20),
    hash.slice(20, 32),
  ].join("-");
}

function renderSql(context) {
  const {
    users,
    personRows,
    infoRows,
    tagRows,
    metadataRows,
    categorySpecs,
    indexInfoSpecs,
    indexTagSpecs,
    dedupedUserPermissions,
    dedupedUserDataSecurity,
    securityNamesUsed,
  } = context;

  const orderedCategories = [...categorySpecs.values()].sort((a, b) => a.name.localeCompare(b.name));
  const orderedInfoSpecs = [...indexInfoSpecs.values()]
    .filter((spec) => !baselineIndexInfoNames.has(spec.name))
    .sort((a, b) => a.name.localeCompare(b.name));
  const orderedTagSpecs = [...indexTagSpecs.values()]
    .filter((spec) => !baselineIndexTagKeys.has(`${spec.name}|${spec.categoryName}`))
    .sort((a, b) => a.name.localeCompare(b.name));
  const lines = [];

  lines.push("-- Generated by scripts/generate-legacy-seed.mjs");
  lines.push("-- Import of legacy Hermod dump into the current schema.");
  lines.push("");

  if (securityNamesUsed.length > 0) {
    lines.push("INSERT INTO index_data_security (name)");
    lines.push("VALUES");
    lines.push(securityNamesUsed.map((name) => `    (${sql(name)})`).join(",\n"));
    lines.push("ON CONFLICT (name) DO NOTHING;");
    lines.push("");
  }

  if (orderedInfoSpecs.length > 0) {
    lines.push("INSERT INTO index_info (name, base_info)");
    lines.push("VALUES");
    lines.push(orderedInfoSpecs.map((spec) => `    (${sql(spec.name)}, FALSE)`).join(",\n"));
    lines.push("ON CONFLICT (name) DO NOTHING;");
    lines.push("");
  }

  if (orderedCategories.length > 0) {
    lines.push("INSERT INTO index_category (name)");
    lines.push("VALUES");
    lines.push(orderedCategories.map((spec) => `    (${sql(spec.name)})`).join(",\n"));
    lines.push("ON CONFLICT (name) DO NOTHING;");
    lines.push("");
  }

  if (orderedTagSpecs.length > 0) {
    lines.push("WITH desired(name, display_input, category_name, security_name, rank_points, related_category_name, view_order) AS (");
    lines.push("    VALUES");
    lines.push(
      orderedTagSpecs
        .map(
          (spec) =>
            `        (${sql(spec.name)}, ${sql(spec.display)}, ${sql(spec.categoryName)}, ${sql(spec.securityName)}, ${spec.rankPoints ?? 0}, ${sql(spec.relatedCategoryName)}, ${spec.displayOrder ?? 1500})`
        )
        .join(",\n")
    );
    lines.push(")");
    lines.push("INSERT INTO index_tag (name, category_id, index_data_security_id, rank_points, related_category_id, view_order)");
    lines.push("SELECT desired.name, category.id, security.id, desired.rank_points, related_category.id, desired.view_order");
    lines.push("FROM desired");
    lines.push("JOIN index_category category ON category.name = desired.category_name");
    lines.push("LEFT JOIN index_data_security security ON security.name = desired.security_name");
    lines.push("LEFT JOIN index_category related_category ON related_category.name = desired.related_category_name");
    lines.push("WHERE NOT EXISTS (");
    lines.push("    SELECT 1 FROM index_tag existing WHERE existing.name = desired.name AND existing.category_id = category.id");
    lines.push(");");
    lines.push("");

    const relationUpdates = orderedTagSpecs.filter((spec) => spec.relatedIndexName);
    if (relationUpdates.length > 0) {
      lines.push("WITH desired(name, category_name, related_name, related_category_name) AS (");
      lines.push("    VALUES");
      lines.push(
        relationUpdates
          .map(
            (spec) =>
              `        (${sql(spec.name)}, ${sql(spec.categoryName)}, ${sql(spec.relatedIndexName)}, ${sql(spec.relatedIndexCategoryName ?? spec.categoryName)})`
          )
          .join(",\n")
      );
      lines.push(")");
      lines.push("UPDATE index_tag target");
      lines.push("SET related_index_tag_id = related.id");
      lines.push("FROM desired");
      lines.push("JOIN index_category target_category ON target_category.name = desired.category_name");
      lines.push("JOIN index_tag related ON related.name = desired.related_name");
      lines.push("JOIN index_category related_category ON related_category.id = related.category_id AND related_category.name = desired.related_category_name");
      lines.push("WHERE target.name = desired.name AND target.category_id = target_category.id;");
      lines.push("");
    }
  }

  if (orderedInfoSpecs.length > 0) {
    lines.push("INSERT INTO translations_info (index_id, language_id, input)");
    lines.push("SELECT ii.id, v.language_id, v.input");
    lines.push("FROM (");
    lines.push("    VALUES");
    lines.push(
      orderedInfoSpecs
        .flatMap((spec) =>
          ["EN", "NL", "DE"].map((languageId) => `        (${sql(spec.name)}, ${sql(languageId)}, ${sql(spec.display[languageId] ?? spec.display.EN)})`)
        )
        .join(",\n")
    );
    lines.push(") AS v(name, language_id, input)");
    lines.push("JOIN index_info ii ON ii.name = v.name");
    lines.push("ON CONFLICT (index_id, language_id) DO UPDATE SET input = EXCLUDED.input;");
    lines.push("");
  }

  if (orderedCategories.length > 0) {
    lines.push("INSERT INTO translations_category (index_id, language_id, input)");
    lines.push("SELECT ic.id, v.language_id, v.input");
    lines.push("FROM (");
    lines.push("    VALUES");
    lines.push(
      orderedCategories
        .flatMap((spec) =>
          ["EN", "NL", "DE"].map((languageId) => `        (${sql(spec.name)}, ${sql(languageId)}, ${sql(spec.display[languageId] ?? spec.display.EN)})`)
        )
        .join(",\n")
    );
    lines.push(") AS v(name, language_id, input)");
    lines.push("JOIN index_category ic ON ic.name = v.name");
    lines.push("ON CONFLICT (index_id, language_id) DO UPDATE SET input = EXCLUDED.input;");
    lines.push("");
  }

  if (orderedTagSpecs.length > 0) {
    lines.push("INSERT INTO translations_tags (index_id, language_id, input)");
    lines.push("SELECT it.id, v.language_id, v.input");
    lines.push("FROM (");
    lines.push("    VALUES");
    lines.push(
      orderedTagSpecs
        .flatMap((spec) =>
          ["EN", "NL", "DE"].map((languageId) => `        (${sql(spec.name)}, ${sql(spec.categoryName)}, ${sql(languageId)}, ${sql(spec.display)})`)
        )
        .join(",\n")
    );
    lines.push(") AS v(name, category_name, language_id, input)");
    lines.push("JOIN index_category category ON category.name = v.category_name");
    lines.push("JOIN index_tag it ON it.name = v.name AND it.category_id = category.id");
    lines.push("ON CONFLICT (index_id, language_id) DO UPDATE SET input = EXCLUDED.input;");
    lines.push("");
  }

  renderTempTable(lines, "legacy_user_import", [
    ["id", "UUID"], ["username", "TEXT"], ["display_name", "TEXT"], ["password_hash", "TEXT"],
    ["person_entity_id", "UUID"], ["language_id", "CHAR(2)"], ["escape_website", "TEXT"],
    ["active", "BOOLEAN"], ["created_at", "TIMESTAMPTZ"], ["deleted_ind", "BOOLEAN"],
  ], users.map((row) => [
    row.user_id, row.username, row.username, row.password, row.person_id, row.language ?? "EN",
    row.escape_website, Boolean(row.active) && !Boolean(row.deleted), formatTimestamp(row.seen_from) ?? IMPORTED_AT, Boolean(row.deleted),
  ]));

  lines.push("INSERT INTO users (id, username, display_name, password_hash, email, person_entity_id, language_id, escape_website, stylesheet, active, created_at, updated_at)");
  lines.push("SELECT lu.id,");
  lines.push("       CASE WHEN EXISTS (SELECT 1 FROM users existing WHERE existing.username = lu.username AND existing.id <> lu.id)");
  lines.push("            THEN lu.username || '_legacy_' || SUBSTRING(lu.id::text, 1, 8)");
  lines.push("            ELSE lu.username");
  lines.push("       END,");
  lines.push("       lu.display_name, lu.password_hash, NULL, lu.person_entity_id, COALESCE(lu.language_id, 'EN'),");
  lines.push("       lu.escape_website, 'business', lu.active, lu.created_at, lu.created_at");
  lines.push("FROM legacy_user_import lu");
  lines.push("WHERE NOT EXISTS (SELECT 1 FROM users existing WHERE existing.id = lu.id);");
  lines.push("");

  if (dedupedUserPermissions.length > 0) {
    renderTempTable(lines, "legacy_user_permission_import", [["user_id", "UUID"], ["permission_name", "TEXT"]], dedupedUserPermissions.map((row) => [row.userId, row.permissionName]));
    lines.push("INSERT INTO user_permission (user_id, index_user_permission_id)");
    lines.push("SELECT DISTINCT lup.user_id, iup.id FROM legacy_user_permission_import lup JOIN index_user_permission iup ON iup.name = lup.permission_name");
    lines.push("ON CONFLICT (user_id, index_user_permission_id) DO NOTHING;");
    lines.push("");
  }

  if (dedupedUserDataSecurity.length > 0) {
    renderTempTable(lines, "legacy_user_data_security_import", [["user_id", "UUID"], ["security_name", "TEXT"]], dedupedUserDataSecurity.map((row) => [row.userId, row.securityName]));
    lines.push("INSERT INTO user_data_security (user_id, index_data_security_id)");
    lines.push("SELECT DISTINCT luds.user_id, ids.id FROM legacy_user_data_security_import luds JOIN index_data_security ids ON ids.name = luds.security_name");
    lines.push("ON CONFLICT (user_id, index_data_security_id) DO NOTHING;");
    lines.push("");
  }

  renderTempTable(lines, "legacy_person_import", [["id", "UUID"], ["entity_id", "UUID"], ["security_name", "TEXT"], ["current_ind", "BOOLEAN"]], personRows.map((row) => [row.id, row.entityId, row.securityName, row.currentInd]));
  lines.push("INSERT INTO person (id, entity_id, index_data_security_id, privacy_ind, current_ind)");
  lines.push("SELECT lp.id, lp.entity_id, ids.id, FALSE, lp.current_ind FROM legacy_person_import lp LEFT JOIN index_data_security ids ON ids.name = lp.security_name");
  lines.push("ON CONFLICT (id) DO NOTHING;");
  lines.push("");

  renderTempTable(lines, "legacy_info_import", [
    ["id", "UUID"], ["entity_id", "UUID"], ["index_name", "TEXT"], ["person_entity_id", "UUID"],
    ["value", "TEXT"], ["security_name", "TEXT"], ["current_ind", "BOOLEAN"],
  ], infoRows.map((row) => [row.id, row.entityId, row.indexName, row.personEntityId, row.value, row.securityName, row.currentInd]));
  lines.push("INSERT INTO info (id, entity_id, index_id, value, person_id, person_entity_id, index_data_security_id, privacy_ind, current_ind)");
  lines.push("SELECT li.id, li.entity_id, ii.id, li.value, p.id, p.entity_id, ids.id, FALSE, li.current_ind");
  lines.push("FROM legacy_info_import li");
  lines.push("JOIN index_info ii ON ii.name = li.index_name");
  lines.push("JOIN person p ON p.entity_id = li.person_entity_id");
  lines.push("LEFT JOIN index_data_security ids ON ids.name = li.security_name");
  lines.push("ON CONFLICT (id) DO NOTHING;");
  lines.push("");

  renderTempTable(lines, "legacy_tag_import", [
    ["id", "UUID"], ["entity_id", "UUID"], ["index_name", "TEXT"], ["index_category_name", "TEXT"],
    ["person_entity_id", "UUID"], ["related_tag_entity_id", "UUID"], ["related_index_name", "TEXT"],
    ["related_index_category_name", "TEXT"], ["security_name", "TEXT"], ["current_ind", "BOOLEAN"],
  ], tagRows.map((row) => [row.id, row.entityId, row.indexName, row.indexCategoryName, row.personEntityId, row.relatedTagEntityId, row.relatedIndexName, row.relatedIndexCategoryName, row.securityName, row.currentInd]));
  lines.push("INSERT INTO tag (id, entity_id, index_id, person_id, person_entity_id, related_tag_id, related_tag_entity_id, related_index_tag_id, index_data_security_id, privacy_ind, current_ind)");
  lines.push("SELECT lt.id, lt.entity_id, it.id, p.id, p.entity_id, lt.related_tag_entity_id, lt.related_tag_entity_id, related_index.id, ids.id, FALSE, lt.current_ind");
  lines.push("FROM legacy_tag_import lt");
  lines.push("JOIN index_category itc ON itc.name = lt.index_category_name");
  lines.push("JOIN index_tag it ON it.name = lt.index_name AND it.category_id = itc.id");
  lines.push("JOIN person p ON p.entity_id = lt.person_entity_id");
  lines.push("LEFT JOIN index_category ric ON ric.name = lt.related_index_category_name");
  lines.push("LEFT JOIN index_tag related_index ON related_index.name = lt.related_index_name AND (ric.id IS NULL OR related_index.category_id = ric.id)");
  lines.push("LEFT JOIN index_data_security ids ON ids.name = lt.security_name");
  lines.push("ON CONFLICT (id) DO NOTHING;");
  lines.push("");

  renderTempTable(lines, "legacy_metadata_import", [
    ["id", "UUID"], ["item_type", "TEXT"], ["item_id", "UUID"], ["seen_from", "TIMESTAMPTZ"],
    ["seen_until", "TIMESTAMPTZ"], ["created_by", "UUID"], ["deleted_by", "UUID"],
  ], metadataRows.map((row) => [row.id, row.itemType, row.itemId, row.seenFrom, row.seenUntil, row.createdBy, row.deletedBy]));
  lines.push("INSERT INTO metadata (id, item_type, item_id, seen_from, seen_until, created_by, deleted_by)");
  lines.push("SELECT lm.id, lm.item_type, lm.item_id, lm.seen_from, lm.seen_until, lm.created_by, lm.deleted_by FROM legacy_metadata_import lm");
  lines.push("ON CONFLICT (id) DO NOTHING;");
  lines.push("");

  for (const tableName of [
    "legacy_user_import",
    "legacy_user_permission_import",
    "legacy_user_data_security_import",
    "legacy_person_import",
    "legacy_info_import",
    "legacy_tag_import",
    "legacy_metadata_import",
  ]) {
    lines.push(`DROP TABLE IF EXISTS ${tableName};`);
  }
  lines.push("");
  return `${lines.join("\n")}\n`;
}

function renderTempTable(lines, tableName, columns, rows) {
  lines.push(`CREATE TEMP TABLE ${tableName} (`);
  lines.push(columns.map(([name, type]) => `    ${name} ${type}`).join(",\n"));
  lines.push(");");
  lines.push("");
  if (rows.length === 0) {
    return;
  }
  lines.push(`INSERT INTO ${tableName} (${columns.map(([name]) => name).join(", ")})`);
  lines.push("VALUES");
  lines.push(rows.map((row) => `    (${row.map((value) => sql(value)).join(", ")})`).join(",\n"));
  lines.push(";");
  lines.push("");
}

function sql(value) {
  if (value == null) {
    return "NULL";
  }
  if (typeof value === "boolean") {
    return value ? "TRUE" : "FALSE";
  }
  if (typeof value === "number") {
    return String(value);
  }
  return `'${String(value).replace(/'/g, "''")}'`;
}

function indexBy(rows, key) {
  return new Map(rows.map((row) => [row[key], row]));
}

function dedupeBy(rows, keyFn) {
  const seen = new Set();
  const deduped = [];
  for (const row of rows) {
    const key = keyFn(row);
    if (seen.has(key)) {
      continue;
    }
    seen.add(key);
    deduped.push(row);
  }
  return deduped;
}

try {
  main();
} catch (error) {
  // Parsing errors must not echo source rows or credentials.
  console.error(error.message.startsWith('Usage:') ? error.message : 'Legacy conversion failed; check external paths, input format and existing output files');
  process.exitCode = 1;
}
