# Databaseskjema og arbeidsflyt

Dokumentet beskriver det logiske skjemaet som opprettes av Liquibase og de viktigste arbeidsflytene i backend. Oppdater teksten når domenemodellen endres.

### Kilder

- [Liquibase master changelog](../src/main/resources/db/changelog/db.changelog-master.json) bestemmer produksjonens changelog-rekkefølge.
- [Grunnskjema og relasjoner](../src/main/resources/db/changelog/001-create-schema.sql) definerer tabeller, kolonner, fremmednøkler, begrensninger og tre database-triggere.
- [Singleton-initialisering](../src/main/resources/db/changelog/001-initialize-registration-state.json) oppretter starttilstanden for registrering.
- [Lokal changelog](../src/main/resources/db/changelog/db.changelog-local.json) og [lokale demo-data](../src/main/resources/db/changelog/999-local-demo.sql) gjelder lokal profil, ikke produksjonens masterkjede.
- [CompetitionStatusPolicy](../src/main/kotlin/no/bryggerkonkurranse/service/CompetitionStatusPolicy.kt) definerer lovlige statusoverganger.
- [CompetitionCreationService](../src/main/kotlin/no/bryggerkonkurranse/service/CompetitionCreationService.kt), [CompetitionUpdateService](../src/main/kotlin/no/bryggerkonkurranse/service/CompetitionUpdateService.kt) og [CompetitionEditPolicy](../src/main/kotlin/no/bryggerkonkurranse/service/CompetitionEditPolicy.kt) styrer opprettelse og redigerbarhet.
- [JudgingRoundService](../src/main/kotlin/no/bryggerkonkurranse/service/JudgingRoundService.kt), [JudgingRoundValidator](../src/main/kotlin/no/bryggerkonkurranse/service/JudgingRoundValidator.kt) og [JudgingRoundClosingService](../src/main/kotlin/no/bryggerkonkurranse/service/JudgingRoundClosingService.kt) styrer runder, faseprogresjon og lukking.
- [OrganizerEntryDisqualificationService](../src/main/kotlin/no/bryggerkonkurranse/service/OrganizerEntryDisqualificationService.kt) og [BeerEntrySubmissionService](../src/main/kotlin/no/bryggerkonkurranse/service/BeerEntrySubmissionService.kt) underbygger diskvalifikasjon og validering av påmeldingsfelt.
- [ResultsRankingService](../src/main/kotlin/no/bryggerkonkurranse/service/ResultsRankingService.kt), [BeerRankingPositionService](../src/main/kotlin/no/bryggerkonkurranse/service/BeerRankingPositionService.kt) og [CompetitionResultPublicationService](../src/main/kotlin/no/bryggerkonkurranse/service/CompetitionResultPublicationService.kt) definerer rangering og publisering.

## Databaseskjema

Alle identifikatorer er UUID-er lagret som `CHAR(36)`. Fremmednøkler og `CHECK`-begrensninger håndhever viktige koblinger og gyldige enumverdier i MariaDB.

### Kontoer og organisasjoner

- `app_users` er brukerprofilen. `user_roles` lagrer roller per bruker, og `user_judge_qualifications` dommerkvalifikasjoner.
- `local_accounts` inneholder lokal passordhash og data for passordtilbakestilling. `profile_pictures` lagrer bildeinnhold og revisjon.
- `registration_state` er en singleton som styrer førstegangsregistrering.
- `organizations` eier konkurranser; `organization_memberships` knytter brukere til organisasjoner med rolle.

### Typedefinisjoner

- `style_guidelines` er en samling (for eksempel Norbrygg eller BJCP). `style_guideline_versions` inneholder utgaver.
- `style_version_sources` bevarer kilde-/importinformasjon for en utgave. `style_guideline_settings` og `style_guideline_default_versions` angir standard samling og standardutgave.
- `style_categories` og `beer_styles` inneholder kategorier og stilbeskrivelser, med stilens `version_id` som del av relasjonen for å holde utgaver adskilt.
- `style_entry_fields` definerer konkurransespesifikke krav knyttet til stil, som fritekst eller valg fra stilkatalogen.

### Konkurranse, påmelding og bedømming

- `competitions` inneholder eier/organisasjon, datoer, status og visningsvalg. `competition_organizers` gir flere arrangører.
- `competition_style_versions` velger typedefinisjonsutgaver for konkurransen; `competition_style_categories` begrenser kategoriene. `competition_judging_stages` definerer faser og videreføringsantall.
- `beer_entries` er påmeldingen, med brygger, konkurranse, valgt stil/utgave, måledata og eventuell diskvalifikasjonsbegrunnelse. Sammensatte fremmednøkler sikrer at stilen tilhører en utgave som konkurransen faktisk bruker.
- `beer_entry_field_values` lagrer svar på dynamiske felt.
- `judging_sites` og `judging_site_judges` beskriver dømmesteder og dommere. `judging_panels` og `judging_panel_members` grupperer bedømmingen; `judging_rounds` og `judging_round_panel_members` beskriver fase/runde og deltakere.
- `judging_round_entries` kobler påmeldinger til runder. `judging_assignments` lagrer dommerens tildeling og bedømmingsdata.

### Resultater

- `competition_result_publications` markerer publiserte resultatversjoner.
- `competition_result_rows` er publiserte rangerte rader med øyeblikksbilde av resultatdata.
- `competition_result_reviews` lagrer delbare vurderinger knyttet til publiseringen.

Publisering bruker egne resultattabeller slik at offentlig resultatvisning ikke er avhengig av at senere profil- eller konkurransedata forblir uendret.

## Relasjonsoversikt

Rendret versjon: [ER-diagram som SVG](database-er-diagram.svg).

```mermaid
erDiagram
  APP_USERS ||--o| LOCAL_ACCOUNTS : credentials
  APP_USERS ||--o{ USER_ROLES : global_roles
  APP_USERS ||--o{ USER_JUDGE_QUALIFICATIONS : qualifies
  APP_USERS ||--o| PROFILE_PICTURES : picture
  APP_USERS ||--o{ ORGANIZATION_MEMBERSHIPS : organization_roles
  ORGANIZATIONS ||--o{ ORGANIZATION_MEMBERSHIPS : assigns_membership
  ORGANIZATIONS o|--o{ COMPETITIONS : owns
  APP_USERS o|--o{ COMPETITIONS : organizer
  COMPETITIONS ||--o{ COMPETITION_ORGANIZERS : assigns
  APP_USERS ||--o{ COMPETITION_ORGANIZERS : organizes
  COMPETITIONS ||--o{ COMPETITION_JUDGING_STAGES : configures
  COMPETITIONS ||--o{ COMPETITION_STYLE_VERSIONS : selects
  STYLE_GUIDELINE_VERSIONS ||--o{ COMPETITION_STYLE_VERSIONS : selected
  COMPETITIONS ||--o{ COMPETITION_STYLE_CATEGORIES : enables
  COMPETITION_STYLE_VERSIONS ||--o{ COMPETITION_STYLE_CATEGORIES : scopes
  STYLE_GUIDELINE_VERSIONS ||--o{ STYLE_CATEGORIES : contains
  STYLE_CATEGORIES ||--o{ BEER_STYLES : contains
  STYLE_GUIDELINES ||--o{ STYLE_GUIDELINE_VERSIONS : versions
  STYLE_GUIDELINE_VERSIONS ||--o| STYLE_VERSION_SOURCES : source
  STYLE_GUIDELINES o|--o{ STYLE_GUIDELINE_SETTINGS : default
  STYLE_GUIDELINES ||--o| STYLE_GUIDELINE_DEFAULT_VERSIONS : default_version
  STYLE_GUIDELINE_VERSIONS ||--o{ STYLE_GUIDELINE_DEFAULT_VERSIONS : version
  COMPETITIONS ||--o{ COMPETITION_JUDGE_NUMBERS : numbers
  COMPETITIONS ||--o{ BEER_ENTRIES : receives
  APP_USERS ||--o{ BEER_ENTRIES : submits
  BEER_STYLES ||--o{ BEER_ENTRIES : classifies
  BEER_STYLES ||--o{ STYLE_ENTRY_FIELDS : defines
  BEER_ENTRIES ||--o{ BEER_ENTRY_FIELD_VALUES : answers
  STYLE_ENTRY_FIELDS ||--o{ BEER_ENTRY_FIELD_VALUES : field
  BEER_STYLES o|--o{ BEER_ENTRY_FIELD_VALUES : base_style
  COMPETITIONS ||--o{ JUDGING_SITES : has
  JUDGING_SITES ||--o{ JUDGING_SITE_JUDGES : assigns
  APP_USERS ||--o{ JUDGING_SITE_JUDGES : eligible
  COMPETITIONS ||--o{ JUDGING_PANELS : groups
  JUDGING_SITES o|--o{ JUDGING_PANELS : hosts
  JUDGING_PANELS ||--o{ JUDGING_PANEL_MEMBERS : contains
  APP_USERS ||--o{ JUDGING_PANEL_MEMBERS : joins
  JUDGING_SITES ||--o{ JUDGING_ROUNDS : hosts
  JUDGING_PANELS o|--o{ JUDGING_ROUNDS : manages
  JUDGING_ROUNDS ||--o{ JUDGING_ROUND_PANEL_MEMBERS : snapshots
  JUDGING_ROUNDS ||--o{ JUDGING_ROUND_ENTRIES : includes
  BEER_ENTRIES ||--o{ JUDGING_ROUND_ENTRIES : advances
  JUDGING_ROUNDS ||--o{ JUDGING_ASSIGNMENTS : collects
  BEER_ENTRIES ||--o{ JUDGING_ASSIGNMENTS : judged
  APP_USERS ||--o{ JUDGING_ASSIGNMENTS : judges
  COMPETITIONS ||--o| COMPETITION_RESULT_PUBLICATIONS : publishes
  COMPETITION_RESULT_PUBLICATIONS ||--o{ COMPETITION_RESULT_ROWS : snapshots
  COMPETITION_RESULT_ROWS ||--o{ COMPETITION_RESULT_REVIEWS : contains
```

Diagrammet viser alle 34 tabellene i applikasjonsskjemaet. `USER_ROLES` inneholder globale kontoroller (`BREWER`, `MASTER`); `ORGANIZATION_MEMBERSHIPS` knytter en bruker til en organisasjon med organisasjonsrolle (`ADMIN`, `ORGANIZER`, `JUDGE`). De er to separate rollelag. Jeg kontrollerte relasjonene mot hele `db.changelog-master.json`-kjeden. Etter `001-create-schema.json` inneholder masterkjeden initiering av singleton-raden og import av typedefinisjoner; disse importene legger inn katalogdata, men oppretter ikke tabeller eller fremmednøkler. Grunnskjemaet oppretter også tre triggere som håndhever konkurransetilhørighet for runde/panel og runde/bidrag. `db.changelog-local.json` legger til lokal demo-data og er ikke del av produksjons-masterkjeden. Koblingene i diagrammet er eksplisitte fremmednøkler; `registration_state` er frittstående. Enkelte ID-er som `judge_id` i `competition_judge_numbers` er med hensikt ikke FK-beskyttet i skjemaet.

## Tabeller og felt

`NULL` betyr at feltet er valgfritt. UUID-felt (`CHAR(36)`) er vist som `UUID`; `BOOLEAN` og `DATE` tilsvarer SQL-typene i migreringen. Unike nøkler og fremmednøkler er oppsummert etter tabell. Denne oversikten beskriver feltene i grunnskjemaet; importskript og senere migreringer kan fylle eller justere innholdet.

### Kontoer og organisasjoner

| Tabell | Felter | Nøkler og betydning |
| --- | --- | --- |
| `app_users` | `id UUID`, `display_name`, `first_name`, `middle_name`, `last_name`, `address`, `zip`, `city`, `phone`, `email`, `brewery_name`, `profile_picture_source`, `judge_active`, `locked` | PK `id`; unik `email`. Profil, bryggernavn, dommeraktivitet og kontolås. Bildekilde: `CUSTOM` eller `NONE`. |
| `local_accounts` | `user_id UUID`, `password_hash`, `reset_token_hash`, `reset_requested_at`, `reset_email` | PK/FK `user_id` → `app_users`; unik reset-tokenhash. Lokal autentisering og passordtilbakestilling. |
| `user_roles` | `user_id UUID`, `role` | PK (`user_id`,`role`); FK til bruker. SQL-check tillater `BREWER` og `MASTER`, som er de globale kontorollene. `ADMIN`, `ORGANIZER` og `JUDGE` er organisasjonsroller lagret i `organization_memberships.role`, ikke verdier i `user_roles`. |
| `user_judge_qualifications` | `user_id UUID`, `qualification` | PK (`user_id`,`qualification`); kvalifikasjon: `NORBRYGG`, `BJCP`, `SHBF`, `OTHER`, `NOT_CERTIFIED`. |
| `profile_pictures` | `user_id UUID`, `revision UUID`, `content MEDIUMBLOB` | PK/FK `user_id`; binært bildeinnhold. |
| `registration_state` | `id UUID`, `first_user_created BOOLEAN` | Singleton med fast ID `00000000-0000-0000-0000-000000000001`. |
| `organizations` | `id UUID`, `name`, `organization_number`, `logo_data_url`, `locked` | PK `id`; unikt navn og organisasjonsnummer. |
| `organization_memberships` | `id UUID`, `organization_id UUID`, `user_id UUID`, `role` | PK `id`; unik kombinasjon organisasjon/bruker/rolle; begge FK-er slettes med forelder. |

### Typedefinisjoner og stilfelt

| Tabell | Felter | Nøkler og betydning |
| --- | --- | --- |
| `style_guidelines` | `id UUID`, `name`, `beverage_type` | PK `id`; unikt navn; type `BEER`, `MEAD` eller `CIDER`. |
| `style_guideline_versions` | `id UUID`, `guideline_id UUID`, `label` | PK `id`; unik utgaveetikett per samling; FK til samling. |
| `style_version_sources` | `version_id UUID`, `source_json`, `original_file BOOLEAN`, `import_source_json` | PK/FK `version_id`; kilde og importmetadata som JSON. |
| `style_guideline_settings` | `id UUID`, `default_guideline_id UUID` | Singleton; valgfri standard typedefinisjon. |
| `style_guideline_default_versions` | `guideline_id UUID`, `version_id UUID` | PK `guideline_id`; sammensatt FK sikrer at standardutgaven tilhører samlingen. |
| `style_categories` | `id UUID`, `version_id UUID`, `category_number INT`, `name` | PK `id`; unik kategorinummer per utgave. |
| `beer_styles` | `id UUID`, `category_id UUID`, `version_id UUID`, `style_code`, `name`, `updated DATE`, `updated_notes`, `notes`, `og_min/max`, `fg_min/max`, `abv_min/max`, `ibu_min/max`, `ebc_min/max`, `aroma`, `look`, `flavor`, `mouthfeel`, `examples` | PK `id`; unik stilkode per kategori. Sammensatt FK til kategori og utgave. `OG`/`FG` er densitet; `ABV`, `IBU`, `EBC` er alkohol, bitterhet og fargeintervaller. |
| `style_entry_fields` | `style_id UUID`, `field_order INT`, `field_id UUID`, `label`, `field_type`, `is_required BOOLEAN` | PK (`style_id`,`field_order`); unik `field_id` per stil; type `TEXT` eller `BASE_STYLE`. |

### Konkurranser og påmeldinger

| Tabell | Felter | Nøkler og betydning |
| --- | --- | --- |
| `competitions` | `id UUID`, `organization_id UUID`, `open_to_all_brewers BOOLEAN`, `organizer_id UUID`, `name`, `event_date DATE`, `registration_deadline DATE`, `description`, `judging_started BOOLEAN`, `share_category_reviews BOOLEAN`, `show_judge_names BOOLEAN`, `status` | PK `id`; status `PLANNING`, `REGISTRATION`, `JUDGING`, `COMPLETED` eller `ARCHIVED`. Eier/organisasjon, datoer og publiseringsvalg. |
| `competition_judging_stages` | `competition_id UUID`, `stage`, `stage_position INT`, `advance_count INT` | PK konkurranse/fase; unik posisjon. Fase er `PRELIMINARY`, `CATEGORY_FINAL` eller `OVERALL_FINAL`; finalen har ikke `advance_count`. |
| `competition_organizers` | `competition_id UUID`, `user_id UUID` | PK paret; mange-til-mange mellom konkurranse og medarrangør. |
| `competition_style_versions` | `competition_id UUID`, `version_id UUID` | PK paret; typedefinisjonsutgaver valgt for konkurransen. |
| `competition_style_categories` | `competition_id UUID`, `version_id UUID`, `category_number INT` | PK konkurranse/utgave/kategori; valgte kategorier innen valgte utgaver. |
| `competition_judge_numbers` | `competition_id UUID`, `judge_id UUID`, `judge_number INT` | PK konkurranse/dom­mer; unikt dommernummer innen konkurransen. |
| `beer_entries` | `id UUID`, `competition_id UUID`, `brewer_id UUID`, `name`, `description`, `disqualification_comment`, `style_id UUID`, `style_version_id UUID`, `abv`, `ibu`, `ebc`, `brew_date DATE`, `production_date DATE`, `sweetness`, `carbonation` | PK `id`; konkurranse/bidrag unikt. Stil må finnes i valgt versjon. Øl bruker ABV/IBU/EBC/bryggedato; mjød/sider ABV/produksjonsdato/sødme/karbonering. |
| `beer_entry_field_values` | `entry_id UUID`, `style_id UUID`, `field_id UUID`, `field_value`, `base_style_id UUID` | PK bidrag/felt; enten fritekst eller referanse til grunnstil (`CHECK` tillater ikke begge). |

### Dømming og resultater

| Tabell | Felter | Nøkler og betydning |
| --- | --- | --- |
| `judging_sites` | `id UUID`, `competition_id UUID`, `version_id UUID`, `category_number INT`, `name` | PK `id`; høyst ett dømmested per kategori/utgave/konkurranse. |
| `judging_site_judges` | `site_id UUID`, `judge_id UUID` | PK paret; dommere knyttet til dømmested. |
| `judging_panels` | `id UUID`, `competition_id UUID`, `site_id UUID`, `name` | PK `id`; valgfritt dømmested; panel tilhører konkurranse. |
| `judging_panel_members` | `panel_id UUID`, `judge_id UUID`, `member_position INT` | PK panel/dom­mer; unik posisjon per panel. |
| `judging_rounds` | `id UUID`, `competition_id UUID`, `site_id UUID`, `stage`, `name`, `closed BOOLEAN`, `panel_managed BOOLEAN`, `panel_id UUID` | PK `id`; fasebegrensning; valgfritt panel; `closed` styrer om bedømmingen er avsluttet. |
| `judging_round_panel_members` | `round_id UUID`, `judge_id UUID`, `member_position INT` | PK runde/dom­mer; unik posisjon per runde. |
| `judging_round_entries` | `competition_id UUID`, `round_id UUID`, `entry_id UUID` | PK runde/bidrag; sammensatte FK-er sikrer at runde og bidrag er fra samme konkurranse. |
| `judging_assignments` | `id UUID`, `entry_id UUID`, `judge_id UUID`, `score INT`, `feedback`, `round_id UUID`, `sheet JSON`, `review_date DATE` | PK `id`; unik runde/bidrag/dom­mer; poeng 0–50; JSON-skjema for kriteriesvar. |
| `competition_result_publications` | `id UUID`, `competition_id UUID`, `published_at DATETIME(6)`, `unscored_entries INT` | PK `id`; unik konkurranse, altså én gjeldende publisering per konkurranse. FK til konkurranse med kaskadesletting. Tidspunkt og antall bidrag uten poeng ved publisering. |
| `competition_result_rows` | `id UUID`, `publication_id UUID`, `entry_id UUID`, `brewer_id UUID`, `placing INT`, `entry_name`, `brewery_name`, `disqualified BOOLEAN`, `average_score DOUBLE`, `review_count INT`, `style_id UUID`, `style_version_id UUID`, `guideline_name`, `version_label`, `category_number INT`, `category_name`, `style_code`, `style_name`, `judging_stage` | PK `id`; unik kombinasjon publisering/bidrag; FK til publisering med kaskadesletting. Inneholder rangering, poeng og øyeblikksbilde av brygger-, stil- og faseinformasjon. `judging_stage` kan være NULL. |
| `competition_result_reviews` | `result_id UUID`, `review_order INT`, `score INT`, `feedback`, `round_name`, `sheet JSON`, `review_date DATE`, `round_id UUID`, `round_stage`, `judge_name`, `judge_number INT` | PK (`result_id`,`review_order`); FK til resultatlinje med kaskadesletting. Publiserte vurderinger sorteres med `review_order`; dommer- og rundedata er øyeblikksbilder og kan være NULL. `sheet` må være gyldig JSON. |

## Arbeidsflyt

1. **Konto og tilgang.** Brukeren registreres eller opprettes administrativt og får roller. Autorisasjonen kombinerer rolle med eierskap/arrangørtilknytning til konkurransen.
2. **Oppsett.** Administrator vedlikeholder typedefinisjoner og standarder. Arrangøren oppretter konkurransen, velger versjoner/kategorier, arrangører, datoer og bedømmingsfaser.
3. **Påmelding.** Bryggeren velger en stil fra en versjon konkurransen har valgt, fyller inn påkrevde måledata og dynamiske felt og sender inn. Tjenestene validerer status, eierskap, stiltilknytning og dommerkonflikter.
4. **Planlegging.** Arrangøren setter opp dømmesteder, dommere, paneler og runder. Dommeroppdrag må være forenlige med dommerens egne påmeldinger. Når første runde opprettes, låses faseoppsettet og diskvalifikasjonsreglene.
5. **Bedømming og progresjon.** Dommere leverer vurderinger i åpne runder. Arrangøren lukker alle runder i fasen før neste fase opprettes; videreførte bidrag foreslås etter gyldige poengsnitt, med manuell håndtering av grenseuavgjort.
6. **Publisering.** Arrangøren forhåndsviser og publiserer. Rangeringen bygger på hvor langt bidraget kom og snitt fra lukkede runder. Publiserte rader og eventuelle delbare vurderinger lagres som resultatgrunnlag.

## Detaljert livsløp for en konkurranse

### 1. Opprettelse og planlegging (`PLANNING`)

En arrangør oppretter konkurransen med navn, eventuell organisasjon, datoer og beskrivelse. Oppretteren blir eier; flere brukere med arrangørtilgang kan knyttes til konkurransen. Ny konkurranse kan starte i `PLANNING` eller `REGISTRATION`. Arrangøren velger typedefinisjonsutgaver og kategorier som konkurransen skal bruke, og konfigurerer eventuelle faser i fast rekkefølge: innledende runde, kategorifinale og samlet finale. For innledende runde og kategorifinale angis hvor mange bidrag som går videre per kategori; samlet finale har ikke videreføringsantall. Konkurransens katalogvalg gjør at stilreferanser i påmeldinger kan valideres mot riktig utgave.

Arrangøren kan også konfigurere påmeldingsfelt for stilene, dømmesteder per kategori og dommere ved hvert sted. Paneler og panelmedlemmer kan organiseres før eller under planleggingen. Roller gir ikke i seg selv tilgang til å endre en konkurranse: brukeren må være eier, tilknyttet arrangør eller administrator.

### 2. Påmeldingsperiode (`REGISTRATION`)

Overgangen `PLANNING` → `REGISTRATION` åpner påmeldingen. I `REGISTRATION` kan bryggere opprette bidrag; tjenestene validerer tilgang/åpen konkurranse, måledata og stil. Hvert bidrag peker til konkurransen, bryggeren og en stil/utgave som konkurransen har valgt. Feltreglene bestemmer hvilke tilleggsopplysninger som kreves. Påmeldingsendepunktene håndhever egne regler for redigering og sletting; konkurranseoppdatering i denne statusen låser navn, dato, frist og katalog-/kategoriutvalg, men tillater enkelte andre oppsettvalg. Overgang tilbake til `PLANNING` er bare tillatt hvis konkurransen ennå ikke har bidrag.

Før første runde kan arrangøren diskvalifisere et bidrag med begrunnelse, endre begrunnelsen eller oppheve diskvalifikasjonen. Diskvalifiserte bidrag skal ikke inngå i rundeoppsett eller rangering. Nye bidrag og stilendringer valideres mot eksisterende dommeroppdrag slik at dommere ikke bedømmer egne bidrag.

### 3. Oppstart av bedømming (`JUDGING`)

Overgangen `REGISTRATION` → `JUDGING` er en eksplisitt statusendring; den skjer ikke automatisk når en runde opprettes. Overgangen er bare tillatt når konkurransen har minst én flight og hvert bidrag er plassert i en flight. Både brukergrensesnittet og backend håndhever dette; arrangøren får se en forklaring hvis oppsettet ikke er klart. Arrangøren oppretter første runde separat og velger bidrag, dømmested, fase og dommere/panel. Så snart det finnes minst én runde, faseoppsettet låses. Opprettelse av en runde setter også `judging_started`; det er denne markeringen (ikke status alene) som låser diskvalifikasjoner. Rundeoppretting er tillatt i `PLANNING`, `REGISTRATION` og `JUDGING`, men ikke i `COMPLETED` eller `ARCHIVED`. Bidrag og runder har egne endepunkter og regler; statusovergangen til `JUDGING` er den sentrale sperren for å lukke runder og publisere.

Runden kobler valgte, ikke-diskvalifiserte bidrag til dømmestedet. Dommerne får oppdrag ut fra rundeoppsettet. En dommer kan ikke bedømme eget bidrag; ved samlet finale gjelder kollisjonskontrollen bidragenes kategorier. Tildelinger og skjema lagres per runde, bidrag og dommer.

### 4. Bedømming og lukking av runder

Dommerne fyller ut og lagrer sine vurderinger mens runden er åpen. For øl inneholder skjemaet kriteriepoeng og kommentarer; mjød og sider bruker samlet poengsum og tilbakemelding. Lukking krever at alle aktive bidrag i runden har fullførte vurderinger. I panelstyrt runde må hvert aktivt bidrag ha fullført vurdering fra hvert panelmedlem, og tildelingene må fortsatt være gyldige. Videre fase kan ikke opprettes før alle rundene i foregående fase er lukket.

### 5. Videreføring mellom faser

Når foregående fase er ferdig, foreslår klient-/rundeoppsettet bidrag som går videre basert på vurderinger fra foregående fase og konfigurert antall per kategori. Arrangøren velger bidragene ved å opprette neste runde; tjenesten validerer faseorden, kategori og runder. Ved poenglikhet på grensen håndteres valget eksplisitt av arrangøren. En første kategorifinale kan omfatte alle bidrag i kategorien, og en første samlet finale kan omfatte alle bidrag, i samsvar med konkurranseoppsettet.

Prosessen gjentas for hver konfigurert fase. Bidragets høyeste fullførte fase påvirker senere rangering; et bidrag uten ferdig bedømming blir ikke rangert.

### 6. Avslutning og publisering (`COMPLETED`, eventuelt `ARCHIVED`)

Arrangøren forhåndsviser resultatene og publiserer dem mens konkurransen er i `JUDGING`. Publisering krever minst ett rangert bidrag. Bare ikke-diskvalifiserte bidrag med ferdig, gyldig vurdering i lukket runde rangeres. For rangering brukes vurderinger fra bidragets høyeste bedømte fase; høyere fase går foran lavere, og snittet innen fasen bestemmer plassering. Lik poengsum gir delt plassering. Publiseringen lagrer resultatlinjer med navn, bryggernavn, stilkontekst, fase, poengsnitt og antall rangeringsvurderinger som øyeblikksbilde. Vurderingsdata lagres under resultatlinjen, og antall urangerte bidrag registreres.

Innloggede kan se publiserte resultater. Bryggeren kan i tillegg se egne individuelle poeng og delte tilbakemeldinger; deling/anonymisering følger konkurransens visningsvalg. Arrangør eller administrator kan publisere på nytt etter senere endringer; samme publiseringsrad oppdateres med nytt tidspunkt og nye resultatlinjer, den erstatter altså tidligere publiserte snapshot-data. Status kan settes til `COMPLETED` fra `JUDGING` selv om tjenesten for statusendring ikke krever at alle runder er lukket. Fullføring og publisering er dermed separate handlinger. `COMPLETED` kan åpnes igjen som `JUDGING`, og kan arkiveres; `ARCHIVED` kan settes tilbake til `COMPLETED`.

### Status og låsing

Tillatte statusoverganger er `PLANNING` → `REGISTRATION`; `REGISTRATION` → `JUDGING` eller tilbake til `PLANNING` hvis det ikke finnes bidrag; `JUDGING` → `COMPLETED`, eller tilbake til `REGISTRATION` bare hvis ingen bedømming er utført og fristen ikke er passert; `COMPLETED` → `JUDGING` eller `ARCHIVED`; `ARCHIVED` → `COMPLETED`. Samme status kan lagres på nytt. Statusen `JUDGING` er påkrevd for å lukke runder og publisere resultater. Rundeoppretting alene endrer ikke status. Faseoppsett låses når første runde finnes; diskvalifikasjoner låses når `judging_started` er satt ved rundeoppretting. Konkurransens redigerbare felt varierer etter status, så statusfeltet alene gir ikke fullstendig bilde av hvilke operasjoner som er tilgjengelige.

## Status og vedlikehold

Konkurransestatus er `PLANNING`, `REGISTRATION`, `JUDGING`, `COMPLETED` eller `ARCHIVED`. Gyldige overganger og tidspunkt for låsing styres av domenetjenestene, ikke bare av databaseverdien. Ved endringer i skjemaet, se både master-changelog og etterfølgende endringer; `001-create-schema.sql` beskriver grunnmodellen, ikke nødvendigvis alle senere kolonner.
