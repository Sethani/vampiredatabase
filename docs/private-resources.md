# Signing keys and private import inputs

Application distributions contain neither a JWT private key nor the legacy database export.
This changes current source and packaging; it does not clean historical Git/GitHub copies.
Publication remains gated separately by #102 and deployment security by #103.

## Runtime signing identity

Production uses its existing external RSA key pair without rotation. Set
`JWT_PUBLIC_KEY_LOCATION=file:/run/jwt/publicKey.pem` and
`JWT_PRIVATE_KEY_LOCATION=file:/run/jwt/privateKey.pem` and mount the protected directory
read-only. Both tunnel/VPS and legacy Certbot Compose require `JWT_KEY_DIRECTORY`.
No fallback to a committed key exists. Startup requires a readable matching RSA pair
of at least 2048 bits; errors omit key contents and paths. Keep current runtime material
and backups intact. Do not generate replacement production keys as part of this source change.

`mvn quarkus:dev` uses generated ignored `target/dev-keys/` files. Java tests create a new
temporary pair for their test resource lifecycle and remove it afterward. The Dev/Test
Compose stacks opt into local generation at container startup: keys are stored under
`/tmp/vampire-jwt`, outside image layers, and survive a restart of that container but
change when it is recreated. Existing local access tokens then need a new login. Browser
and private snapshot runners continue mounting their own generated pairs. Explicit local
key locations take precedence when both are supplied. Packaged standalone production
startup does not opt into generation.

Only run one local preview application environment at a time. These changes do not
start or stop any Cloudflare/Tailscale/SSH infrastructure.

## External legacy migration chain

The main `db/migration/schema` chain and its applied checksums are unchanged. The optional
import still uses its separate `flyway_legacy_history` table and remains disabled by default.
When import is disabled, an existing database needs no import directory at all.

Recovery/import operators must retain the exact original two-file chain outside Git and
container builds, in access-restricted storage:

- `V1__import_legacy_dump.sql` (private data; preserve original bytes/checksum).
- `V2__convert_legacy_private_security_to_privacy.sql` (matching correction; a safe template
  is retained under `scripts/legacy-import/`).

Set `APP_FLYWAY_LEGACY_IMPORT_LOCATION=filesystem:/run/private-import` and explicitly enable
`APP_FLYWAY_LEGACY_IMPORT_MIGRATE_AT_START=true` only during an approved import/recovery.
Mount the directory read-only through a reviewed local override; production deployment
does not mount or enable it automatically. Missing, incomplete or classpath locations fail.
Do not repair/drop history tables or regenerate an already applied migration to bypass
checksum validation. Private source-remediation recovery copies are retained locally under
the restricted audit storage, with a checksum manifest, rather than in this repository.

For a **new** conversion, explicitly provide a protected input file and pre-existing protected
output directory, both outside Git checkouts:

```text
node scripts/generate-legacy-seed.mjs --input PRIVATE_DUMP --output-directory PRIVATE_DIRECTORY
```

It writes the two-file chain without connecting to a database and refuses existing outputs.
On Windows, protect the output directory ACL before running it; Unix output files use mode
0600. Treat output as private even after password resets. Do not upload it as a CI artifact,
include it in a Docker context or copy it under application resources. The converter regression
uses invented UUIDs and a reserved-domain email, not anonymized production data. Normal
development seeding remains synthetic and does not read the private import.

## Distribution verification

```text
mvn -B -ntp -DskipITs=false verify
python scripts/check-distribution.py target/quarkus-app
python -m unittest discover -s scripts -p test_distribution.py -v
node --test scripts/test-legacy-converter.mjs
```

The API Docker build has an inspection stage before copying application outputs into the
runtime image. CI inspects the Maven output; backend archive export/reuse additionally
inspects the saved image, including earlier layers and nested JARs. Unsupported compression,
malformed archives and inspection limits fail closed. Scans never extract archive paths and
diagnostics omit matched values/member names. Public keys are allowed; private-key payloads,
legacy import resources and SQL bcrypt verifiers are rejected.

This guard catches known resource classes; it cannot establish that arbitrary text or images
contain no private information. The complete historical/data/rights audit remains required
before publication. Old published artifacts and caches require separately approved cleanup;
this source change neither deletes them nor validates old CI evidence for the later rewrite.

The dependency scan has a narrow exception for Netty 4.1.130.Final TLS capability-probe constants in three exact class files, verified against upstream source. Resource location and entire-class checksum must both match. Application keys, modified classes and renamed copies remain rejected; dependency upgrades require reclassification. See https://github.com/netty/netty/blob/netty-4.1.130.Final/handler/src/main/java/io/netty/handler/ssl/SslUtils.java.

The full-image scan also classifies the exact Ubuntu GnuTLS 3.8.3-1.1ubuntu3.5 library binary: its five embedded key payloads match published GnuTLS 3.8.3 cryptographic self-tests. Only its exact path and complete binary checksum are allowed; base-image upgrades require reclassification. These public probes are not application credentials. Source: https://github.com/gnutls/gnutls/blob/3.8.3/lib/crypto-selftests-pk.c.
