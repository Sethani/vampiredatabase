# Vampire Database op de VPS

Doelhost: SSH-alias `sethani-vps`, gebruiker `sethani`, Debian 13. Project `/opt/stacks/vampire-database`, backups `/opt/backups/vampire-database`. Publiek adres: https://tantalum.sethani.nl. De bestaande projectspecifieke Cloudflare Tunnel en JWT-sleutels worden hergebruikt.

## Architectuur en persistentie

Gebruik `docker-compose.tunnel.yml`, `docker-compose.tunnel-container.yml` en `docker-compose.vps.yml`, via `sh scripts/compose-vps.sh`. Applicatie- en metricspoorten worden niet gepubliceerd. Alleen PostgreSQL krijgt voor beheer de binding `127.0.0.1:15432:5432`: uitsluitend IPv4-loopback op de VPS, niet het publieke of Tailscale-interface. Alleen web en de projectspecifieke cloudflared delen het ingressnetwerk; API en database blijven op het applicatienetwerk. Alle projectservices herstarten met Docker, tenzij bewust gestopt.

Persistente gegevens:

- PostgreSQL: de actieve volume en major-versie volgen de expliciete runtime-selectors. Na de [17-naar-18-upgrade](postgres-upgrade.md): `vampiredatabase-prod_postgres18-data`, gemount op `/var/lib/postgresql`. De oorspronkelijke `vampiredatabase-prod_postgres-data` blijft als bevroren herstelkopie behouden; niet terugschakelen nadat nieuwe writes op 18 zijn toegelaten. Alle gebruikers, rechten, inhoud, refresh-tokens en Flyway-historie worden behouden.
- Uploads: `data/badges`, gemount in API en web; directories 0755, bestanden 0644. Nieuwe uploads krijgen deze leesrechten via de API.
- Secrets: `.env` en `secrets/jwt` (ongewijzigde private/public key). Directory 0700, bestanden 0600. `secrets` en `data` staan niet in Git of de Docker-buildcontext.
- Backups: `/opt/backups/vampire-database`, uitsluitend voor dit project. Migratiesnapshots staan in een subdirectory buiten normale retentie.
- Frontend en Nginxconfig zijn versiebeheerbare broncode. De anonieme PGDATA-volume van de oude backupcontainer bevat geen gebruikte applicatiedatabase; de VPS-backupcontainer gebruikt daarvoor tmpfs.
- cloudflared heeft geen lokale persistente state. Het remotely-managed token uit `.env` is voldoende; origin blijft `http://web:80`.

Linux `.env` gebruikt `JWT_KEY_DIRECTORY=./secrets/jwt`, `BADGE_DATA_PATH=./data/badges`, `BACKUP_DATA_PATH=/opt/backups/vampire-database`. De databasecredentials en tunnelidentiteit blijven gelijk. Secrets zijn nooit in Git opgenomen of als opgeloste Compose-config gelogd. Geen algemene server-, SSH-daemon- of firewallconfiguratie wordt aangepast.

## Databasebeheer via SSH over Tailscale

PostgreSQL gebruikt op de VPS-host uitsluitend `127.0.0.1:15432`. API en backup blijven intern `db:5432` gebruiken. De bestaande SSH-over-Tailscale-inrichting blijft behouden. Persoonlijke PostgreSQL-accounts, database-auditing en de gecoördineerde applicatiewachtwoordrotatie staan in [database-access.md](database-access.md). De andere Compose-omgevingen krijgen deze VPS-binding niet.

De afzonderlijk beheerde SSH-accounts, sleutels, port-forwarding en lokale tunnelclient worden niet door database-accountbeheer gewijzigd. SSH verbindt met het Tailscale-adres van de VPS; het remote forwardingdoel is altijd `127.0.0.1:15432`. Voor een gewone lokale SSH-client is het patroon:

```sh
ssh -N -o ExitOnForwardFailure=yes -L 127.0.0.1:15433:127.0.0.1:15432 <tunnelgebruiker>@<vps-tailscale-adres>
```

De databaseclient op dezelfde lokale host gebruikt daarna `127.0.0.1:15433`, database `vampiredatabase` en afzonderlijk verstrekte credentials. Lokale poort 15433 is afzonderlijk van de standaard Dev-poort 5432 en Test-poort 5434; kies een andere vrije lokale poort indien nodig. Bij een Docker-tunnelclient ligt het lokale endpoint in diens netwerknamespace en moet de clientconfiguratie daarop aansluiten. Deze wijziging configureert geen SSH-account, sleutel, tunnelclient of live service.

Na goedkeuring controleert de operator de werkelijke DB-binding met `docker inspect vampiredatabase-prod-db-1 --format '{{json .HostConfig.PortBindings}}'`: uitsluitend HostIp `127.0.0.1`, HostPort `15432` voor `5432/tcp`. Web/API/cloudflared blijven zonder hostbindings. Test daarna toegang door de SSH-tunnel; rechtstreekse toegang naar publiek/Tailscale-IP op 15432 hoort niet te werken. Geen firewallwijziging is nodig. De eerste deployment recreeert de DB-container voor de nieuwe poortbinding, met behoud van het bestaande volume; plan hiervoor een korte applicatieonderbreking.

Regressiecontrole: `python scripts/test-vps-compose.py` rendert de samengevoegde modellen met synthetische waarden en een leeg env-bestand. Er worden geen containers gestart en geen echte secrets ingelezen. CI controleert de exacte binding, behoud van opslag/credentials/netwerken en de ongewijzigde ongepubliceerde container-tunnelomgeving. `scripts/deploy-vps.sh` vereist geen lege hostbindings en hoeft niet aangepast te worden; de bestaande tunnel-smoketests gebruiken hun eigen tunnel-testomgeving. De live binding en daadwerkelijke SSH-toegang zijn pas na een goedgekeurde deployment te testen.

## Deployment

GitHub Actions gebruikt transport `vps`, webmodus `tunnel-container`, en een GitHub-hosted Linux runner. De oude Windows-runner en SSH-rollback blijven beschikbaar, maar doen bij transport `vps` geen deployments. Er is geen nieuwe VPS-runner nodig.

VPS-toegang gebruikt een aparte Actions-sleutel met `restrict,command=.../secrets/deploy-entrypoint.sh` in alleen deze gebruikersaccount. Deze staat uitsluitend `check` en `deploy <40-hex-production-sha>` toe. De bestaande inlogsleutel blijft behouden. GitHub-hostsleutelcontrole is verplicht. De VPS heeft een aparte read-only GitHub-deploysleutel voor alleen dit repository. Private sleutels en GitHub Actions Secrets worden niet gelogd.

`sh scripts/deploy-vps.sh check` controleert Docker, Compose, de checkout en de runtime-attestatie zonder deployment. De v2-operator vereist een geverifieerd release-receipt op stdin, bewaart exacte recovery-images en activeert vastgepinde API/backup/web-images. Database en tunnel worden niet opnieuw aangemaakt. DNS, databasequeries via Nginx, tunnelstatus en publieke frontendhashes moeten slagen voordat de nieuwe attestatie wordt geschreven. Zie [deployment-acceptance.md](deployment-acceptance.md) voor de eenmalige, afzonderlijk goed te keuren operatorupgrade en exact-image herstel. Gebruik geen losse marker-write om onbekende provenance te verbergen.

Deployment volgt uitsluitend op een gemergede PR van testing naar production uit hetzelfde repository, of een expliciete handmatige workflowactie op production. De automatische workflow draait op een production-branch-push en verifieert via GitHub dat exact die commit bij een gemergede Production-PR hoort. Directe pushes zonder die koppeling worden voor credentialgebruik geweigerd; metadata behoudt de gevalideerde no-deploy-route. Een release vereist vooraf eigenaarstoestemming en geslaagde CI/acceptatie. Handmatige controle: Actions > Deploy production > production > check-vps. Handmatige deployment: operation deploy. Alle Docker-opdrachten gebruiken dezelfde projectnaam; gebruik nooit down -v of volume-pruning als migratiestap.

## Gecontroleerde migratie

1. Inventariseer actieve images, composebestanden, mounts, env-namen en Git-revisie zonder secretwaarden te tonen. Pauzeer alleen de eigen deploymentworkflow tijdens de hostoverdracht.
2. Maak een onafhankelijke lokale snapshot met `scripts/snapshot-local-production.py --output <private-goedgekeurde-backupmap> --images`. Dit archiveert database, rollen, frontend, badges, bestaande dumps, runtimeconfig, sleutels, broncode en exacte applicatie-images. Controleer SHA256SUMS.json na de versleutelde overdracht.
3. Maak de doelmap privé, configureer Linux-paden en bestandsrechten, laad de bestaande images en start alleen db. Herstel rollen en de dump. `scripts/db-fingerprint.py` vergelijkt alle tabelinhoud, sequences, extensies en large objects zonder recordinhoud te printen.
4. Start alleen db/api/web/backup met `up -d --no-build --wait db api web backup`. Start cloudflared nog niet. Test frontend, API, auth-afwijzingen, badges en backup/herstel op het private Docker-netwerk. Test cron afzonderlijk in een tijdelijke one-off backupcontainer.
5. Bij de definitieve omschakeling: stop lokaal web, API, backup en cloudflared. Verifieer dat ze gestopt zijn. Maak de laatste dump, rolbackup, badgekopie en fingerprint terwijl geen applicatie meer kan schrijven. Stop daarna ook de lokale database. Verwijder geen lokale container, volume of gegevens.
6. Stop VPS-staging API/web/backup. Vervang uitsluitend de nog niet publieke VPS-stagingdatabase door de laatste dump en synchroniseer de laatste badges. Vergelijk alle hashes met de bevroren bron. Controleer expliciet dat de lokale cloudflared gestopt is voordat de VPS-tunnel start: twee connectors met onafhankelijke databases mogen nooit tegelijk verkeer ontvangen.
7. Maak `.vps-active` pas na deze controle. Start alle VPS-services inclusief cloudflared en verifieer HTTPS, redirects, API, login en data. Geen DNS-wijziging is nodig doordat dezelfde tunnelidentiteit en originnaam worden gebruikt.
8. Zet Actions transport op vps en activeer de workflow. Controleer de echte remote check/deployment. Laat de lokale stack gestopt en behoud hem als rollback.

## Backups en herstel

Offsitebeleid voor de laptop: [offsite-backup.md](offsite-backup.md). De lokale taak bewaart één nieuwste geverifieerde dump in OneDrive via SSH over Tailscale. Dit verandert de VPS-retentie niet; de aparte migratiearchieven blijven behouden.

VPS-backupcron: dagelijks 03:15 UTC (04:15 Nederlandse wintertijd, 05:15 zomertijd); 14 voltooide dumps worden bewaard. De container maakt unieke tijdelijke bestanden en publiceert een dump pas na succes. Lopende dumps tellen niet mee bij retentie. VPS-files worden 0600 en eigendom van sethani (BACKUP_UID/GID); bestaande Windows-configuraties zonder deze instellingen blijven ondersteund.

Handmatig: `sh scripts/compose-vps.sh exec -T backup /opt/vampiredatabase/backup/run-backup.sh`. Controleer bestand, eigenaar, grootte en herstelbaarheid. Bewaar vóór migratie/retentiewijzigingen een kopie van ALLE bestaande dumps buiten het rotatiepad.

Herstel een dump eerst in een nieuwe, geïsoleerde database of Docker-project, met dezelfde PostgreSQL-versie, zonder tunnel of publieke poorten. Gebruik pg_restore --exit-on-error en vergelijk de volledige fingerprint. Herstel ook badges en dezelfde JWT-sleutels. Alleen het herstellen van databasebestanden is onvoldoende voor een complete applicatierestore.

De onafhankelijke off-VPS migratiesnapshots staan in de eerder goedgekeurde OneDrive-map `VampireMigrationBackups/2026-12-08-vps` op de laptop. Dit zijn afzonderlijke bestanden, geen verwijzingen naar VPS-opslag. Een restore op de VPS en checksumvergelijking bewijzen de bruikbaarheid van deze kopie; afgeronde OneDrive-cloudsync moet de eigenaar afzonderlijk verifiëren. Voor structurele offsitebescherming moeten nieuwe VPS-dumps regelmatig naar een tweede locatie worden gekopieerd; de lokale Windows-deployrunner is daarvoor niet vereist.

## Rollback zonder split-brain

Stop EERST de VPS-cloudflared en VPS-API/web/backup, zodat geen nieuwe writes ontstaan. Exporteer eventuele nieuwe VPS-productiedata en herstel die lokaal met dezelfde sleutels en badges. Controleer fingerprints. Start pas daarna de lokale app en als laatste de lokale cloudflared. De oude lokale snapshot is alleen zonder datasynchronisatie bruikbaar als sinds de cutover geen writes plaatsvonden. Transport terugzetten naar runner is pas veilig nadat de data en actieve tunnelhost zijn teruggezet. Beide databases mogen nooit tegelijk via dezelfde tunnel actief zijn.

## Operatorvalidatie

Tijdens migratie worden initiële/finale manifests, dumpchecksums, resourcegegevens, containerstatus en publieke checks bewaard in de private migratiebackupmap. De eindrapportage in het gesprek noemt de werkelijk geverifieerde toestand. Een actieve connector bewijst niet zelfstandig dat applicatielogin en de juiste database werken; controleer ook frontend/API en de fingerprint.

## Uitgevoerd op 8 december 2026

PR #19 is met toestemming gemerged naar production (`3303ccfb9a11a25b39fde3d8126f73464c04519a`). De lokale stack is gestopt en behouden. Na de laatste synchronisatie waren alle 36 tabellen, 3 sequences, extensies en large objects identiek; fingerprint `a65756511a974fe468c5901df08138cb5a12d7e8a377ea2bbd667f6bf143ee27`. Alle 30 badgebestanden zijn gecontroleerd. De VPS-connector is pas daarna gestart. JWT-sleutels en de bestaande tunnel zijn behouden.

Frontend en API zijn publiek bereikbaar; HTTP geeft 301 met behoud van pad/query. API geeft no-store, anonieme adminaanvragen 401, vreemde Origin 403 en OpenAPI 404. De eigenaar heeft login, gegevens en badges bevestigd. Bij deze oorspronkelijke cutover draaiden alle vijf projectcontainers zonder gepubliceerde hostpoorten; de later voorbereide loopbackbinding voor databasebeheer staat hierboven beschreven. De echte Actions-deployment [48094526236](https://github.com/Sethani/vampiredatabase/actions/runs/48094526236) is geslaagd; de Windows-deploymentjobs zijn overgeslagen. Nieuwe goedgekeurde releases via testing naar production gebruiken hetzelfde VPS-pad.

Zowel een handmatige backup als een afzonderlijke crontest zijn geslaagd. De verse live-dump is volledig hersteld in een tijdelijke testdatabase; 11 gebruikers, 309 personen en 37 migraties. Alleen refresh_tokens verschilde van de bevroren bron na de nieuwe login. De tijdelijke testdatabase is daarna verwijderd. Een onafhankelijke live-dump staat naast de initial/final-snapshots in de goedgekeurde OneDrive-map: `vps-live-20261208-153116.dump`, SHA256 `e9c6e6be2538c45575526741ea268846081137214e1147732d4259203d9de93b`. Bron en gekopieerd bestand hebben dezelfde checksum.

Gemeten na ingebruikname: ongeveer 1,2–1,3 GiB totaal hostgeheugen in gebruik, circa 10 GiB beschikbaar, circa 25 GiB schijfgebruik en 165 GiB vrij. Vampire Database gebruikte ongeveer 390 MiB containergeheugen. CPU kan tijdens Java-start/build kort pieken. Plural TTS, Portainer en algemene serverinstellingen zijn ongemoeid gelaten.

### Handelingen buiten de repository

1. Wacht tot OneDrive aangeeft dat `VampireMigrationBackups/2026-12-08-vps` volledig is gesynchroniseerd.
2. Open OneDrive via de website of een ander apparaat, download `vps-live-20261208-153116.dump` en vergelijk `Get-FileHash -Algorithm SHA256 <bestand>` met bovenstaande checksum. Alleen lokale synchronisatiestatus bewijst geen herstel vanaf een ander apparaat.
3. Kopieer nieuwe VPS-dumps regelmatig naar een tweede locatie. Dagelijkse VPS-cron maakt databasebackups; deze verzorgt geen automatische offsitekopie of dagelijkse badge-/secretbackup. Bewaar ook nieuwe badges en gewijzigde secrets apart. De migratiesnapshots bevatten deze wel.
4. Laat de oude lokale productiecontainers gestopt. Start bij een eventuele rollback nooit de lokale connector voordat de VPS-connector gestopt en nieuwe productiedata teruggesynchroniseerd is.

Voor een nieuwe offsitekopie: maak via SSH eerst een backup met het hierboven genoemde commando, kies het resulterende volledige bestandsnaam onder `/opt/backups/vampire-database`, kopieer met `scp sethani-vps:/opt/backups/vampire-database/<bestandsnaam> <private-doelmap>` en vergelijk lokale SHA256 met `ssh sethani-vps sha256sum /opt/backups/vampire-database/<bestandsnaam>`. Bewaar secrets nooit in een publiek gedeelde doelmap.
