# Bryggerkonkurranse – backend

Kotlin, Spring Boot, Spring Security, JPA, Liquibase, MariaDB og Maven. Bruk [frontendrepoet](https://github.com/achwell/bryggekonkurranse-frontend) for nettgrensesnittet.

Se [databaseskjema og arbeidsflyt](docs/database-and-workflows.md) for tabelloversikt, ER-diagram, kilder og konkurransens livsløp.
Åpne også [det renderte ER-diagrammet](docs/database-er-diagram.svg) direkte.

Kontroller at den innlagte SVG-en samsvarer med Mermaid-koden etter diagramendringer med `scripts/check-er-diagram.sh` fra backend-mappen. Kommandoen krever Mermaid CLI (`mmdc`). Hvis kontrollen melder at SVG-en er utdatert, rendrer du Markdown-filen til SVG og kopierer den genererte `-1.svg`-filen over `docs/database-er-diagram.svg`.

## Releasenoter

GitHub bygger releasenoter fra flettede pull requests. Sett én av labelene `Nytt`, `Forbedret`, `Feilrettet` eller `Øvrig` på hver PR; PR-tittelen brukes som tekst under kategorien. Endringer uten en av de tre første labelene samles under `Øvrig`.

## Lokal oppstart

Du trenger JDK 25, Maven 3.9.0 eller nyere og tilgang til en MariaDB-instans. Maven Wrapper (`./mvnw`) kan også brukes. Kjør SQL-en under som MariaDB-administrator, med et eget passord i stedet for plassholderen. Rettighetene gjelder databasen `bryggerkonkurranse` og dekker opprettelsen av skjemaet med Liquibase og appens databaseoperasjoner.

```sql
CREATE DATABASE IF NOT EXISTS `bryggerkonkurranse` CHARACTER SET utf8mb4;

CREATE USER IF NOT EXISTS 'bryggerkonkurranse'@'127.0.0.1'
    IDENTIFIED BY 'BYTT_TIL_ET_STERKT_PASSORD';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER
    ON `bryggerkonkurranse`.*
    TO 'bryggerkonkurranse'@'127.0.0.1';
```

Brukerens vertsdel angir hvor backenden kobler til **fra**. Eksemplet bruker lokal TCP. Hvis backenden kjører på en annen maskin, bruk backendens vertsnavn eller IP-adresse i både `CREATE USER` og `GRANT`. Finnes brukeren allerede for samme vert, bruker du det eksisterende passordet.

Sett Spring-profilen `local`, angi databasepassordet og start backenden fra dette repoet. Tilpass vert, port og brukernavn til MariaDB-instansen din.

```sh
printf 'MariaDB-passord: '
IFS= read -rs DB_PASSWORD
printf '\n'
export DB_PASSWORD
SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run
```

Liquibase oppretter hele databaseskjemaet i ett changeset fra `001-create-schema.sql`. Dette omfatter tabeller, relasjoner, triggere og låsefeltene for brukere og organisasjoner. `001-initialize-registration-state` oppretter den nødvendige startrekken separat. Typedefinisjonene legges inn etterpå som egne data-changesets og SQL-filer: Norbrygg, Brewers Association, BJCP, SHBF, DOD, World Beer Awards, Brussels Beer Challenge og European Beer Star. `999-local-demo` er et eget changeset som bare kjøres med `local`-profilen. Hovedchangeloggen støtter ikke oppgradering av tidligere databaseskjemaer: bruk en ny, tom database. Hvis du bare har slettet radene i en tidligere database, må du også bruke en ny database eller fjerne det gamle skjemaet før oppstart.

Med Spring-profilen `local` kjører Liquibase changesettet `999-local-demo` etter skjema og stildata. Det oppretter demobrukerne, konkurransene og bedømmingsdataene. Demo-dataene gjenopprettes automatisk hver mandag kl. 00:00 i tidssonen Europe/Oslo, uavhengig av Spring-profil. Reset-jobben gjør ingenting i databaser der Demo-organisasjonen ikke finnes. Profilen bruker `http://localhost:5173` som standard frontendadresse og lokal MariaDB på port 3306. For å nullstille skjema og testdata ved hver oppstart, sett `LOCAL_LIQUIBASE_DROP_FIRST=true`; standarden er å beholde databasen mellom oppstarter. Lokalt brukes SMTP på `localhost:1025` som standard. Sett `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME` og `MAIL_PASSWORD` hvis du vil sende e-post via en annen SMTP-tjeneste.

Test- og produksjonsprofilene aktiveres med `SPRING_PROFILES_ACTIVE=test` eller `SPRING_PROFILES_ACTIVE=prod`. Test lytter som standard på port 9090, produksjon på 8080; begge kan overstyres med `SERVER_PORT`. Begge krever `DB_URL`, `DB_USER` og `DB_PASSWORD`. Testprofilen bruker SMTP på `localhost:1025` som standard; produksjonsprofilen krever `MAIL_HOST`, `MAIL_USERNAME` og `MAIL_PASSWORD` (`MAIL_PORT` standarder til 587). Sesjonscookies krever HTTPS i disse profilene. CORS tillater frontend-originen for aktivt miljø, og sesjonscookies støttes på tvers av portene. Standard offentlig adresse er henholdsvis `https://test.bryggerkonkurranse.no` og `https://bryggerkonkurranse.no`; disse kan overstyres med `PUBLIC_APP_URL`. Sett `PASSWORD_RESET_FROM` for avsenderadressen ved behov. Ingen test- eller produksjonshemmeligheter skal legges i profilfilene.

Med `local` venter databasetilkoblingene i opptil fem sekunder på en metadata-lås. Hvis Liquibase får `Lock wait timeout exceeded` ved oppstart, avslutt transaksjonen som holder låsen og start appen
på nytt.

## Kontoer, roller og Swagger UI

E-postadressen i profilen brukes til innlogging og lagres med små bokstaver. Passord lagres som saltede PBKDF2-hasher. Ved oppgradering til e-postinnlogging må hver eksisterende konto ha en unik e-postadresse i profilen. Hvis en adresse mangler eller er delt av flere brukere, må profiladressene korrigeres før migreringen kan kjøres.

Lokal registrering krever fornavn, etternavn, adresse, postnummer, poststed, telefon og e-post. Telefonnummer må bestå av nøyaktig åtte siffer ved registrering og profilendring. Eksisterende ugyldige numre må korrigeres før profilen kan lagres. Mellomnavn er valgfritt. På kontosiden kan brukeren laste opp et PNG- eller JPEG-bilde på opptil 2 MB eller skjule profilbildet.

Bryggerinavn er valgfritt og kan registreres eller endres på profilen. Resultatene viser bryggerinavnet, eller personens navn hvis feltet er tomt. Navnet lagres som del av den publiserte resultatlisten og oppdateres ved ny publisering. For eldre publiserte resultater der brukeren er slettet, kan navnet være utilgjengelig.

Swagger UI kan åpnes uten innlogging på [localhost:8080](http://localhost:8080/swagger-ui.html). OpenAPI-spesifikasjonen ligger på `/v3/api-docs` og `/v3/api-docs.yaml`. Bruk **Try it out** på `POST /api/v1/auth/login` med e-postadresse og passord. Nettlesersesjonen brukes automatisk for beskyttede endepunkter, og Swagger UI henter et ferskt CSRF-token for hvert skrivende kall. Avslutt sesjonen med `POST /api/v1/auth/logout`.

Brukere kan ha rollene `ADMIN`, `ORGANIZER`, `BREWER` og `JUDGE` i valgfri kombinasjon. Den første kontoen som opprettes får `ADMIN`. Senere selvregistrerte kontoer får `BREWER`; kontoer opprettet fra brukeradministrasjonen får rollene administratoren velger. Administratorer kan endre roller etter opprettelse.

## API-versjon

API-et bruker Spring MVCs versjonering med versjonen som neste ledd etter `/api`, for eksempel `/api/v1/auth/csrf`. Innlogging og utlogging bruker samme versjonerte sti. Ustøttede versjoner på disse rutene gir HTTP 400.

```sh
curl http://localhost:8080/api/v1/auth/csrf
```

## Typedefinisjoner

Liquibase legger inn Norbryggs typedefinisjoner `2025-12-01` fra `Norbryggs_typedefinisjoner_2025-12-01.xml` med 13 kategorier og 69 ølstiler. Den legger også inn **Brewers Association** versjon `2026` fra `2026_BA_Beer_Style_Guidelines.pdf` med 10 kategorier og 169 ølstiler. Fra `bjcp.pdf` legger den inn **BJCP** med ølutgavene `2015` (123 stiler) og `2021` (128 stiler). Den samme PDF-en gir også **BJCP – Mjød** `2015` (13 stiler) og **BJCP – Sider** `2015` (11 stiler) og `2025` (16 stiler), inkludert pæresider. Hver samling har egne versjoner med kategorier, stiler, nøkkeltall og stilprofiler. En administrator kan velge standardsamling under **Typedefinisjoner**. Samlingen vises først, og Norbrygg er standard ved installasjon. Administratoren kan også sette en standardversjon per samling. Standardversjonen vises først i versjonslisten. Ved opprettelse av en konkurranse er bare standardsamlingen forhåndsvalgt. Når du legger til en samling, velges standardversjonen eller den øverste tilgjengelige versjonen hvis ingen standardversjon er konfigurert.

Innloggede kan bla i samlinger, versjoner og stiler på **Typedefinisjoner** i hovedmenyen. `ADMIN` kan opprette, redigere og slette samlinger, versjoner, kategorier og stiler fra siden.

| Metode | Sti | Operasjon |
| --- | --- | --- |
| GET, POST | `/api/v1/style-guidelines` | List eller opprett samlinger |
| GET, PUT, DELETE | `/api/v1/style-guidelines/{guidelineId}` | Hent samlingen med versjonslisten, gi den nytt navn eller slett den |
| PUT | `/api/v1/style-guidelines/{guidelineId}/default` | Velg standardsamling |
| POST | `/api/v1/style-guidelines/{guidelineId}/versions` | Opprett en versjon |
| GET, PUT, DELETE | `/api/v1/style-guidelines/{guidelineId}/versions/{versionId}` | Hent, erstatt eller slett en versjon |
| PUT | `/api/v1/style-guidelines/{guidelineId}/versions/{versionId}/default` | Velg standardversjon |

Versjoner kan også importeres fra PDF eller XML med `POST .../versions/import`; `POST .../versions/import-preview` forhåndsviser importen før den lagres.

`PUT` på en versjon erstatter hele listen med kategorier og stiler i den versjonen. Bruk `POST` for å opprette en ny utgave og beholde den gamle.

## Konkurranser

Innloggede kan se alle konkurranser, åpne typedefinisjonene de bruker og se publiserte resultater. En `ORGANIZER` som ikke er eier eller tilknyttet en konkurranse, kan ikke endre den eller se bedømmingsplanen og upubliserte vurderinger. Andre roller, som `BREWER` og `JUDGE`, gir fortsatt tilgang til egne påmeldinger og dommeroppdrag.

En bruker med `ORGANIZER` kan opprette og administrere egne konkurranser og konkurranser der brukeren er lagt til som arrangør. Dette inkluderer bidrag, bedømmingsplan og resultater. Bare konkurransens eier og `ADMIN` kan legge til og fjerne arrangører; aktuelle brukere må ha `ORGANIZER`-rollen. Mister en arrangør rollen, opphører administrasjonstilgangen, men tilknytningen beholdes til den fjernes. `ADMIN` kan administrere alle konkurranser.

En konkurranse kan bruke flere samlinger med høyst én versjon fra hver. En versjon som er valgt for en konkurranse, kan først slettes når alle konkurranser som bruker den, har fjernet eller byttet versjonen.

API-et bruker `GET` og `POST` på `/api/v1/competitions`, og `GET`, `PUT` og `DELETE` på `/api/v1/competitions/{id}`. Eieren eller en administrator kan hente og oppdatere medarrangører med `GET` og `PUT` på `/api/v1/competitions/{id}/organizers`.

Innloggede brukere med `BREWER` kan melde på bidrag av øl, mjød og sider under **Mine påmeldinger** i konkurransen. De kan redigere og trekke egne påmeldinger, med stiler fra konkurransens valgte versjoner. Påmeldingen refererer til katalogstilen og feltdefinisjonene. En katalogversjon som brukes av en påmelding eller som inneholder en valgt grunnleggende stil, er låst for redigering og sletting. Publiserte resultater beholder stilinformasjonen fra publiseringstidspunktet. Nye ølpåmeldinger krever ABV (volumprosent), IBU, EBC og bryggedato. Nye påmeldinger av mjød og sider krever ABV, produksjonsdato, sødme og karbonering. Drikketypen bestemmes av typedefinisjonssamlingen, der administratoren kan velge øl, mjød eller sider. Arrangøren kan ikke fjerne en versjon som brukes av en påmelding eller slette en konkurranse som har påmeldinger.

En administrator kan konfigurere påmeldingsfelt per stil, med fritekst eller en liste over stiler fra alle versjonene i samme typedefinisjonssamling. Hvert felt kan gjøres påkrevd. Norbrygg 13A–13E krever grunnleggende stil. For 13A og 13B er også henholdsvis frukt og grønnsaker eller krydder og urter påkrevd. Tilsetningsstoffer er valgfritt for 13A–13D og påkrevd for 13E.

Under **Bedømmingsplan** får hver stilkategori med påmeldte bidrag et eget dømmested. Arrangøren kan gi stedet navn og knytte brukere med rollen `JUDGE` til det. Dommeren må tilhøre dømmestedet for å få en tildeling i en runde der. En dommer kan ikke få oppdrag i en stilkategori der hen har et eget påmeldt bidrag. I den samlede finalen gjelder dette alle kategorier som er representert i finalen. En ny påmelding eller stilendring blir avvist hvis den kolliderer med et eksisterende dommeroppdrag.

Før første runde er opprettet kan arrangøren diskvalifisere et bidrag med en obligatorisk begrunnelse, endre begrunnelsen eller oppheve diskvalifiseringen. Begrunnelsen vises til arrangøren og bryggeren som eier bidraget. Diskvalifiserte bidrag kan ikke settes opp i runder og inngår ikke i resultatlister eller nye beregninger av antall ubedømte bidrag. Når første runde er opprettet, låses diskvalifiseringen selv om runden senere slettes.

For øl bruker dommeren dommerskjemaet med beholder, fyllingsgrad og fire kriterier. Aroma gir inntil 15 poeng, utseende 5, smak 25 og munnfølelse 5. Hvert kriterium krever en kommentar og eventuelle trekk må begrunnes. Totalen beregnes automatisk, og bryggeren kan se og laste ned skjemaene som PDF for egne bidrag når resultatet publiseres. Arrangøren kan laste ned alle publiserte dommerskjemaer samlet for konkurransen. Mjød og sider bedømmes med en samlet poengsum og tilbakemelding.

PDF-nedlasting følger språkvalget: norsk bruker den eksisterende dommerskjemamalen, mens engelsk bruker et eget oppsett med de samme bedømmingsdataene. Brukerskrevne kommentarer og stilnavn oversettes ikke. PDF-endepunktene godtar `?lang=nb` eller `?lang=en`; uten parameter brukes `Accept-Language`, med norsk som standard.

Arrangøren velger én eller flere faser i rekkefølgen innledende runde, kategorifinale og samlet finale, samt antall bidrag som skal gå videre per kategori etter hver fase. Oppsettet låses når første runde opprettes. Alle bidrag må fullføre første fase, og alle runder i den foregående fasen må lukkes før neste fase opprettes. Arrangøren oppretter neste runde med de beste bidragene per kategori forhåndsvalgt etter gjennomsnittet av gyldige bedømminger i foregående fase, og kan overstyre forslaget. Ved poenglikhet på grensen velger arrangøren mellom de likt plasserte. En første kategorifinale omfatter alle bidrag i kategorien, mens en første samlet finale omfatter alle bidrag. Starter konkurransen direkte med en finale, stenges påmelding og stilendringer når første runde opprettes. Dommerne finner prøvekode, stil, runde og dømmested under **Mine dommeroppdrag** og kan gi 0–50 poeng og skrive tilbakemelding i åpne runder.

Under **Resultater** kan arrangøren eller en administrator forhåndsvise og publisere en resultatliste. Bare bidrag med minst én ferdig bedømming rangeres. Rangeringen prioriterer fasen bidraget har kommet til. Innenfor fasen rangeres bidragene etter gjennomsnittspoeng fra lukkede runder, og likt gjennomsnitt gir delt plassering. Innloggede kan se den publiserte listen. Bryggere kan i tillegg se individuelle poeng og anonymiserte tilbakemeldinger for egne bidrag. Senere endringer blir synlige når listen publiseres på nytt.

## Ende-til-ende-test for Bryggetest

Testen krever JDK 25, Maven, Node.js 26 eller nyere, MariaDB-verktøyene `mariadb-install-db`, `mariadbd` og `mariadb` samt Chromium eller Chrome. Sjekk ut repoene side om side som `backend/` og `frontend/`. Kjør fra felles overkatalog.

```sh
npm ci --prefix frontend
mvn -f backend/pom.xml -Dtest=BryggetestEndToEndIT test
```

Testen genererer TypeScript-klienten fra backendens OpenAPI, bygger frontenden og starter en midlertidig MariaDB på localhost. Appen kjører local-profilens Liquibase-endringer mot den tomme databasen, inkludert Bryggetest-demodataene. En nettleser uten vindu logger inn som Brygger 01 og kontrollerer flightene, plasseringene, PDF-innholdet og tilgangen med deling på og av. Angi `CHROME_BIN` med stien til nettleseren hvis den ikke kan startes med kommandoen `chromium`.

Den samme CI-jobben starter også appen med `local`-profilen mot en egen tom MariaDB og kontrollerer at Bryggetest publiseres automatisk og bekreftes i oppstartsloggen.

## Ende-til-ende-test for Playwright-konkurranseløpet

Denne testen kjører fra en tom database med førstegangsregistrering. Playwright oppretter organisasjonens første administrator, separate arrangør-, brygger- og dommerkontoer, registrerer øl, setter opp paneler og flights, sender dommervurderinger, publiserer resultater og avslutter tre konkurranser. Backend-testharnesset starter en isolert midlertidig MariaDB og Spring-app; Playwright bruker appens dynamiske port.

Kjør fra felles overkatalog med `backend/` og `frontend/`:

```sh
npm ci --prefix frontend
mvn -Duser.home=/private/tmp/brygge-e2e-home -f backend/pom.xml -Dtest='BryggetestEndToEndIT#Playwright*' test
```

Krever JDK 25, Maven, Node.js 26 eller nyere og MariaDB-verktøyene `mariadb-install-db`, `mariadbd` og `mariadb`. Playwright bruker API-klienten og trenger ikke Chromium. Kommandoen velger bare Playwright-testen; uten metodefilter kjøres hele `BryggetestEndToEndIT`, som også inneholder nettlesertester som krever Chromium.

GitHub Actions kjører testen ved pull requests i begge repoene. Hver jobb tester endringen sammen med standardgrenen i det andre repoet. Legg backendens workflow og felles handling på standardgrenen før du aktiverer frontendens workflow.

- Sett Actions-variabelen `BRYGGETEST_FRONTEND_REPOSITORY` i backendrepoet til frontendens `eier/repo`.
- Sett Actions-variabelen `BRYGGETEST_BACKEND_REPOSITORY` i frontendrepoet til backendens `eier/repo`.
- For de private repoene bruker Actions `BRYGGETEST_REPOSITORY_SSH_KEY`. Legg den offentlige delen inn som en skrivebeskyttet deploy-nøkkel i repoet som skal hentes, og den private delen inn som en Actions-hemmelighet i repoet som kjører testen. `BRYGGETEST_REPOSITORY_TOKEN` med lesetilgang kan brukes som alternativ. GitHub gjør normalt ikke disse hemmelighetene tilgjengelige for pull requests fra forks.

## Bygg og OpenAPI

Kjør fra backendrepoet.

```sh
mvn test
mvn package
```

`mvn package` eksporterer OpenAPI til `target/openapi.json`. Eksporten kjører med H2 i minnet. Backendbygget kan kjøres med Maven alene.

## Drift

Sett `SESSION_COOKIE_SECURE=true` når appen serveres over HTTPS. Backend bruker en HttpOnly-sesjonscookie og CSRF-token for skrivende kall.

Tilbakestilling av passord krever SMTP. Sett `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` og eventuelle SMTP-innstillinger for autentisering og TLS. Sett `PASSWORD_RESET_FROM` til avsenderadressen og `PUBLIC_APP_URL` til appens offentlige HTTPS-adresse. For lokal utvikling støttes også HTTP på localhost.
