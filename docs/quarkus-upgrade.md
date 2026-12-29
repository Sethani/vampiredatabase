# Quarkus 4 migration

This application targets Quarkus 4.0.2 with Java 25 and PostgreSQL 18.
The framework upgrade does not perform a PostgreSQL major upgrade, change schema
migrations, or install the separate DNS incident collector.

## Jackson compatibility

Quarkus 4 uses Jackson 3. Core/databind imports use `tools.jackson`; Jackson
annotations continue to use `com.fasterxml.jackson.annotation`.
`SampleUserSeedRunner` uses the injected Jackson 3 mapper and catches its
`JacksonException`, retaining contextual startup failures for malformed files.
Sample-user bootstrap remains disabled by default.

OpenAPI Generator 7.28.0 remains pinned. Its `JsonDeserialize` import is mapped
to the Jackson 3 annotation in `pom.xml`, so regenerating the attendance model
does not reintroduce a Jackson 2 databind dependency. Do not repair the generated
model by hand or add Jackson 2 databind to hide incompatible generation.

Jackson 3 rejects null primitive values by default, including missing primitive
record constructor parameters. Existing optional boolean flags use the prior
false default through `quarkus.jackson.fail-on-null-for-primitives=false`.
Required boxed fields still use Bean Validation; notably, an absent/null
`attending` value is invalid. The API authorization checks are unchanged.

## Validation and release

Run `./mvnw -B -ntp -DskipITs=false verify` (or `mvnw.cmd` on Windows).
The integration suite uses isolated synthetic PostgreSQL 18 data.
`JacksonCompatibilityTest` covers generated UUID collections, ISO dates and
nullable values, optional flags versus required validation, sample-user
creation/password replacement, and contextual malformed-file failures.
Run the functional browser suite against a locally rebuilt API, including
authentication, attendance/CSV, and synthetic external badge operations.
Check packaged application resources with `scripts/check-distribution.py`.

Netty 4.2.20.Final embeds its public TLS capability-probe key in three classes.
The distribution scanner permits only the reviewed resource paths and complete
class SHA-256 digests, verified against the Maven Central sources archive and
the identical upstream tag source. Private application keys, renamed resources
and modified classes remain rejected. The prior Netty 4.1 entries are retained
for compatible retained images; there is no version-wide or package-wide bypass.

This upgrade also changes framework networking dependencies. Passing these tests
does not establish the cause or cure of the intermittent embedded Docker DNS
failure tracked in #150. Preserve that investigation independently.

Use the normal reviewed dev-ben → testing → production route. Local test results
do not replace trusted hosted CI evidence or owner approval. Do not initiate
hosted CI without considering the remaining included Actions allowance; extra
paid spending remains capped at $0.

Upstream: [Quarkus 4 migration guide](https://github.com/quarkusio/quarkus/wiki/Migration-Guide-4.0).
