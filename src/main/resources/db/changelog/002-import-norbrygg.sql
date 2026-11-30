--liquibase formatted sql

--changeset bryggerkonkurranse:002-import-norbrygg
-- Kilde: Norbryggs_typedefinisjoner_2025-12-01.xml (Norbrygg).
INSERT INTO style_guidelines (id, name) VALUES
    ('129e9e59-3e19-5934-806b-3c608799805c', 'Norbrygg');

INSERT INTO style_guideline_versions (id, guideline_id, label) VALUES
    ('4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '129e9e59-3e19-5934-806b-3c608799805c', '2025-12-01');

INSERT INTO style_categories (id, version_id, category_number, name) VALUES
    ('a8bb6331-2187-55cb-af01-8323e68f8a22', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '1', 'Lys lager'),
    ('0d7277f2-d2dc-5a16-bc2b-5d6c01b4d1b4', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '2', 'Mørk lager'),
    ('78117d7f-f9ce-5088-a0ac-799c238c6709', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '3', 'Bock'),
    ('3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '4', 'Lys ale'),
    ('272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '5', 'Mørk ale'),
    ('887289af-5f74-58cb-8d57-f9b215428fd6', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '6', 'India Pale Ale (IPA)'),
    ('5c6c68f8-3290-5c21-91e0-bb49cb42cd60', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '7', 'Hveteøl'),
    ('ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '8', 'Porter/stout'),
    ('52d184dc-771e-556e-bf35-7dfe813d2d80', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '9', 'Lys belgisk øl'),
    ('b4f37b07-100c-5cb7-a125-3c173536ce5b', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '10', 'Mørk belgisk øl'),
    ('bf395d36-b521-541e-a70e-89af5825e5dd', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '11', 'Syrlig øl'),
    ('b820a2f6-87e2-5d5b-b166-d653b7cc00cf', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '12', 'Norske tradisjonsøl'),
    ('00595932-7481-500d-907a-86b744f3e7d7', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', '13', 'Spesialøl');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, updated, updated_notes, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, ibu_min, ibu_max, ebc_min, ebc_max, aroma,
                         look, flavor, mouthfeel, examples)
VALUES ('097c85ad-5e8c-5270-82fa-bda6fb451b59', 'a8bb6331-2187-55cb-af01-8323e68f8a22', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Internasjonal lager', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Versjon av pilsnerølet uten kraftige aromaer og smaker. Stilmessig kan en skille mellom europeiske utgaver med sterkere humlepreg og andre med mindre smak og aroma. Gjærtypen vil kunne gi svake særpreg, men disse skal i sum ikke være for kraftige. Noen av typene har mer maltaroma og -smak enn andre.',
        '1044', '1050', '1008', '1012', '4.5', '5.3', '18', '25', '6', '12',
        'Svak til merkbar aroma av malt, kan være kornaktig, kjeks og sukkeraktig, søtlig. Fraværende til svak aroma av adjunkter som mais dersom dette er brukt. Svak til merkbar humlearoma, gjerne blomsteraktig eller med særpreg som sitrus eller jordaktig. Gjærtypen til bryggeriet gir fraværende til svakt særpreg som svovel, DMS, diacetyl og/eller fruktestere, men skal ikke være for kraftig totalt sett.',
        'Lys halmgul til gylden. Klar. Lett skum.',
        'Smak er svakere enn aroma, der særpregene fra aroma finnes igjen. Fraværende til svak maltsødme av lyst malt, gjerne med kjeks. Svak til merkbar humlesmak og -bitterhet. Bitterhet skal balansere sødmen.',
        'Lett kropp. Lav til middels karbonering.', 'Carlsberg, Heineken, Grøn Tuborg, Birra Moretti, San Miguel, Peroni Nastro Azzurro, Corona, Sol, Kirin, Asahi, Singha.'),
       ('8bf879ab-54c3-5a94-a72b-fbb0ec749363', 'a8bb6331-2187-55cb-af01-8323e68f8a22', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Tsjekkisk pilsner', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Tsjekkisk pilsner er lettdrikkelig og kjennetegnes av tydelig maltfylde og sødme, balansert med Saaz-humle eller andre krydder- eller urtepregede humletyper. Diacetyl er ofte en del av karakteren.',
        '1046', '1052', '1012', '1017', '4.1', '5', '35', '45', '7', '15',
        'Merkbar til tydelig krydret humleduft. Merkbar til tydelig maltaroma av brød og/eller kjeks. Fraværende til tydelig diacetyl.', 'Gylden, med lyst skum. Klar til lett tåkete.',
        'Merkbar til tydelig smak av lyst malt med preg av lyst eller lett ristet brød eller kjeks, balansert av krydret humlesmak og humlebitterhet. Fraværende til tydelig diacetyl. Lang, bitter ettersmak.',
        'Medium kropp. Middels karbonering, lavere enn de fleste undergjærede øltyper.', 'Pilsner Urquell, Budweiser Budvar, Staropramen Pilsner.'),
       ('967ba14c-bff5-59ce-aa9c-de2c9b2b5eb7', 'a8bb6331-2187-55cb-af01-8323e68f8a22', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Tysk pilsner', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Tysk pilsner er et lyst og tørt pilsnerøl med markant humlebitterhet og humlearoma. En ren smaks- og aromaprofil gjør at ølet fremstår som friskt og lettdrikkelig. Dimetylsulfid (DMS) er en del av aroma- og smaksbildet og bidrar ofte til kompleksiteten. Pilsner fra Sør-Tyskland er ofte mindre bitter og mer maltpreget enn eksempler fra Nord-Tyskland.',
        '1045', '1050', '1006', '1012', '4.5', '5.3', '20', '40', '4', '8',
        'Tydelig til kraftig humlearoma, oftest med preg av blomster, men kan også ha urter og/eller svake sitrusnoter. Svak til kraftig DMS. Merkbar til tydelig lys maltaroma, ofte med karakter av tørket gress, korn, lyst brød, brødskorpe, kjeks og/eller honning. Humlearomaen er mer markant enn maltaromaen.',
        'Halmgul til lyst gyldengul. Klart. Middels til kraftig hvitt skum som er fast og holder seg lenge.',
        'Humlesmak og humlebitterhet er mer fremtredende enn smak av malt, men fortsatt balansert. Tydelig til kraftig humlebitterhet og humlesmak, oftest med preg av blomster, men kan også ha urter og/eller svake sitrusnoter. Svak til kraftig DMS. Merkbar til tydelig sødme. Merkbar til tydelig maltsmak med karakter av tørket gress, korn, lyst brød og/eller honning. Bitter og tørr avslutning. En svak metallisk-skarp smak og/eller avslutning kan forekomme.',
        'Lett til medium kropp. Middels til høy karbonering. Kan ha svakt prikkende munnfølelse.', 'Jever Pilsener.
König Pilsener. 
Radeberger Pilsner: maltpreget. 
Flensburger Pilsener: kraftig bitterhet, tørr avslutning, bitter ettersmak. 
Krombacher Pils: fruktig. 
Lübzer Pils: honning, tørr, svak metallisk. 
Veltins Pilsener: kraftig DMS. 
Warsteiner Pilsener: lite aroma og smak, syrlig ettersmak. 
Bitburger Premium: lite aroma og smak. 
Friedenfelser Pils: metallisk-skarp. 
Lederer Pils: maltpreget, metallisk-skarp avslutning. 
Weltenburger Kloster Pils: skarp bitterhet. 
        '),
       ('e19d7f78-83c5-5da2-8b3c-d08ea9082a3a', 'a8bb6331-2187-55cb-af01-8323e68f8a22', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Münchener Helles', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Münchener Helles er et lyst lagerøl med karakteristisk kornpreg. Ølet er maltdominert med innslag av humle. Münchener Helles er maltrik i aroma og smak, men ikke søtt; den har en god balanse mellom maltsødme og humlebitterhet og fremstår som forfriskende.',
        '1044', '1050', '1008', '1012', '4.8', '5.5', '18', '25', '7', '14',
        'Merkbar til tydelig aroma av lyst malt, oftest med karakter av korn, lyst brød og/eller honning. Svak til merkbar humlearoma, oftest med preg av blomster og/eller urter. Svak til merkbar DMS. Svake noter av svovel kan forekomme.',
        'Halmgul til gyldengul. Holdbart hvitt skum. Klar til lett tåkete.',
        'Tydelig til kraftig kornsmak. Tydelig sødme balansert av bitterhet fra humlen. Svak til tydelig humlesmak med preg av blomster og/eller urter. Svak til merkbar DMS.',
        'Medium kropp. Middels karbonering.', 'Oberdorfer Helles
Augustiner-Bräu München Lagerbier Hell: humlearoma og -smak. 
Hacker-Pschorr Münchner Hell: DMS, humlesmak. 
Spaten Münchner Hell: kornpreget.
Mönchshof Hell: tydelig sødme, tydelig humlesmak.'),
       ('5540d11d-407c-582a-91be-242c7dc1ff9e', 'a8bb6331-2187-55cb-af01-8323e68f8a22', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'E', 'Norsk pilsner butikk-klasse', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Vanlig norsk pilsner i butikk-klasse skal være frisk og lettdrikkelig, med balansert maltsødme og bitterhet. Forskjellen opp mot andre lyse lagere er at denne typen er mer preget av særegenhetene i gjærtypen til bryggeriet, som kan gi varierende mengder fenoler, fruktestere og/eller diacetyl. DMS er ofte en del av aroma- og smaksbildet. Særpregene skal allikevel ikke være for dominerende eller i sum for mange.',
        '1040', '1045', '1010', '1010', '4.5', '4.75', '25', '35', '6', '8',
        'Svak til merkbar blomsteraktig humlearoma, som også kan ha preg av sitrus. Svakt til merkbart preg av lyst malt, som kan ha korn, kjeks, lys brødkrumme, smørloff og/eller gjærbakst. Svakt til merkbart preg av fruktestere og svakere fenoler som kjennetegner gjæren til bryggeriet. Fraværende til merkbar DMS, fraværende til merkbar diacetyl. Fraværende til svakt, svovelaktig gjærpreg.',
        'Lys halmgul til gyldengul, klar. Tett, hvitt, holdbart skum, som kan ha store bobler.',
        'Svak til merkbar humlebitterhet. Svak til tydelig blomsteraktig humlesmak. Merkbar maltsødme med smak av lyst malt, kan ha preg av halm, loff og/eller honning. Fruktighet og sødme balanseres mot bitterhet, oftest med sødme i anslaget og så bitrere ettersmak. I noen varianter er det svak syre med sitron eller grapefrukt som bidrar til balanse. Fraværende til merkbar diacetyl og DMS og preg fra gjærstammen, for eksempel svak svovel.',
        'Lett kropp. Lav til middels karbonering, kan være perlende.', 'Her kan du fylle inn dine lokale favoritter.'),
       ('a88cf684-7101-5993-b8e1-139e7c0b5126', '0d7277f2-d2dc-5a16-bc2b-5d6c01b4d1b4', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Wiener', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord.',
        'Wiener øl er en mørk lager, kjennetegnet ved balanse mellom malt og humle. Fargen kommer fra wiener- og münchenermalt. Humlen er mellomeuropeisk.', '1048', '1056', '1010', '1016', '4.8',
        '5.6', '22', '28', '16', '30', 'Merkbar til kraftig maltaroma, med karakter av brød og/eller karamell. Fraværende til svak humlearoma. Fraværende til svak DMS.',
        'Ravfarget til kobberfarget. Klar til lett tåkete.',
        'Merkbar til kraftig maltsmak, med karakter av brød og/eller karamell, lett ristede noter kan forekomme. Humlesmak og bitterhet skal være svak til merkbar.', 'Lett til medium kropp.',
        'Aass Classic, Grans Vinterøl, Negra Modelo.'),
       ('302ecbe6-1f49-57c3-80b7-64b53758a5a3', '0d7277f2-d2dc-5a16-bc2b-5d6c01b4d1b4', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Märzen', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord.',
        'Denne kategori har ingenting å gjøre med de moderne oktoberfestøl som i dag minner mer om en standard lys lagerøl. Märzen er en utvikling av wienerølet med en litt høyere vørterstyrke som gjør den mer holdbar over sommeren.',
        '1052', '1060', '1012', '1020', '5.2', '6.2', '22', '28', '11', '35',
        'Merkbar til kraftig maltaroma, med karakter av brød, kjeks og/eller karamell. Svak til merkbar humlearoma, med karakter av mellomeuropeiske humletyper. DMS fra fraværende til svak.',
        'Gyldengul til kobberfarget. Klar til lett tåkete.', 'Merkbar til kraftig maltsmak, som skal være mer lett ristet enn karamell. Svak til merkbar humlesmak og -bitterhet.',
        'Medium kropp. Lav til middels karbonering.', 'Ægir Påskesol, Borg Oktoberøl, Spaten Oktoberfest Ur-Märzen.'),
       ('6994f478-f5d5-56cf-bd7b-2eebf78ee354', '0d7277f2-d2dc-5a16-bc2b-5d6c01b4d1b4', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Münchener Dunkel', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'En münchener dunkel skal være mørk og maltet med ristede, men ikke brente noter. En god münchener er fyldig, maltet og bløt, mens en dårlig er søt og kvalmende.', '1052', '1056', '1014',
        '1018', '4.8', '5.5', '16', '25', '40', '80',
        'Tydelig til kraftig maltaroma, med en brødaktig, ristet aroma og noter av sjokolade. Svak aroma av ugjæret vørter. Svak humlearoma av mellomeuropeiske typer. Fraværende til svak DMS. Fraværende til svak diacetyl.',
        'Mørk kobber til mørk rødbrun. Klar til lett tåkete.',
        'Tydelig til kraftig, bløt og fyldig maltsmak, med karakter av brød, karamell og/eller sjokolade fra münchnermalt. Svak, men merkbar humlesmak og bitterhet gir balanse i ølet.',
        'Medium kropp.', 'Aass Bayer, CB Magnum Mørk, König Ludwig Dunkel, Paulaner Original Münchner Dunkel, Weltenburger Kloster Barock Dunkel, Frydenlund Bayer.'),
       ('4dec153e-766b-59cb-9428-e55d3ff36fa7', '0d7277f2-d2dc-5a16-bc2b-5d6c01b4d1b4', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Mørk tsjekkisk lager', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'Mørk tsjekkisk lager er ofte søt som vørter, men mer balanserte eksempler forekommer også.', '1044', '1052',
        '1012', '1016', '3.9', '4.8', '22', '30', '40', '90',
        'Tydelig til kraftig maltaroma, med karakter av toffee, karamell, melkesjokolade og/eller ugjæret vørter. Fraværende til svak humlearoma. Svak til kraftig diacetyl.',
        'Mørk kobberfarget til rødsort. Klar til lett tåkete.',
        'Tydelig til kraftig søt maltsmak, med karakter av karamell og/eller melkesjokolade. Det kan være svak til merkbar ristet maltkarakter, som kan bidra med bitterhet. Fraværende til svak humlesmak. Svak til kraftig diacetyl.',
        'Medium kropp.', '1795 Dark, B.B. Dark, Kozel Dark, Bohemia Regent Dark.'),
       ('a8b3b960-4ad3-5e8c-ae79-bc5b2e1d9fa8', '0d7277f2-d2dc-5a16-bc2b-5d6c01b4d1b4', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'E', 'Schwarzbier', '2025-01-05', '2025-01-05: Full revisjon.',
        'Schwarzbier er et undergjæret øl med opphav i tysk pilsner. Ølet har preg av tysk humle og har en forholdsvis lett kropp, men har i tillegg en ristet karakter. Det ristede maltet skal ikke virke brent, men bidrar til tørrhet og gjør ølet lettdrikkelig.',
        '1044', '1052', '1008', '1012', '4.6', '5.5', '22', '30', '50', '90',
        'Merkbar til tydelig blomsteraktig humlearoma, men kan i tillegg ha karakter av urter og/eller jord. Merkbar til tydelig ristet maltpreg. Maltaromaen kan ha noter av mørkt brød, lakris og/eller karamell, men skal ikke ha brent karakter. Fraværende til merkbar DMS. Fraværende til svake fruktestere.',
        'Rødbrun til rødsort. Klar til lett tåkete. Holdbart, kraftig, beige til lysebrunt skum.',
        'Tydelig til kraftig smak av ristet malt, med mørkt brød, lakris og/eller karamell. Maltsmaken skal ikke virke brent. Merkbar til tydelig humlesmak med karakter av blomster, men kan i tillegg ha urter og/eller jord. Merkbar til tydelig bitterhet. Svak til merkbar sødme. Fraværende til svak syre. Fraværende til merkbar DMS og fraværende til svake fruktestere. Ettersmaken er preget av tydelig til kraftig bitterhet med ristede noter.',
        'Lett til medium kropp. Lav til middels karbonering. Tørr avslutning.', 'Köstritzer Schwarzbier, Vielanker Schwarz.');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, updated, updated_notes, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, ibu_min, ibu_max, ebc_min, ebc_max, aroma,
                         look, flavor, mouthfeel, examples)
VALUES ('82a85d58-7107-5a16-a3a3-3524d40e1c9d', '0d7277f2-d2dc-5a16-bc2b-5d6c01b4d1b4', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'F', 'Klassisk røykøl', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'Røykøl skal ha en tydelig røykt karakter i både duft og smak fra tysk røykmalt.', '1048', '1058', '1012', '1016',
        '4.5', '6', '20', '30', '20', '75', 'En røykt maltaroma som kan variere fra svak til dominerende, med karakter av bacon og/eller røkt skinke. Fraværende humlearoma.',
        'Ravfarget til mørk rødbrun. Klar til lett tåkete.',
        'Merkbar til kraftig maltsmak, med karakter av brød, kjeks og/eller karamell. Svak til dominerende røyksmak. Svak til tydelig bitterhet, uten smak fra humlen.', 'Medium kropp.',
        'Aecht Schlenkerla Rauchbier Märzen, Spezial Rauchbier Märzen.'),
       ('749f8421-71e5-501a-a8e7-344831dd8813', '78117d7f-f9ce-5088-a0ac-799c238c6709', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Helles Bock/Maibock', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.', 'En lys og velhumlet bock. Smaksmessig er typene like, men Maibock blir brygget til vårparten av året.', '1064', '1072', '1011', '1018', '6.0',
        '7.5', '20', '38', '11', '20',
        'Svak til tydelig maltaroma av pilsnermalt, kjeks, loff, eventuelt med brødskorpe og/eller ristet brød. Merkbar til tydelig humlearoma fra typisk tyske humlesorter med urter, blomster, pepper og/eller gressaktig preg. Fraværende til merkbare fruktestere. Svak til tydelig DMS, fraværende til merkbart gjærpreg (svovel).',
        'Gylden til ravfarget. Klar. Lett skum.',
        'Merkbar til tydelig søt smak av pilsnermalt, med kjeks og/eller loff, og kan ha noe mer røstet preg. Tydelig til kraftig humlebitterhet balanserer sødmen. Svak til tydelig humlesmak av tyske humlesorter. Lang, humlepreget ettersmak.',
        'Medium kropp, middels karbonering. Kan ha svakt varmende alkohol.', 'Einbecker Mai-Ur-Bock: søt, svovel.
Einbecker Ur-Bock Hell. 
Union Immer Bock: litt kraftig humle og DMS. 
Hemelinger Maibock: bitter. 
Herforder Maibock: fruktig og søt, mindre bitter. 
Andechser Bergbock Hell.'),
       ('d18216c8-2f0a-5004-81d9-a5cfc5ccb693', '78117d7f-f9ce-5088-a0ac-799c238c6709', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Bock', '2024-11-27', '2024-11-27: Mindre språklige endringer.',
        'Bock er et søtt og fyldig øl, som er helt dominert av malt.', '1066', '1074', '1018', '1024', '6.3', '7', '20', '30', '30', '60',
        'Tydelig til kraftig maltaroma, med karakter av brødskorpe og/eller kjeks. Fraværende til svak humlearoma. Fraværende til svak alkohol og fruktestere, som kan gi karakter av tørket frukt.',
        'Kobberfarget til rødbrun. Klar.', 'Tydelig til kraftig, søt og maltet smak, med tydelig innslag av alkohol. Sødmen balanseres av humlebitterhet, men uten humlesmak. Svake fruktestere.',
        'Medium til fyldig kropp.', 'Borg Bokkøl, Frydenlund Bokkøl, Mack Bokøl, Aass Bokkøl, Einbecker Ur-Bock Dunkel, Kulmbacher Mönchshof Bockbier.'),
       ('59c04c09-57d3-5517-88a6-4ad7621b5912', '78117d7f-f9ce-5088-a0ac-799c238c6709', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Doppelbock', '2024-11-27',
        'Full typerevisjon. 2025-11-25 Mindre korreksjoner.',
        'Vinøs og kraftig, en sterkere utgave av Bock. Dette er et komplekst, søtlig, maltdrevet øl som balanseres mot fruktig syre og bitterhet. Doppelbock er opprinnelig et mørkt og kraftig øl, der moderne varianter kan være lysere og lettere.',
        '1074', '1090', '1020', '1028', '6.5', '9.0', '17', '37', '30', '95',
        ' Tydelig til kraftig maltaroma, med karakter av brød og/eller karamell. Fraværende til tydelige sjokoladenoter og/eller brødskorpe fra mørkt brød. En kombinasjon av fruktestere som kan kjennes som tørket frukt og/eller tyggegummi, lagring og alkohol kan gi en merkbar til tydelig vinøs karakter. Fraværende til svak humlearoma med preg av blomster, urter og/eller sitrus.',
        'Kobberfarget til rødsort. Klar. Lett, kremfarget skum.',
        'Tydelig til kraftig søt og vinøs maltsmak, med noter av tørket frukt, brød og/eller sjokolade. Sødmen er fra maltdrevet til sukkeraktig. Svak til tydelig fruktighet. Svak til tydelig bitterhet fra røstet malt. Fraværende til svak humlebitterhet og humlesmak med preg av blomster, urter og/eller sitrus. Svak syre som sammen med bitterheten balanserer maltsødmen, men fortsatt i søtlig retning.',
        'Medium til fyldig kropp. Lav karbonering. Kan ha varmende alkohol.', 'Ringnes Julebokk: mørkere malt.
Weltenburger Asam Bock. 
Ayinger Celebrator: sjokolade, vinøst, røstet bitterhet. 
Weihenstephaner Korbinian. 
Tucher Bajuvator: fruktig, frisk, sukkeraktig sødme. 
Andechs Doppelbock Dunkel: mørkt brød, fruktig. 
Kloster Scheyern Poculator: vørter, fenoler. 
Paulaner Salvator: alkoholisk, tynnere, humlebitter.'),
       ('91994715-fc0d-56f8-8e46-14978437a5ae', '78117d7f-f9ce-5088-a0ac-799c238c6709', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Eisbock', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'En ekstra sterk bock (ofte doppelbock) hvis karakter konsentreres og forsterkes ved at den fryses og isen fjernes fra ølet.', '1078', '1120', '1020', '1035', '8.5', '14', '25', '35', '30',
        '70', 'Merkbar til kraftig aroma av alkohol, med vinøse noter av tørket frukt. Kraftig maltaroma, med karakter av brød og/eller karamell. Fraværende humlearoma.',
        'Kobberfarget til mørk rødbrun, svak skumdannelse er tillatt, på grunn av det høye innhold av alkohol. Klar.',
        'Kraftig søt maltsmak. Ølet er søtt, men skal ikke være kvalmende. Svak humlebitterhet.', 'Fyldig kropp. Lav karbonering. Varmende alkohol.', 'Kulmbacher EKU 28, Kulmbacher Eisbock.'),
       ('63fa48fd-a731-5dd8-991b-2c0f8f8204a8', '78117d7f-f9ce-5088-a0ac-799c238c6709', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'E', 'Klassisk norsk juleøl', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Den klassiske polutgaven av juleølet fra de store, norske bryggeriene. Maltdrevet, klart og komplekst lagerøl med smak av mørk malt balansert mot bitterhet og syre. Typisk matøl til tradisjonell norsk julemat.',
        '1060', '1070', '1014', '1022', '6', '7', '20', '30', '20', '40',
        'Tydelig til kraftig, kompleks røstet maltaroma med preg av karamell, kandissukker, knekk og/eller ristet loff. Merkbar til tydelig fruktighet, kan ha preg av mørke bær, svisker, rosiner og/eller tørket frukt. Fraværende til svak humlearoma. Fraværende til svakt preg av lagergjær, som svovel.',
        'Klar kobberfarget til mørk brun, gjerne med rødlig skjær. Lite, gyldent skum, som regel med god holdbarhet.',
        'Kraftig maltsmak med røstet preg og karamell. Kan ha preg av tørket frukt, kaffe og/eller ristet loff, være mer sirupaktig. Tydelig sødme, som balanseres av bitterhet og syre. Merkbar til tydelig bitterhet. Bitterheten er som regel fra brent malt, men kan også ha noe bidrag fra humle. Svak til merkbar syre. Fraværende humlesmak. Tydelig, lang ettersmak som preges av balanse mellom av sødme, bitterhet og syre.',
        'Medium til fyldig kropp, middels karbonering.', 'Hansa Juleøl kl. F: karamell og røstet malt, bitter.
Aass Premium Juleøl kl F: røstet malt, bitter. 
Ringnes Juleøl Sterk: sødmen balanseres mer med syre. 
Borg Juleøl kl. F. 
CB Juleøl kl. F: karamell og røstet malt. 
Mack Juleøl kl. F: mindre sødme, bitter. 
Fredrikstad Juleøl: karamell og røstet malt. 
Dahls Juleøl kl. F: søtere og mer fruktig.'),
       ('8be9d042-a1f6-5152-851c-fdfedb95408b', '78117d7f-f9ce-5088-a0ac-799c238c6709', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'F', 'Klassisk norsk juleøl butikk-klasse', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Lettere utgave av det klassiske, norske juleølet. Maltdrevet, klart og komplekst lagerøl med smak av mørk malt balansert mot bitterhet og syre. Typisk matøl til tradisjonell norsk julemat.',
        '1045', '1050', '1010', '1014', '4.5', '4.7', '20', '30', '20', '40',
        'Tydelig til kraftig, kompleks maltaroma som kan ha preg av karamell, kaffe, knekk og/eller ristet loff. Merkbar til tydelig fruktighet, kan ha preg av blomster, tørket frukt og/eller rosiner. Fraværende til svak humlearoma. Fraværende til svakt preg av lagergjær, som svovel.',
        'Klar kobberfarget til mørk brun, gjerne med rødlig skjær. Lite, gyldent skum, som regel med god holdbarhet.',
        'Tydelig til kraftig brødaktig maltsmak og karamell. Kan ha preg av tørket frukt, brent malt og kaffe, ristet loff og/eller knekk. Merkbar sødme, som så balanseres av bitterhet og syre. Merkbar til tydelig bitterhet, fraværende humlesmak. Svak til merkbar syre. Kort ettersmak som preges av balanse mellom av sødme, bitterhet og syre.',
        'Medium kropp, middels karbonering.', 'Ringnes Juleøl, Hansa Juleøl, Aass Juleøl, Dahls Julebrygg, Mack God Jul, CB Juleøl, Borg Juleøl, Fredrikstad Juleøl.'),
       ('d147351d-4a90-564c-9172-cd9ae9532490', '3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Engelsk bitter', '2025-11-25',
        '2025-11-25: Typerevisjon. Sammenslåing av tidligere 4A og 4B.',
        'En tradisjonell, balansert og lettdrikkelig engelsk ale, kjent for sin harmoni mellom malt og humle. Ølet serveres gjerne lunkent (14 – 16 grader) fra håndpumpe med lav karbonering; tappingen fremhever kompleksiteten i malt og bitterhet. Stilen viser variasjoner i styrke og karakter, fra de mildere variantene til mer bitre og maltpregede utgaver. Det er noen lokale variasjoner, oftere med litt lysere øl i sør, og mer bitterhet i nord. God balanse og høy drikkbarhet er kjennetegnene. Selv om ølene er lette har de et overraskende komplekst maltpreg fra malttypene som er brukt. Bryggeriene bruker bitter og pale ale om hverandre i omtalen av ølene sine, men generelt er bitter mest brukt om ølene som blir servert fra tapp, og som da er lettere enn pale ale.',
        '1033', '1046', '1006', '1012', '3', '4.8', '20', '40', '15', '35',
        'Svak til tydelig humlearoma som normalt kjennetegnes i engelsk humletyper, med preg av blomster, tobakk og/eller jord. Svak til tydelig, kompleks maltaroma med toner av karamell, toffee og/eller lyst brød, samt over mot brødskorpe og mer røstet preg i mørkere varianter. Fruktestere er fraværende til merkbare, men skal ikke dominere. Diacetyl er fraværende til svak.',
        'Gyldengul til kobberfarget. Klar til lett tåkete. Skum fra svakt til moderat, med varierende holdbarhet avhengig av serveringsmetode.',
        'Tydelig til kraftig humlebitterhet og -smak som normalt kjennetegnes i engelsk humletyper, med preg av blomster, tobakk og/eller jord. Maltsmaken er svak til tydelig, med karakter av karamell, toffee og/eller lyst brød. Fruktestere kan være fraværende til merkbare. Ølet skal oppleves balansert, med god drikkbarhet og avrundet avslutning. Selv om ølet generelt har en lav alkoholprosent, oppleves det som smakfullt bl.a. pga. serveringstemperaturen.',
        'Lett til fyldig kropp. Lav karbonering.', 'Fullers Chiswick Bitter, Cains IPA, Jennings Lakeland Bitter.'),
       ('16f08ca7-2b8c-5b26-b7eb-52dd66384943', '3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Engelsk pale ale', '2025-11-25', '2025-11-25: Typerevisjon.',
        'Engelsk Pale ale er en fyldigere og mer alkoholkraftig utgave enn engelsk bitter, og serveres oftest fra flaske. Ølet balanserer tydelig humlebitterhet med en mer fremtredende maltkompleksitet og tidvis sødme. Det oppleves rikere og mer smaksintensivt enn de svakere bittertypene, men skal fortsatt ha høy drikkbarhet og god balanse mellom malt, humle og alkohol. Det er noen lokale variasjoner, oftere med litt lysere øl i sør, og mer bitterhet i nord. Bryggeriene bruker bitter og pale ale om hverandre i omtalen av ølene sine, men generelt er pale mest brukt om ølene som blir servert fra flaske, og som da er kraftigere enn bitter.',
        '1046', '1060', '1010', '1016', '4.8', '6', '25', '45', '25', '40',
        'Svak til tydelig humlearoma fra engelske humletyper, med preg av blomster, tobakk og/eller jord. Merkbar til tydelig maltaroma med karakter av karamell, toffee, kjeks og/eller lyst til mørkt brød. Fruktestere kan være fraværende til merkbare, men skal ikke dominere. Fraværende til svak diacetyl. ',
        'Gyldengul til mørk kobberfarget. Klar til lett tåkete. Svakt til middels, kremaktig skum',
        'Tydelig til kraftig humlebitterhet og -smak fra engelsk humletyper, med preg av blomster, tobakk og/eller jord. Maltsmaken er merkbar til tydelig, kompleks, med karakter av karamell, toffee, kjeks og/eller lyst til mørkt brød. En lett restsødme kan bidra til balanse mot bitterheten. Fruktestere er fraværende til merkbare, og diacetyl fraværende til svak. Ølet skal fremstå balansert og fyldig.',
        'Medium til fyldig kropp. Lav karbonering.', 'Fuller''s ESB, Young''s Special London Ale, Shepherd Neame Bishops Finger, Greene King Abbot Ale.'),
       ('14107185-502e-5ff5-a297-9b89bccd84ab', '3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Engelsk golden ale', '2025-11-25', '2025-11-25: Typerevisjon.',
        'Utviklet som et real ale-alternativ til lyst lager. Ølet skal være lett og forfriskende, men allikevel ha særpreg av engelske malttyper. Ølet skiller seg fra engelske pale ales ved å være enda lysere. Humletyper kan være både typiske engelske og amerikanske.',
        '1040', '1050', '1008', '1016', '3.8', '5', '20', '40', '5', '15',
        'Merkbar til kraftig humlearoma, med karakter av engelske (typisk blomster, jord, og/eller tobakk) eller amerikanske humletyper (sitrus, tropisk frukt, furunål og andre). Svak til tydelig maltaroma, typisk med karakter av lyst brød, kan ha noe kompleksitet fra typiske engelske malttyper. Fraværende til svake fruktestere.',
        'Lys halmgul til gylden. Klar til lett tåkete. Lett, hvitt skum.',
        'Merkbar til kraftig humlesmak og -bitterhet; særpreg fra aroma går igjen i smaken. Svak til merkbar maltsmak, kan ha noe kompleksitet fra typiske engelske malttyper. Restsødme kan forekomme, men da i balanse med humlebitterhet.',
        'Lett til medium kropp. Lav til middels karbonering.', 'Fuller’s Discovery, Brewdog Trashy Blonde.');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, updated, updated_notes, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, ibu_min, ibu_max, ebc_min, ebc_max, aroma,
                         look, flavor, mouthfeel, examples)
VALUES ('65bc9259-6887-5ef4-89a9-2cb43b393544', '3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Amerikansk pale ale', '2024-11-27', '2024-11-27: Typerevisjon',
        'En klassisk amerikansk øltype, som er en mer humlet utgave av engelske pale ale. Markant duft og smak, typisk fra amerikanske humletyper. Alle humletyper er tillatt så lenge en får fram særpreg som furunål, sitrus og/eller tropisk frukt. Maltsmak skal støtte opp om humlesmak og -bitterhet, men balansen skal være på den bitre siden. Gode eksempler skiller seg ut ved at humlen bidrar med kompleksitet eller det lille ekstra.',
        '1044', '1056', '1008', '1016', '4.4', '6.0', '20', '40', '12', '28',
        'Tydelig til kraftig humlearoma fra humletyper som gir sitrus, furunål og/eller tropisk frukt. Svak til tydelig maltaroma, typisk med karakter av kjeks og/eller brødskorpe, karamell fraværende til merkbar.',
        'Halmgul til kobberfarget. Klar til lett tåkete. Lett, holdbart hvitt eller kremfarget skum.',
        'Tydelig til kraftig humlesmak, merkbar til kraftig bitterhet; særpreg fra aroma gjenspeiles i smak. Svak til tydelig maltsmak med karakter av kjeks og/eller brødskorpe, karamell fraværende til merkbar. Svak til tydelig sødme som skal støtte, men ikke forstyrre humlesmaken og -bitterheten. Balansen er ofte på den bitre siden. Bitter ettersmak som ikke skal være besk.',
        'Lett til medium kropp. Middels karbonering.', 'Sierra Nevada Pale Ale: tydelig karamell, mer malt og bitterhet.
Oscar Blues Dale''s Pale Ale: kraftig bitterhet, tropisk frukt, lettere.
Lervig Lucky Jack: lett, lys malt, bittert balansert.
Rygr Jædr: lett kropp, lys malt, furunål i aroma, sitrus i smak.
Brooklyn The Stonewall Inn IPA: kraftig preg av ananas i aroma og smak, lite bitterhet.
7 Fjell Bad habit: merkbar karamell, mer malt og bitterhet.
Nøgne Ø Global Pale Ale: tropisk, fruktig humle.'),
       ('2e514ce5-88fb-51f0-980a-c0f7aafc582e', '3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'E', 'California common/Steam beer', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'En øltype som oppstod da man ikke kunne gjære ved lagertemperatur i varmen i Amerika.', '1044', '1055', '1011',
        '1014', '4', '5.5', '30', '40', '16', '30',
        'Svak til tydelig maltaroma, med karakter av karamell og/eller brødskorpe. Svak til tydelig aroma av mellomeuropeisk humle. Svake fruktestere, med karakter av røde epler og/eller plommer. En svakt svovelaktig aroma fra gjæringen med lagergjær.',
        'Ravfarget til kobberfarget. Klar til lett tåkete.',
        'Merkbar til tydelig maltsmak, med karakter av karamell og/eller brødskorpe. Merkbar til tydelig mellomeuropeisk humlesmak og -bitterhet, som er i balanse med maltet. Kraftig humlepreg i ettersmaken.',
        'Medium kropp, middels til høy karbonering.', 'Anchor Steam Beer, Oslo Mikrobryggeri Steamer.'),
       ('0fa639be-33ae-5379-8e34-102fa5f5604d', '3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'F', 'Kölsch', '2025-02-09',
        '2025-02-09: Retting av feilbeskrivelse av fruktestere.', 'Kölsch er overgjæret og lagret ved lav temperatur. Et tørt og forfriskende øl.', '1042', '1046', '1006', '1010', '4.8', '5.1', '20',
        '30', '5', '14',
        'Merkbar til tydelig europeisk humle med blomster og/eller urter. Svak til merkbar maltaroma med lyst brød og/eller kornhams og strå. Svake til merkbare pepperaktige og/eller krydrede fenoler. Fraværende til tydelig DMS. Fraværende til merkbare vinøse fruktestere.',
        'Lys halmgul til lys gylden. Klar til lett tåkete. Hvitt skum.',
        'Tydelig maltsmak med lyst brød og/eller kjeks. Svake til tydelige fenoler med pepper. Svak til merkbar humlebitterhet og smak fra europeisk humle. Balanse mellom god utgjæring og honningaktig restsødme og bitterhet. Fraværende til tydelig DMS. Fraværende til merkbare vinøse fruktestere.',
        'Lett kropp. Middels karbonering.', 'Gaffel Kölsch, Dom Kölsch, Früh Kölsch.'),
       ('da958c4a-c1fd-511a-b84f-e9b278216ae5', '3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'G', 'Irsk rød', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'Et balansert øl med moderat maltkarakter som kan ha toner av karamell og ristet eller brent malt.', '1044', '1060',
        '1010', '1014', '4', '6', '17', '28', '18', '35',
        'Kraftig maltaroma med ristede toner og karamell. Fraværende til svak fruktighet. Fraværende til svak duft av engelske humletyper. Fraværende til svak diacetyl.',
        'Dyp kobber til brunrød. Tykt lyst skum. Klar til lett tåkete.',
        'Merkbar til tydelig karamellsmak og maltsødme. Merkbar til tydelig ristet malt i avslutningen som gjør at ølet virker tørt. Kan ha svak karakter av engelske humletyper. Svak til tydelig humlebitterhet.',
        'Lett til medium kropp. Lav til middels karbonering.', 'O''Hara''s Irish Red, Murphy''s Irish Red, Kilkenny.'),
       ('02542caa-9f49-5d8a-a6d9-ea9515beb39d', '3ea5f6c4-6944-554a-b3cd-7ace0afe2e6d', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'H', 'Amerikansk amber', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'Et velhumlet, men samtidig maltrikt øl med tydelig karakter av karamellmalt.', '1045', '1065', '1010', '1018',
        '4.5', '6.5', '30', '60', '20', '35',
        'Merkbar til tydelig maltaroma med karakter av karamell. Merkbar til kraftig humlearoma som kan ha karakter av sitrus, blomster, harpiks/furunål, fersken og/eller tropiske frukter. Humlen skal dominere eventuelle fruktestere.',
        'Kobberrød til brunrød. Kremfarget til lyst brunt varig skum. Klar til lett tåkete.',
        'Merkbar til kraftig humlesmak og -bitterhet. Merkbar til tydelig maltsødme og -smak med karakter av karamell.', 'Medium til fyldig kropp. Middels karbonering',
        'Meantime Yakima Red (litt svak på 4,1 vol%), Ægir Rallar Amber, Lervig Hoppy Joe, Brew Dog 5 am Saint, North Coast Red Seal Ale.'),
       ('7f3f9011-c5ce-596b-8248-785f00d31e25', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Engelsk brown ale', '2025-11-25',
        '2025-11-25: Oppdatering av mengdeord og beskrivelser.',
        'Tradisjonell britisk, maltdrevet øltype med engelsk gjær og humle. Fruktighet og lett humle balanserer karamellpreget i maltet, som ikke skal være brent.', '1040', '1050', '1008', '1014',
        '4.1', '5.2', '15', '25', '35', '50',
        'Merkbar til kraftig maltaroma med noe kompleksitet, med karakter av karamell, toffee, nøtter og/eller sjokolade. Merkbare til kraftige fruktestere. Intet brentpreg. Svak til tydelig humlearoma med preg av blomster, tobakk og/eller jord fra britiske humletyper. Fraværende til svak diacetyl.',
        'Kobberfarget til rødbrun. Klar til lett tåkete. Lett, kremfarget skum.',
        'Tydelig til kraftig, kompleks maltsmak med karakter av karamell, toffee, nøtter og/eller sjokolade. En svak note av ristet eller mørkt brød kan forekomme. Intet brentpreg. Merkbar til tydelig bitterhet. Svak til merkbar humlesmak som normalt kjennetegnes i engelsk humletyper, med preg av blomster, tobakk og/eller jord.',
        'Lett til medium kropp, middels karbonering.', 'Samuel Smith''s Nut Brown Ale: fruktig, svak diacetyl.
Thornbridge Brown Ale: fruktig, aceton.
Newcastle Brown Ale: lett.
Kinn Gamleguten: for kraftig.'),
       ('8cb890ac-b92c-5f0a-8034-5927085e4133', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Amerikansk brown ale', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.', 'Mørkere og kraftigere enn engelsk brown ale, med markant karakter av amerikanske humletyper.', '1040', '1062', '1010', '1017', '5', '6.5', '25',
        '60', '40', '60',
        'Tydelig til kraftig maltaroma med karakter av karamell og sjokolade. Svak til tydelig humlearoma fra amerikanske humletyper med sitrus, tropisk frukt, harpiks og/eller furunål. Fraværende til merkbare fruktestere.',
        'Mørk kobberfarget til rødbrun. Klar til lett tåkete. Kremfarget skum.',
        'Tydelig til kraftig maltsmak med karakter av karamell, sjokolade og/eller ristet brød. Merkbar til tydelig humlesmak og -bitterhet.', 'Lett til medium kropp, middels karbonering.', 'Svalbard Bryggeri Spitsbergen Dark Season: balansert.
Jacobsen Brown Ale: fruktig.
Nøgne Ø Imperial Brown Ale: for kraftig.
Brooklyn Brown Ale.'),
       ('fe44514b-5593-5616-8b49-25327d9bb53a', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Engelsk dark mild', '2025-11-25',
        '2025-11-25: Oppdatering av mengdeord og beskrivelser.',
        'Et lett øl og røstet øl, oftest servert kjellerkaldt fra håndpumpe med lav karbonering, tappingen fremhever kompleksiteten i malt og bitterhet.  Dette er en mørkere, mer røstet utgave av engelsk bitter, og har til tross for at det er et lett øl en viss kompleksitet i maltet. Maltet skal være i god balanse med bitterheten.',
        '1029', '1040', '1006', '1010', '3', '4', '10', '24', '35', '80',
        'Svak til tydelig maltaroma, som kan ha karakter av karamell, toffee, kjeks, lys sjokolade og/eller ristet brød. Svake til tydelige fruktestere, som kan ha karakter av plommer og/eller rosiner. Fraværende til svak engelsk humlearoma med preg av blomster, tobakk og/eller jord.',
        'Kobberfarget til mørkebrun. Klart til lett tåkete. Svakt skum.',
        'Svak til tydelig maltsmak, som kan ha karakter av karamell, toffee, kjeks, sjokolade, lakris, mørk sirup og/eller ristet malt. Merkbar til tydelig maltsødme. Svake til tydelige fruktestere, som kan ha karakter av plommer og/eller rosiner. Svak bitterhet, fraværende humlesmak.',
        'Lett til medium kropp. Lav karbonering.', 'Brains Dark Mild, St Peter''s Mild, Cains Dark Mild.'),
       ('7a77d92e-20b5-52dd-be9a-fc1f520014c4', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Altbier', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'Overgjæret, men kaldtlagret tradisjonell tysk øltype fra Düsseldorf og omegn.', '1046', '1052', '1009', '1014',
        '4.5', '5.2', '25', '50', '25', '40',
        'Svak til tydelig maltaroma, med karakter av brød, karamell og/eller lys sjokolade. Svak til tydelig aroma fra mellomeuropeiske humletyper. Fraværende til svake fruktestere.',
        'Kobberfarget til mørk kobberfarget. Klar til lett tåkete.', 'Merkbar til kraftig maltsmak, særlig med karakter av brød. Merkbar til tydelig humlesmak og -bitterhet.',
        'Medium kropp. Middels til høy karbonering.', 'Ægir Altbier, Pinkus Original Münstersch Ale, Diebels Alt, Uerige Alt.'),
       ('910ae0cf-f9ff-5089-b6b8-8c30284581c1', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'E', 'Skotsk ale', '2025-11-25',
        '2025-11-25: Oppdatering av mengdeord og beskrivelser.',
        'Skotsk ale skiller seg fra engelske pale ales og bittere ved at de er mer maltpreget og har mindre humle. Balansen er mot en bløt og rik maltsmak. Ølet er ofte servert kjellerkaldt fra håndpumpe med lav karbonering, tappingen fremhever kompleksiteten i malt og bitterhet.  Skillet mellom skotsk ale og Wee heavy er for det meste i alkoholstyrke.',
        '1030', '1050', '1006', '1018', '2.8', '4.5', '9', '25', '16', '60',
        'Merkbar til tydelig kompleks maltaroma, med karakter av kjeks og/eller karamell. Fraværende til svak humlearoma. Fraværende til svake fruktestere, fraværende til svak diacetyl.',
        'Ravfarget til brun. Klar til lett tåkete. Lett, kremet skum.',
        'Svak til tydelig maltsmak og maltsødme, med kompleks smak av karakter av karamell, toffee og/eller røstet malt. Svak til merkbar humlebitterhet. Røstet malt kan bidra med en tørr avslutning.',
        'Lett til medium kropp. Lav til middels karbonering.', 'Belhaven Scottish Ale, Belhaven St Andrews Ale, Orkney Red McGregor, Caledonian 80/-.');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, updated, updated_notes, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, ibu_min, ibu_max, ebc_min, ebc_max, aroma,
                         look, flavor, mouthfeel, examples)
VALUES ('b651f225-ab23-528a-8493-94d7dfce6870', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'F', 'Skotsk sterk ale/Wee heavy', '2025-11-25',
        '2025-11-25: Oppdatering av mengdeord og beskrivelser.', 'En kraftigere utgave av skotsk ale med en kompleks maltsmak av røstet malt i søtlig balanse med humle.', '1065', '1086', '1012',
        '1024', '6.5', '8.4', '25', '35', '40', '90',
        'Tydelig til kraftig maltaroma, med kompleks karakter av kjeks, toffee og/eller karamell. Svake til tydelige vinøse fruktestere, fraværende til svak alkohol og diacetyl. Fraværende til merkbar humlearoma fra engelske humletyper med preg av blomster, tobakk og/eller jord.',
        'Mørk kobberfarget til rødsort. Klar til lett tåkete. Fraværende til veldig lett, kremet skum.',
        'Kraftig maltsmak, med kompleks karakter av kjeks, toffee og/eller karamell, kan være svakt røstet. Tydelig til kraftig maltsødme, som skal være balansert av bitterhet slik at ølet ikke virker kvalmende søtlig. Svak til tydelig vinøs alkoholkarakter, med preg av rosiner og/eller andre tørkede frukter.',
        'Fyldig kropp. Lav til middels karbonering.', 'Traquair House Ale, Belhaven Wee Heavy.'),
       ('255d23ca-0610-5d69-a875-d36e753fe7c4', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'G', 'Old ale', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'Et søtt og maltdominert øl, i området mellom strong bitter og barley wine. Syrlige, langtidslagrede eksempler hører ikke inn under denne øltypen.', '1060', '1080', '1008', '1020', '6', '8',
        '30', '50', '20', '45',
        'Kraftig maltaroma, med karakter av kjeks og/eller karamell. Merkbare til kraftige fruktestere som bidrar til et vinøst preg av tørket frukt. Fraværende til svak humlearoma, av engelske typer. Fraværende til svak alkohol.',
        'Ravfarget til mørk kobberfarget, svak skumdannelse er tillatt. Klar til lett tåkete.',
        'Kraftig maltaroma, med karakter av kjeks og/eller karamell. Fraværende til svak ristede noter og/eller sjokolade. Svak til kraftig maltsødme. Svak til tydelig tørket frukt og vinøs alkohol. Svak til merkbar humlesmak og -bitterhet.',
        'Medium til fyldig kropp, lav karbonering.', 'Haandbryggeriet Nissemor, Aass Juleøl Premium, Theakston''s Old Peculier, Fullers 1845.'),
       ('f6f43894-bbc7-5bf1-a3fd-4bd767393157', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'H', 'Engelsk barley wine', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'Engelsk barley wine har en vinøs og kompleks karakter, mens amerikansk barley wine er mer entydig preget av smaks- og aromahumle.', '1080', NULL, '1018', '1032', '8', NULL, '50', '100', '25',
        '60',
        'Merkbar til kraftig maltaroma, med karakter av kjeks og/eller brødskorpe. Merkbare til kraftige fruktestere og alkohol, som gir et vinøst preg, ofte med noter av tørket frukt og hetvin. Et sherryaktig oksidert preg kan være en del av karakteren. Fraværende til svak humlearoma.',
        'Kobberfarget til rødbrun. Ingen eller svak skumdannelse er akseptabelt. Klar til lett tåkete.',
        'Kraftig og kompleks maltsmak, med karakter av kjeks og/eller brødskorpe. Merkbare til kraftige fruktestere, som gir karakter av tørket frukt. Tydelig vinøs alkohol, som likevel ikke skal virke spritaktig. Høy restsødme, som balanseres av en viss bitterhet. Fraværende til svak fruktig syre. Fraværende til svak humlesmak.',
        'Fyldig kropp. Lav karbonering.', 'Thomas Hardy''s Ale, Nørrebro Little Korkny Ale, Fuller''s Vintage Ale.'),
       ('abbe97a3-1f63-520a-a901-e601144bd6bc', '272f6ad8-bf68-5066-8a62-be311a82fd18', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'I', 'Amerikansk barley wine', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'Amerikansk barley wine er entydig preget av smaks- og aromahumle, mens engelsk barley wine har en mer vinøs og kompleks karakter.', '1075', NULL, '1018', '1032', '7.5', NULL, '50', '100',
        '20', '60',
        'Merkbar til kraftig maltaroma, med karakter av kjeks, karamell og/eller brødskorpe. Merkbar til kraftig duft av amerikanske humletyper. Merkbare til kraftige fruktestere og alkohol.',
        'Mørk ravfarget til rødbrun. Svak skumdannelse er akseptabel. Klar til lett tåkete.',
        'Merkbar til kraftig, søt maltsmak. Merkbar til kraftig smak av amerikanske humletyper, med tydelig til kraftig bitterhet. Tydelig alkohol. Høy restsødme, som balanseres av bitterheten.',
        'Fyldig kropp. Lav til middels karbonering.', 'Nøgne Ø #100, Nøgne Ø Andhrimnir Barley Wine, Ægir Tors Hammer, Anchor Old Foghorn, Sierra Nevada Bigfoot.'),
       ('b736bebf-362d-56aa-b8da-96f8f3ec910c', '887289af-5f74-58cb-8d57-f9b215428fd6', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Engelsk IPA', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'En kraftig humlet pale ale, med engelske humletyper og gjærtyper. Mellom engelsk strong bitter (ESB) og barley wine i styrke. Typen er mer maltdrevet enn de amerikanske variantene.', '1056',
        '1075', '1010', '1018', '5', '7.5', '40', '60', '15', '35',
        'Merkbar til kraftig humlearoma, som kan ha karakter av gress, blomster, harpiks og/eller furunål. Svak til tydelig maltaroma, med karakter av karamell og/eller kjeks. Fraværende til tydelige fruktestere.',
        'Lys ravfarget til kobberfarget. Klar til lett tåkete. Lett, hvitt skum.',
        'Tydelig til kraftig humlesmak og -bitterhet. Svak til tydelig maltsødme. Svak til tydelig smak av lyst malt; skal ha noe kompleksitet i maltsmaken som ofte inkluderer karamell og/eller kjeks.',
        'Medium kropp, middels karbonering.', 'Marston''s Old Empire: fruktestere og kompleks malt.
Brooklyn East India Pale Ale: ren, mer humle.'),
       ('bc5c6e73-153a-59b3-b0b6-6762cba7760b', '887289af-5f74-58cb-8d57-f9b215428fd6', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Amerikansk IPA', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.', 'En kraftig humlet pale ale med amerikanske humletyper. Mer alkoholsterk og smaksrik enn amerikansk pale ale.
.', '1056', '1075', '1010', '1018', '5.5', '7.5', '40', '70', '15', '35', 'Tydelig til kraftig humlearoma, som kan ha karakter av sitrus (som for eksempel appelsin, sitron, lime, grapefrukt med mer), blomster, harpiks/furunål, fersken og/eller tropisk frukt. Fraværende til svake fruktestere som skal overdøves av humle. Svak til merkbar maltaroma, ofte med karakter av karamell. Fraværende til svak alkohol.', 'Gyldengul til kobberfarget. Klar til lett tåkete. Stort og holdbart skum.', 'Tydelig humlesmak og tydelig til kraftig humlebitterhet, med karakter av sitrus, blomster, harpiks/furunål, fersken og/eller tropisk frukt. Svak maltsmak, ofte med karakter av karamell. Fraværende til svake fruktestere som skal overdøves av humle. Tydelig til kraftig bitter ettersmak. Kan være fra meget tørre til lett søte.', 'Lett til medium kropp, middels karbonering.', 'Lagunitas IPA: lett kropp, lite skum
Stone IPA: kraftig bitterhet, tørr
Kinn Vestkyst: karakteristiske fruktestere, alkoholisk aroma'),
       ('0243455b-c59c-5d67-bd6f-3cc9d4dd438a', '887289af-5f74-58cb-8d57-f9b215428fd6', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Imperial IPA', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Øltypen er en hovedsakelig amerikansk videreutvikling av den ”klassiske” amerikanske IPA-en. Målet er kompleksitet i humlearoma og -smak. Dette er et typisk ferskøl som mister humlepreget raskt.',
        '1075', '1090', '1008', '1020', '7.5', '10', '60', '100', '12', '30',
        'Tydelig til dominerende, kompleks humlearoma, som kan ha karakter av sitrus (for eksempel appelsin, sitron, lime, grapefrukt med mer), blomst, harpiks/furunål, fersken og/eller tropisk frukt. Merkbar til kraftig maltaroma, med karakter av brød, kjeks og/eller karamell. Fraværende til merkbar alkohol.',
        'Ravfarget til mørk kobberfarget. Klar til lett tåkete. Holdbart skum.',
        'Tydelig til dominerende, kompleks humlesmak og -bitterhet. Merkbar til kraftig maltsmak og sødme. Særpreg fra aromaen gjenspeiles i smaken.', 'Medium til fyldig kropp, middels karbonering.', 'Lagunitas Maximus: karamell, granbar, sødme, mindre humle.
Stone Ruination IPA: karamell, furunål, tørr avslutning, kraftigere humlet. 
Sierra Nevada Hoptimum: søt, kompleks, karamell. 
Sierra Nevada Big Little Things: mer humlesmak og bitterhet, frisk, tropisk frukt. 
Nøgne Ø Two Captains: karamell, furunål, tørr avslutning. 
Kinn Brottsjø: humle med tropisk preg, fruktighet, mindre bitterhet. 
7 Fjell Ulriken: karamell, malt, mindre humlesmak og -bitterhet.
'),
       ('f764e678-aa0e-5773-b6a0-cf7e3290f8d4', '887289af-5f74-58cb-8d57-f9b215428fd6', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Hazy IPA', '2025-02-25',
        '2025-02-25: Utvidet Neipa til å inkludere med Hazy, med mer bitterhet..',
        'En svært fruktig og kraftig tørrhumlet amerikansk IPA, oppleves mindre bitter enn andre IPA-typer. Bør serveres helt ferskt da den kraftige humlearomaen degraderes raskt. Øl som har tydelig preg av laktose, fruktjuice eller lignende er utenfor stilen, selv om det er vanlig i tilsvarende øl.',
        '1060', '1085', '1010', '1015', '6', '9', '25', '60', '5', '15',
        'Dominerende, frisk humlearoma med preg av sitrus, tropisk frukt, blomster og/eller bær. Kan ha innslag av harpiks, furu og/eller urter, men disse skal ikke dominere. Fraværende til merkbar maltaroma med preg av korn og/eller kjeks, uten karamellpreg',
        'Lys halmgul til halmgul, med middels til kraftig skum. Lett tåkete til uklar, men uten partikler.',
        'Dominerende smak av humle, der fruktige smaker skal være tydeligst. Humlebitterheten skal være merkbar til kraftig, uten å bli stikkende eller brennende («hop burn»). Humlen skal balanseres med fylde og sødme fra malt, uten at ølet fremstår som søtt. Fraværende til svak smak av lyst malt. Ettersmaken har svak til tydelig bitterhet med fruktig humlesmak.',
        'Medium til fyldig kropp, middels til høy karbonering.',
        'Amundsen Apocalyptic Thunder Juice New England IPA, Lervig Tasty Juice, Heady Topper The Alchemist, Tired Hands Alien Church, Lervig Supersonic, Stigbergets Amazing Haze, Sierra Nevada Juicy Little Thing.'),
       ('cccf4144-b0db-53a3-99d1-140aacd5f52a', '5c6c68f8-3290-5c21-91e0-bb49cb42cd60', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Weizen/Weissbier', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Et tradisjonelt, gjærdrevet sørtysk hveteøl. Ølet skal være friskt og lettdrikkelig, med tydelig sødme og fylde. Øltypen preges av fruktestere, med tydelig innslag av banan, og ulike fenoler. Hva som er kraftigst kan variere, men ingen av dem skal dominere. Ulike varianter i stilen spiller på balansen mellom fruktestere og fenoler.',
        '1046', '1052', '1008', '1014', '4.9', '5.6', '10', '15', '8', '20',
        'Kompleks og balansert aroma med merkbare til kraftige fruktestere med preg av banan, fersken og/eller sitrus, og fenoler (for eksempel kryddernellik, kokt skinke, hvit pepper, muskat, urter med mer). Varianter som er endimensjonale, f.eks. dominert av banan eller nellik, er utenfor stilen. Fraværende til svak aroma av lyst malt som kan minne om brødkrumme (loff). Fraværende til svak humlearoma.',
        'Lys halmgul til gylden med hvitt, kraftig og holdbart skum. Lett til kraftig tåkete.',
        'Kompleks og balansert smak med merkbare til kraftige fruktestere med preg av banan, fersken og/eller sitrus, og fenoler (for eksempel kryddernellik, kokt skinke, hvit pepper, muskat, urter med mer). Balansen mellom fruktestere og fenoler kan være forskjellig i smaken og aromaen. Merkbar til tydelig sødme, kombinert med svak til merkbar humlebitterhet, gjør at ølet kan virke noe søtlig. Fraværende til merkbar syrlighet, som kan minne om surdeigsbrød eller sitron, bidrar til at ølet fremstår friskt og balansert. Ettersmaken er kompleks og preget av fruktighet og fenoler.',
        'Medium til fyldig kropp. Høy karbonering.', 'Franziskaner, Erdinger (litt enkelt), Ayinger, Weihenstephaner.'),
       ('ded310c8-6d7f-51e7-96d0-1a4914d87d1a', '5c6c68f8-3290-5c21-91e0-bb49cb42cd60', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Dunkelweizen', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'Det tradisjonelle sydtyske hveteøl, med innslag av mørkere malt.', '1046', '1052', '1008', '1014', '4.9', '5.6',
        '10', '15', '30', '80',
        'Merkbare til kraftige fruktestere og fenoler. Fruktesterne er spesielt banan, men også sitron kan forekomme. Den fenoliske karakteren beskrives ofte som kryddernellik, med noter av muskat og kokt skinke. Svak til tydelig maltaroma, med karakter av fersk loff, karamell og/eller lys sjokolade. Svak aroma av gjær. Fraværende humlearoma.',
        'Kobberfarget til mørkebrun med kraftig skum. Lett til kraftig tåkete.',
        'Svake til kraftige fruktestere og fenoler. Svak til tydelig maltsmak, som kan ha karakter av ristet brød, fersk loff, karamell, sjokolade og/eller lakris. Fraværende til svak bitterhet, uten smak av humlen. Merkbar til tydelig sødme.',
        'Medium kropp. Høy karbonering.', 'Erdinger Weißbier Dunkel, Paulaner Weissbier Dunkel, Weihenstephaner Hefeweißbier Dunkel.');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, updated, updated_notes, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, ibu_min, ibu_max, ebc_min, ebc_max, aroma,
                         look, flavor, mouthfeel, examples)
VALUES ('d8000fb7-647d-5cae-b169-89e1cd3c10be', '5c6c68f8-3290-5c21-91e0-bb49cb42cd60', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Belgisk wit', '2024-11-27',
        '2024-11-27: Mindre språklige endringer.',
        'Tørt og friskt tradisjonelt belgisk hveteøl, vanligvis brygget med umaltet hvete, med markant karakter av skall fra bitterappelsin (pomerans) og korianderfrø. Kan ha et svakt innslag av melkesyre for ekstra friskhet.',
        '1044', '1050', '1006', '1010', '4.8', '5.3', '12', '25', '5', '10',
        'Merkbar til kraftig krydret, kompleks aroma med tydelig innslag av korianderfrø og appelsin. Svak brødaktig aroma av hvete. Fraværende til merkbar humlearoma. Fraværende til svake fenoler med preg av pepper, nellik og/eller muskat.',
        'Lyst halmgul til gylden med kraftig, hvitt skum. Lett til kraftig tåkete.',
        'Tørt og friskt med tydelig bitterhet fra både humle og pomeransskall. Merkbar til kraftig smak av korianderfrø og appelsin. Svake fenoler bidrar til kompleksitet. Merkbar til tydelig sødme, men med tørr avslutning.',
        'Lett til medium kropp. Høy karbonering.', 'Hoegaarden Wit: kraftig krydderpreg.
Du Monde Blanc: fruktig, svakere krydderpreg, mer humle, holdbart skum.
Baladin Isaac: svakere krydderpreg, mer røstet sødme.
        '),
       ('fec11cf9-1e50-58f9-8c18-19b76358671e', '5c6c68f8-3290-5c21-91e0-bb49cb42cd60', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Weizen bock', '2025-01-18', '2025-01-18: Fullrevisjon.',
        'Et sterkt og maltpreget øl som kombinerer typiske trekk fra hveteøl (fruktestere, fenoler) med bokk-karakter (maltpreg, alkoholstyrke). Mens lyse eksemplarer ofte har maltaroma og -smak som minner om lyst brød og/eller kjeks, har mørkere varianter mer preg av karamell og mørkt brød, og kan også ha svak ristede noter.',
        '1064', '1090', '1015', '1022', '6.5', '8.5', '15', '30', '13', '60',
        'Tydelige til kraftige fruktestere med banan, fersken, plomme og/eller sitron. Merkbar til kraftig maltaroma, med karakter av korn, kjeks, lyst brød og/eller karamell. Mørke varianter kan ha mørkt brød og svak ristede noter. Merkbare til tydelige fenoler, med nellik, pepper og/eller kokt skinke.',
        'Gylden til rødbrun med kraftig hvitt til beige holdbart skum. Lett til kraftig tåkete.',
        'Tydelige til kraftige fruktestere med banan, fersken, plomme og/eller sitron. Merkbar til kraftig maltaroma, med karakter av korn, brød, kjeks og/eller karamell. Svak ristede noter kan forekomme i mørkere varianter. Merkbare til tydelige fenoler, med nellik, pepper og/eller kokt skinke. Merkbar til kraftig maltsødme, balansert av svak til tydelig bitterhet og fraværende til merkbar syrlighet. Lyse varianter har svak til merkbar humlebitterhet; i mørke varianter kan bidrag fra ristet malt øke bitterheten.',
        'Medium til fyldig kropp. Middels til høy karbonering. Kan ha svak varmende alkohol.', 'Weihenstephaner Vitus: Lys type.
Andechs Weizenbock: Lys type med noe sterkere maltpreg.
Schneider Weisse Aventinus: Mørk type; mørkt brød, ristede noter i smaken.
Erdinger Pikantus: Mørk type; søt, lite maltpreg i aroma og smak, etanol.'),
       ('dd4c581a-2bf8-5155-95c9-6def00b39f54', 'ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Dry stout', '2025-11-25',
        '2025-11-25: Oppdatering av mengdeord og beskrivelser.',
        'I hjemmebryggersammenheng er forskjellen på stout og porter at stouten er preget av ristet bygg og har en hardt ristet karakter, mens porteren er rundere og bløtere. I kommersiell sammenheng er grensen ofte mer flytende. Gode eksempler kjennetegnes ved komplekst, mørkt maltpreg i balanse med bitterhet.',
        '1036', '1050', '1007', '1011', '4', '5', '30', '50', '50', '100',
        'Kraftig ristede og kaffeaktige noter, som følges av sjokolade og toffee. Fraværende til svak duft som normalt kjennetegnes i engelsk humletyper, med preg av blomster, tobakk og/eller jord. Fraværende til tydelige fruktestere.',
        'Rødsort til sort, Klar til lett tåkete. Kraftig, hvitt til kremfarget skum.',
        'Tydelig til kraftig ristet smak, som kan ha karakter av kaffe, sjokolade, lakris og/eller korn. Brent karakter og humlebitterhet karakteriserer ettersmaken. Fraværende til merkbar syrlighet fra røstet korn gir ekstra balanse i smaken.',
        'Lett kropp. Lav karbonering. De store irske bryggeriene bruker blandingsgass, som man i hjemmebryggersammenheng skal se bort fra.', 'Guinness Draught, Murphy''s Irish Stout.'),
       ('8110bb73-b4c6-5842-9c15-a4a955d7daed', 'ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Sweet stout', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'Sweet stout er en samlebetegnelse for forskjellige typer søte stouts. Milk stout er tradisjonelt brygget med laktose, og var markedsført som en nærende øl til barn og gravide. Andre typer sweet stout under navn som oyster stout eller cream stout, skiller seg fra dry stout med en grunnleggende sødme.',
        '1035', '1066', '1010', '1022', '3', '5.7', '15', '25', '70', '100',
        'Tydelig til kraftig maltaroma, med karakter av toffee, karamell, søt lakris, melkesjokolade og/eller kaffe. Fraværende til svake fruktestere. Fraværende til svak diacetyl. Humle skal være fraværende.',
        'Mørkebrun til sort, med kraftig skum, som er hvitt til kremfarget. Klar til lett tåkete.',
        'Tydelig til kraftig ristet smak, balansert av en grunnleggende sødme. Karakter av sjokolade, toffee, karamell og/eller lakris. I meget søte eksempler kan laktosen smake som sukker og lys melkesjokolade. Brente noter kan forekomme. Svak humlebitterhet og fraværende humlesmak.',
        'Medium til fyldig kropp. Lav karbonering.', 'Left Hand Milk Stout, Marston''s Oyster Stout, St Peter''s Cream Stout, Mackeson''s XXX Stout (milk stout).'),
       ('b3b9cd73-b03d-5506-9a00-bf5b4bc253c3', 'ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Oatmeal stout', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'En stout som tar karakter fra et visst innhold av havre.', '1047', '1060', '1011', '1018', '4.5', '6', '20', '45',
        '70', '100', 'Tydelig til kraftig maltaroma, med karakter av toffee, karamell, sjokolade, kjeks, korn, lakris og/eller kaffe. Fraværende til svake fruktestere. Fraværende humle.',
        'Mørkebrun til sort, med kraftig skum som er hvitt til kremfarget. Klar til lett tåkete.',
        'Tydelig til kraftig ristet smak, med karakter av sjokolade, toffee, karamell og/eller lakris, balansert av en viss maltsødme. Svak til kraftig karakter av havre. Humlesmaken skal være fraværende til svak, og bitterheten skal være svak til merkbar.',
        'Medium til fyldig kropp, med en fet og silkebløt tekstur. Lav til middels karbonering.', 'Nøgne Ø Havre Stout, Samuel Smith''s Oatmeal Stout.'),
       ('4bcdd065-4470-5345-95f4-745c53d3b019', 'ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Porter', '2024-11-27', '2024-11-27: Mindre språklige endringer.',
        'I hjemmebryggersammenheng er forskjellen på porter og stout at porteren er rundere og mykere, mens stouten er preget av ristet bygg og hardt ristet karakter. I kommersiell sammenheng er grensen ofte mer flytende.',
        '1046', '1063', '1012', '1020', '4.5', '6.2', '20', '40', '50', '80',
        'Tydelig til kraftig aroma av mørk malt, som kan ha karakter av toffee, karamell, sjokolade, kaffe og/eller lakris. Svake til tydelige fruktestere, som kan ha karakter av tørket frukt, rosin og/eller demerarasukker. Fraværende til merkbar duft av humle.',
        'Brun til rødsort, med kremfarget til lyst brunt skum. Klar til lett tåkete.',
        'Tydelig til kraftig maltsmak som kan ha karakter av toffee, karamell, sjokolade, kaffe, ristet brød og/eller lakris. Merkbar til tydelig maltsødme balanseres med humlebitterhet og syre fra røstet malt. Humlesmaken skal være fraværende til svak, og bitterheten skal være svak til tydelig. Svak til merkbar syre. Ettersmaken er søtlig med tydelig preg av røstet malt.',
        'Medium kropp. Lav til middels karbonering.', 'Samuel Smith''s Taddy Porter, Fuller''s London Porter, Anchor Porter.'),
       ('d93f53b4-4ad5-56de-9b6e-839f5d42ece1', 'ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'E', 'Moderne porter og stout', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'Portere og stouts som er kjennetegnet ved å være kraftigere humlet enn de tradisjonelle typene.', '1048', '1063',
        '1010', '1022', '4.8', '6.2', '30', '50', '50', '100',
        'Svak til tydelig maltaroma, som både kan ha den milde porter-karakter og den hardt ristede stout-karakter. Det kan være noter av toffee, karamell, sjokolade, lakris, kaffe, ristet brød, kjeks og/eller korn. Merkbar til kraftig humlearoma – alle typer er tillatt. Svake til merkbare fruktestere, som kan være overdøvet av humlen.',
        'Rødsort til sort, med kraftig skum som er hvitt til lysebrunt. Klar til lett tåkete.',
        'Svak til tydelig maltsmak som kan ha karakter av toffee, karamell, sjokolade, lakris, kaffe, ristet brød, kjeks og/eller korn. Merkbar til kraftig humlesmak, merkbar til tydelig bitterhet.',
        'Lett til fyldig kropp. Lav til middels karbonering.', 'Sierra Nevada Porter, Sierra Nevada Stout, Nøgne Ø Porter.'),
       ('5f57a8fc-3e3f-5521-9c6d-53a7e99e2bbb', 'ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'F', 'Foreign extra stout', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'En kraftigere utgave av enten dry eller sweet stout, opprinnelig brygget til eksport til de tropiske markeder.',
        '1057', '1076', '1011', '1018', '6.1', '8', '30', '70', '60', '100',
        'Tydelig til kraftig ristet maltaroma som kan ha karakter av lakris, mørk sjokolade, karamell og/eller brun farin. Svake til merkbare fruktestere, som kan ha karakter av tørket frukt. Fraværende til svak humlearoma. Fraværende til svak vinøs alkohol, som ikke skal virke spritaktig.',
        'Brunsort til sort. Holdbart skum, hvitt til kremfarget. Klar til lett tåkete.',
        'Tydelig til kraftig ristet maltsmak, som kan ha karakter av lakris, mørk sjokolade, karamell og/eller brun farin. Både søte og mer tørre eksempler er akseptable. Merkbar til kraftig humlebitterhet. Kraftig ristet eller brent ettersmak.',
        'Medium til fyldig kropp. Middels karbonering.', 'Inderøy Stut, Guinness Foreign Extra Stout, Guinness Special Export, Lion Stout (Sri Lanka).'),
       ('3ff802a5-4831-5b34-93f3-e67d8cd6160d', 'ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'G', 'Baltisk porter', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'Undergjæret porter, utviklet som Østersjølandenes versjon av den engelske imperial stout.', '1064', NULL, '1015',
        '1030', '6.3', '9.5', '35', '65', '60', '100',
        'Svak til tydelig ristet maltaroma, som kan ha karakter av lakris, karamell og/eller brun farin. Fraværende til svak humlearoma. Svak til kraftig alkoholkarakter, som kan virke spritaktig. Fraværende til tydelige fruktestere, som kan ha karakter av tørket frukt. Fraværende til svak DMS.',
        'Mørkebrun til sort. Holdbart skum, hvitt til lysebrunt i farge. Klar til lett tåkete.',
        'Merkbar til kraftig søtlig maltsmak, som kan ha karakter av lakris, karamell og/eller brun farin. Ingen brente noter. Merkbar til kraftig vinøs alkohol. Svak til tydelig humlebitterhet, som bare akkurat balanserer sødmen.',
        'Medium til fyldig kropp. Middels til høy karbonering.', 'Thisted Limfjordsporter, Carlsberg Carls Porter.'),
       ('2f5e6fdd-7d32-50a9-9ecf-8c54432407a1', 'ccf5e742-fa27-5b94-ba73-6f16356ca010', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'H', 'Imperial stout', '2025-04-23', '2025-04-23: Fullrevisjon.',
        'Et smaksrikt, mørkt øl med store variasjoner og tolkninger. Eksempler er bløtere og mildere engelsk-inspirerte versjoner og kraftigere amerikansk-inspirerte versjoner. På tross av kraftige smaker og kompleksitet skal ølet være balansert.',
        '1070', '1115', '1014', '1028', '7', '12', '50', '90', '70', '100',
        'Tydelig til kraftig røstet maltaroma, som kan ha karakter av sjokolade, karamell, kaffe, kjeks, vørter, lakris, brent malt, soyasaus og/eller aske. Merkbar til tydelig humlearoma. Fraværende til merkbar alkohol, som da ikke skal virke spritaktig. Fraværende til tydelige fruktestere, som kan være vinøse og ha karakter av tørket frukt.',
        'Mørk rødbrun til sort. Klar til lett tåkete. Beige til brunt, lett til kraftig skum.',
        'Tydelig til kraftig røstet maltsmak, som kan ha karakter av sjokolade, karamell, kaffe, kjeks, lakris, brent malt, soyasaus og/eller aske. Merkbar til tydelig humlesmak, merkbar til kraftig bitterhet fra brent malt og humle. Maltsødmen skal være i balanse med bitterhet. Svak syre kan balansere mot sødme og bitterhet. Fraværende til tydelige fruktestere.',
        'Medium til fyldig kropp. Lav til middels karbonering.', 'Samuel Smith: Lakris, vinøs. Kompleks. Myk munnfølelse. Mer humle i smak enn aroma.
Kinn Tykjen: Tyggegummi, fruktestere, aske. Spritaktig.
Nøgne Ø Imperial Stout: Ask, søtere, mer syrlig. 
Lervig Konrad Stout: Vinøs, fruktestere, søtere. Alkohol i smak. Tynnere maltsmak.
Amerikanske slagere som Great Divides Yeti, Speedway Stout og lignende er selvsagt innenfor.');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, updated, updated_notes, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, ibu_min, ibu_max, ebc_min, ebc_max, aroma,
                         look, flavor, mouthfeel, examples)
VALUES ('2e65c84a-d852-5791-89f7-93277639c052', '52d184dc-771e-556e-bf35-7dfe813d2d80', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Belgisk blond', '2025-11-25', '2025-11-25 Mindre korreksjoner.',
        'En lys og lettdrikkelig belgisk øltype med preg av belgisk gjær.', '1055', '1065', '1008', '1014', '5.5', '6.9', '20', '30', '7', '20',
        'Merkbare til tydelige fenoler, som kan være krydrede og/eller syrlige. Svake til tydelige fruktestere, som kan ha karakter av banan, ananas og/eller tyggegummi. Svak til tydelig maltaroma som kan ha karakter av karamell, brødskorpe og/eller kornhams. Fraværende til svak humlearoma med karakter av europeiske humletyper. Fraværende til svak alkohol.',
        'Halmgul til lys ravfarget. Klar til medium tåkete. Kremet, hvitt skum. ',
        'Tydelig til kraftig sødme, som balanseres av syre og bitterhet. Svak til merkbar maltsmak som kan ha karakter av karamell og/eller brødskorpe. Svak til merkbar humlesmak og bitterhet. Særpreg fra aroma gjenspeiles i smak.',
        'Lett til medium kropp. Høy karbonering.', 'La Trappe Blond: kompleks malt
Leffe Blond: ren, men fenolisk
Nøgne Ø Blonde'),
       ('c937172d-6377-5620-8bd2-d9febef72182', '52d184dc-771e-556e-bf35-7dfe813d2d80', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Lys sterk belgisk ale', '2025-11-25',
        '2025-11-25 Mindre korreksjoner.',
        'Lyse sterke belgiske ales stammer fra en av to historiske tradisjoner: munkenes tripel og de Duvel-inspirerte gyldne ales. I praksis er det mye overlapp blant de kommersielle eksemplene.',
        '1066', NULL, '1007', '1015', '7', NULL, '20', '40', '7', '25',
        'Merkbare til kraftige fruktestere og fenoler, som kan ha karakter av ananas, appelsin og pepper, banan, koriander, vanilje og/eller nellik. Svak til tydelig humlearoma, som kan ha karakter av gress, krydderurter og/eller blomster. Fraværende til merkbar maltaroma, som kan ha karakter av lyst brød, korn og/eller svak karamell. Fraværende til merkbar brettanomyces. Fraværende til svak alkohol.',
        'Halmgul til ravfarget. Kraftig hvitt skum. Klar til middels tåkete.',
        'Svak til merkbar søtlig maltsmak, som kan ha karakter av karamell og brødskorpe. Tydelige til kraftige fenoler og fruktestere. Svak til tydelig humlesmak og -bitterhet. Særpreg fra aroma går igjen i smaken. Smaken er kjennetegnet ved kompleksitet og har en tørr avslutning. Svak til merkbar syrlig fruktighet kan balansere maltsødmen.',
        'Lett til medium kropp. Høy karbonering. Fraværende til merkbart varmende alkohol.', 'Bosteels Tripel Karmeliet: karamell, sitrus, humlesmak, marsipan, sødme og syre.
Het Anker Gouden Carolus Tripel: fruktestere, humlearoma, nellik.
St.Bernardus Tripel: sitrus, korn, fruktestere, tyggegummi, balansert.
Chimay Triple: sitrus, fenoler, krydret, humlebitterhet.
Duvel: tørr, sitrus.
Westmalle Tripel: fruktig, balansert, merkbar sødme, marsipan, varmende alkohol.
La Trappe Tripel: søtere, svak humlearoma, kraftige fruktestere, tydelig sødme, merkbar humlesmak.
Maredsous: mindre fenoler og fruktestere, mer maltsødme og karamell, syre balanserer.
Kinn Bøvelen: svakere preg av fenoler og fruktestere.
'),
       ('b55225d7-9bec-54a7-8840-5607e87fd0d4', '52d184dc-771e-556e-bf35-7dfe813d2d80', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Bière de garde', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'En nordfransk gårdsøl, som på grunn av lang og kjølig lagring har en god del lager-karakter.', '1055', '1080',
        '1011', '1018', '5.5', '8.5', '20', '35', '12', '30',
        'Svak til tydelig maltaroma, som kan ha karakter av brødskorpe og/eller karamell. Svak humlearoma, med karakter av krydderurter. En svak note av jord og kjeller. De lysere eksemplene skal ha mer humlekarakter, mens de mørkere har mer maltkarakter.',
        'Gylden til kobberfarget. Klar til lett tåkete.', 'Svak til tydelig maltsmak med en markant maltsødme. Svak humlesmak og bitterhet.', 'Medium kropp. Middels til høy karbonering.',
        'Jenlain Blond, CH''TI Blond, Jenlain Ambrée.'),
       ('59308f25-1d16-5665-870c-dd7cfc4850f9', '52d184dc-771e-556e-bf35-7dfe813d2d80', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Saison', '2025-11-25', '2025-11-25 Mindre korreksjoner.',
        'Et kompleks og friskt belgisk gårdsøl med god utgjæring, hvor den komplekse aromaen og smaken overveiende stammer fra gjæren. Øltypen er ofte preget av humle og fenoler, eller fruktighet og maltsødme.',
        '1050', '1070', '1004', '1015', '5', '7', '20', '50', '7', '25',
        'Fraværende til merkbar maltaroma, som kan ha karakter av lyst brød, korn og/eller svak karamell. Svak til tydelig humlearoma, som kan ha karakter av gress, krydderurter og/eller blomster. Merkbare til kraftige fruktestere og fenoler, som kan ha karakter av ananas, appelsin og pepper, banan, koriander, vanilje og/eller nellik. Fraværende til merkbar brettanomyces. Fraværende til svak alkohol.',
        'Halmgul til ravfarget. Kraftig hvitt skum. Klar til medium tåkete.',
        'Ofte god utgjæring med en tørr avslutning, lite restsødme. Fraværende til svak maltsmak, som kan ha karakter av lyst brød og/eller svak karamell. Svak til kraftig humlesmak, som kan ha karakter av gress, krydderurter og/eller blomster. Merkbar til tydelig humlebitterhet. Merkbare til kraftige fruktestere og fenoler, som kan ha karakter av ananas, appelsin og pepper, banan, koriander, vanilje og/eller nellik. Fraværende til svak alkohol. Fraværende til merkbar brettanomyces.',
        'Medium kropp. Høy karbonering. Kan være snerpende.', 'Saison Dupont: fersk humle, pepper, banan, grapefrukt, tørr, nesten snerpende.
De Glazen Toren Saison d''Erpe-Mere: søt frukt i aroma, appelsin, pepper.
St. Feullien Saison: søtere, brente mandler, lakris, mindre humle, nellik/fenoler.
Lindheim Farmhouse Ale: svovel, fruktig, banan, lite bitterhet.
Kinn Slåtteøl: svovel, merkbar karamell, søtere og mindre bitter, mer fruktig enn fenolsk, mindre humle.
'),
       ('569bb9ed-1d80-53c6-b42f-fcb1a41c17c2', 'b4f37b07-100c-5cb7-a125-3c173536ce5b', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Belgisk dubbel/bruin', '2025-11-25',
        '2025-11-25 Mindre korreksjoner.', 'En mørk belgisk type, i moderat alkoholstyrke, kjent både fra klostere og andre belgiske bryggerier.', '1056', '1070', '1010', '1016', '5.9', '7.4', '18',
        '25', '30', '70',
        'Svak til tydelig maltaroma, som kan ha karakter av karamell, nøtter, brød og/eller sjokolade. Fraværende til svak humlearoma, med karakter fra europeiske humletyper. Merkbar til kraftig vinøs karakter av tørkede frukter fra fruktestere og alkohol. Svak fenolisk-krydret karakter.',
        'Lys kobberfarget til mørk rødbrun. Klar til middels tåkete. Kraftig kremfarget skum.',
        'Svak til tydelig maltsmak, som kan ha karakter av karamell, nøtter, brød og/eller sjokolade. Fraværende til svak humlesmak og svak til tydelig bitterhet. Merkbar til kraftig vinøs karakter av tørkede frukter fra fruktestere og alkohol.',
        'Medium til fyldig kropp. Høy karbonering.', 'Nøgne Ø Brun, Westmalle Dubbel, Leffe Brune, Chimay Rød.'),
       ('f677c31a-28ec-5ec3-aebd-f0eaf6b029f2', 'b4f37b07-100c-5cb7-a125-3c173536ce5b', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Mørk sterk belgisk ale', '2025-11-25',
        '2025-11-25 Mindre korreksjoner.',
        'Det sterkeste klosterølet som ble brygget siden middelalderen. Opprinnelig bare brygget på klostre nordenfor vinbeltet som flytende brød, men har siden 1900-tallet også vært brygget av kommersielle bryggerier. Ølet er maltrikt og komplekst, og gjæren skaper særpreget. Det er store variasjoner i styrkegraden av smaks- og aromatyper, men ingen av ølene er "kraftigst" på alt. Det skal ha særpreg, men allikevel være balansert. Brukes ofte til mat eller desserter.',
        '1076', '1100', '1012', '1024', '8', '10.5', '20', '50', '35', '70',
        'Tydelig til kraftig maltaroma med preg av mørkt malt, som kan ha karakter av brød, nøtter, marsipan, og/eller karamell. Fraværende til svak aroma av kandissukker og/eller brun farin. Tydelig til kraftig vinøs karakter fra fruktestere og alkohol, med preg av rosiner og/eller tørkede frukter. Fraværende til kraftig fenolisk-krydret karakter. Fraværende til merkbar humlearoma.',
        'Mørk kobberfarget til mørk rødbrun. Kraftig kremfarget skum, oftest kort varighet. Klar til medium tåkete.',
        'Tydelig til kraftig vinøs karakter av tørkede frukter fra fruktestere og alkohol. Svak til kraftig maltsmak, som kan ha karakter av brød, nøtter, marsipan og/eller karamell. Fraværende til svak smak av kandissukker og/eller brun farin. Fraværende til merkbar humlesmak. Tydelig til kraftig restsødme. Merkbar syre balanserer maltsødmen. Svak til tydelig humlebitterhet. Alkoholen kan oppleves som kraftig varmende, men skal ikke ha preg av fusel eller høyere alkoholer.',
        'Medium til fyldig kropp. Høy karbonering. Varmende alkohol.', 'Rochefort 10: Kraftige fenoler og humle.
Blå Chimay: Bløt og mild.
Westvleteren 12: kraftig karamell, mellomting mellom Blå Chimay og Rochefort 10.
St.Bernardus Abt 12: Fruktig, balansert.
Het Anker Cuvee Van De Keizer: søtlig, fruktestere, vinøs.
Geiranger Bryggeri Helvetesgjølet Quadrupel: kraftige fruktestere og fenoler, umami.'),
       ('753d29e7-1705-5808-819f-8e2e33e70041', 'bf395d36-b521-541e-a70e-89af5825e5dd', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Gueuze lambic', '2024-11-27', NULL,
        'Villgjæret sesongøl (brygges i oktober-mai, under 15 °C i luften) fra Zenne-dalen sørvest for Brüssel. 30-40 % umaltet hvete. Ølet kjøles ned i coolship på åpent loft over natten, der 120+ typer mikroorganismer infiserer ølet. Humlen som brukes er to-tre år gammel. Ølet fatlagres og blendes mellom årgangene.',
        '1044', '1063', '1000', '1010', '5', '6.5', '11', '23', '8', '25',
        'Kompleks aroma fra villgjær og bakterietyper. Tydelig til kraftig, men balansert aroma, som kan ha preg av brettanomyces, stall, fjøs, geit, sitrus, grapefrukt, sitron, urter, gammel humle, lær og/eller jordslått kjeller. Fraværende til merkbar maltaroma med lyst brød og/eller kjeks. Fraværende til tydelige fruktestere.',
        'Halmgul til ravfarget. Lett til medium tåkete. Fraværende til kremet, hvitt skum.',
        'Aroma gjenspeiles i smak, med kraftigere preg av grapefrukt og sitrus. Tydelig til kraftig syrlighet, skal ikke være eddikaktig. Svak til merkbar maltsødme bidrar til balanse. Svak til merkbar humlebitterhet av gammel humle.',
        'Medium kropp. Middels til høy karbonering.', '3 Fonteinen Geuze, Cantillion Gueuze, Oud Beersel Oude Geuze.'),
       ('e6d602a8-fb6a-5778-9941-376cfe7d413d', 'bf395d36-b521-541e-a70e-89af5825e5dd', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Belgisk frukt lambic', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'Spontangjæret øl i karbonert utgave. Kompleksiteten og den originale rustikke karakter er vanskelig å sette ord på, og derfor anbefales det først og fremst å smake de klassiske eksempler. De søtede varianter, fra f.eks. Lindemans og St. Louis passer ikke i denne øltypen. Kirsebær (kriek) og bringebær (framboise) er de mest utbredte typer, men andre typer finnes også, som f.eks. solbær, aprikos, vindruer og blåbær.',
        '1040', '1072', '1008', '1016', '4.2', '7', '15', '21', NULL, NULL,
        'Svak til kraftig karakter av det valgte bær eller frukt. Den komplekse blandingen av villgjær og bakterietyper kan gi inntryk av grapefrukt, stall, krydderurter, halm, lær og/eller jordslått kjeller. Fraværende malt- og humlearoma.',
        'Tar ofte farge etter frukten – det er dog ikke alle frukter eller bær som avgir noe særlig farge. Lett til medium tåkete. Lite til stort skum.',
        'Tydelig til kraftig syrlighet dominerer smaken, som dog ikke skal være eddikaktig. Svak til kraftig karakter av det valgte bær eller frukt. Svak til tydelig grapefrukt-karakter som også kan virke bitter. Inntryk av gress, krydderurter, tre, stall, lær og/eller frukt kan bidra ytterligere til kompleksiteten.',
        'Medium kropp. Middels til høy karbonering.',
        '3 Fonteinen Kriek, Cantillon Kriek, Cantillon Vigneronne, Cantillon Rosé de Gambrinus, Oud Beersel Oude Kriek, Boon Kriek, Boon Framboise, Nøgne Ø Tyttebær.'),
       ('02006894-f2d6-50d1-acb2-73bfaf50ec36', 'bf395d36-b521-541e-a70e-89af5825e5dd', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Flamsk surøl', '2025-11-25', '2025-11-25 Mindre korreksjoner.',
        'Et komplekst og friskt øl med røtter fra Flandern. Michael Jackson (ikke popstjernen) laget et kunstig skille mellom flamsk rød og oud bruin, men bryggerne skiller ikke mellom disse. Fatlagring gir preg av eik, og blending av unge og lagrede øl gir kompleksitet og balanse.',
        '1046', '1074', '1003', '1012', '4.5', '8', '15', '25', '30', '70',
        'Merkbar til kraftig syrlig aroma som minner om balsamicoeddik, sitron og/eller lime. Svake til tydelige fruktestere med tørket frukt og/eller røde bær som kirsebær, svisker, tranebær. Svak til tydelig karamell og/eller røstet malt som kan bidra til kompleksitet. Fraværende til merkbart preg av eik. Fraværende til merkbar krydret aroma, med preg av hvit pepper, skogbunn og/eller aceton. Fraværende til svak diacetyl.',
        'Kobberfarget til mørk rødbrun. Klar til lett tåkete. Fraværende til lett, kremfarget skum.',
        'Tydelig til kraftig og kompleks syrlighet som balanseres av maltsødme. Balanse kan gå både i syrlig og søtlig retning. Syren kan bestå av både sitrus/lime, melkesyre og/eller balsamicoeddik, men ølet skal ikke ha stikkende eller skarp eddiksmak. Svak til merkbar maltsmak som kan ha preg av knekk, toffee eller karamell. Særpreg fra aroma som fruktighet, eik og krydder gjenspeiles i smak.',
        'Lett til medium kropp. Lav til middels karbonering. Fraværende til svak astringens.', 'Rodenbach Grand Cru: Røde bær, eik, balsamico, aceton, restsødme.
Duchesse de Bourgogne: Balsamico, aceton, karamell, søt.
Van Honsebrouck Bacchus: ingen balsamico, bare sitronsyre, lett.
Omer Vander Ghinste Vanderghinste (karamell, humle, søt, lett).
Rodenbach Classic, Liefman’s Goudenband, Liefman’s Oud Bruin, Omer Vander Ghinste Cuvée des Jacobins.
'),
       ('aedfaf6e-cab8-5b70-9996-15408ad03b17', 'bf395d36-b521-541e-a70e-89af5825e5dd', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Berliner weisse', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.', 'En lett tysk hveteøl med tydelig karakter av melkesyre. Tradisjonelle utgaver kan ha svak karakter av brettanomyces, men da lett og floralt.
      ', '1025', '1032', '1004', '1006', '2.8', '3.6', '3', '8', '5', '10', 'Svak til tydelig syrlig aroma, som har karakter av melkesyre og sitronjuice. Svake til merkbare fruktestere, ofte med preg av banan. Fraværende til svakt preg av korn. Fraværende til svak, gressaktig humle.', 'Lys halmgul til halmgul. Lett til kraftig tåkete. Kremet, hvitt, holdbart skum.', 'Ren og syrlig smak, med karakter av melkesyre og sitronjuice. Svak til merkbar brødaktig og søtlig maltsmak, med preg av mel og/eller korn. Fraværende humle.', 'Lett kropp. Høy karbonering.', 'Berliner Kindl Berliner Weisse, Bayrischer Bahnhof Berliner Weisse.');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, updated, updated_notes, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, ibu_min, ibu_max, ebc_min, ebc_max, aroma,
                         look, flavor, mouthfeel, examples)
VALUES ('b50e30b1-45f7-5e0b-8bd9-d597c4f4ff22', 'bf395d36-b521-541e-a70e-89af5825e5dd', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'E', 'Gose', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'Et lyst og forfriskende hveteøl fra Tyskland med en syrlig og salt karakter. Merk at ølet skal ha en ren syrlighet uten trekk som jord, stall og andre typiske brettanomyceskarakterer i aroma eller smak. Mange kommersielle eksempler er tilsatt frukt eller bær, men disse faller inn under kategori 13A.',
        '1036', '1050', '1006', '1010', '4', '5.3', '5', '12', '6', '10',
        'Svak til merkbar maltaroma med karakter av loff. Svak til tydelig fruktig, syrlig lukt som kan minne som sitrusfrukt og/eller steinfrukt. Fraværende til svak karakter av koriander. Fraværende humlearoma.',
        'Halmgul til lys gyllen, med moderat til kraftig lyst skum. Svak til kraftig tåkete.',
        'Svak til merkbar loffaktig maltsmak. Svake til merkbare fruktestere, spesielt steinfrukt og sitrus. Svak til tydelig syrlig, hvor syren balanserer maltet. Svak til merkbar saltsmak. Fraværende til svak bitterhet, uten tydelig humlekarakter. Syrlig ettersmak.',
        'Lett til medium kropp. Høy karbonering.',
        'Bayerischer Bahnhof Leipziger Gose, Haandbryggeriet Drofn Gose, Westbrook Gose, Brekeriet Beer, Hartmannsdorf Original Ritterguts Gose (av og til for mye DMS, det er ikke en del av stilen), Mohawk Anything Gose.'),
       ('1dfb4c76-03dc-5066-8266-e0da14067826', 'b820a2f6-87e2-5d5b-b166-d653b7cc00cf', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Stjørdalsøl', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'Brygget fra gammelt av i Trøndelag, stilen har i dag hovedsete i Stjørdal. Ølet har kraftig maltsmak balansert med røyk fra oreved. Malt: Tørket med oreved i et såinnhus, som kan gi et ganske fett røykpreg med hint av skinke, lær og ren tobakk. Gjerne bygg fra lokal avling. En del blander røykmaltet med vanlig basismalt. Vann: En del bruker einerlåg i mesking, noen bruker einer som sil i rosten. Humle: Som regel edelhumler, men noen varierer også med amerikanske humletyper. Tilsettes i starten av kok. Mesketid: 1 time. 2 timer på råøl. Koking: ca. 60 minutter (ikke koking på råøl). Gjær: Øltypen har den siste generasjonen blitt gjæret med Idun blå (gir mer fruktig, floralt preg), gjæret på 20-30 grader. Dahlsgjær (gir mer bananpreg) er fortsatt i bruk, men ikke like mye som før. Andre typer kommersiell ale-gjær er også i bruk.  . Det er for tiden ikke identifisert opprinnelige gjærtyper (kveik).',
        '1060', '1085', '1015', '1030', '6', '8.5', '0', '15', '10', '50',
        'Kraftig til dominerende aroma av orerøkt malt. Røykaromaen kan spenne fra kraftig røkt skinke og bacon, til mer lær (godt brukt sæletøy) og tobakk (uparfymert, perique), røyk. Fraværende til svak humle. Tydelig maltrik og fruktig duft, med noe korn. Moderne utgaver har litt mindre kraftig røyk. Svakt fruktig preg av gjæren, fraværende til merkbar banan- og esterpreg eller appelsin- og sitrusfrukter, avhengig av om det er brukt Idun blå, kveik eller andre gjærtyper.',
        'Stor variasjon, kan variere fra gylden til mørk brun. Svakt til middels tåkete. Liten eller fraværende skumkrone er akseptert.',
        'Maltsødme dominerer, men balanseres av røykpreg. Mens det i andre øl brukes bitterhet for å balansere, brukes det her røyk (i de kraftigste utgavene er dette et øl du blir tørst av å drikke). Kraftig karakter fra røykmalt, samt merkbar karamellisering av malt. Svak smak av einer som gir lett syre og friskhet dersom dette anvendes. Fraværende humlebitterhet og humlesmak. Som regel fraværende til svak smak av alkohol. Svake til merkbare fruktestere.',
        'Medium til fyldig kropp. Ingen eller lav karbonering.', 'Klostergården Alstadberger.'),
       ('0b1d365c-6c7c-5ae4-a423-66969637db45', 'b820a2f6-87e2-5d5b-b166-d653b7cc00cf', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Heimabrugg', '2024-11-27',
        '2024-11-27: Oppdatering av noen mengdeord og mindre språklige endringer.',
        'Tradisjonell øltype som i de siste generasjonene har blitt brygget rundt om i Voss og Hardanger. Som regel mørkt med preg av karamell pga lang koketid, lett humle og einer.', '1080', NULL,
        '1010', '1020', '7.5', '12', '30', '85', '10', '50',
        'Tydelig aroma av malt og karamell. Ofte tydelige fruktestere, med sitrus, appelsin med mer. Noen utgaver har merkbar aroma av kornhams, marmelade og kandisert frukt. Svak til kraftig innslag av einer. Tydelig til kraftig humlepreg. Fraværende til svakt røykpreg.',
        'Gylden til mørk brun, klar til uklar. Liten eller fraværende skumkrone er akseptert.',
        'Kraftig maltsødme, som balanseres av einer dersom dette anvendes. Tydelig karamellisering, som resultat av koking over åpen flamme. Maltsmaken kan ha preg av karamell, kjeks og/eller brød. Merkbar fruktighet fra estere, med preg av appelsin, tørket frukt med mer. Tydelig til kraftig humlebitterhet og humlesmak. Fraværende til svakt fenolsk (nellik), samt svak karakter fra røykmalt dersom dette anvendes. Fraværende smak av alkohol. Kan ha svakt preg av sopp (umami).',
        'Medium til fyldig kropp. Ingen til lav karbonering.', 'Voss Bryggeri Vossaøl 1814, Voss Bryggeri Vossaøl.'),
       ('b86d6659-7ba7-5c58-8116-a4af53cd475b', 'b820a2f6-87e2-5d5b-b166-d653b7cc00cf', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Kornøl', '2025-11-25', '2025-11-25 Mindre korreksjoner.',
        'Tradisjonell øltype somhar blitt brygget i Nordfjord og Sunnmøre i mange generasjoner. Vørteren er ikke kokt, men pasteuriseringen under mesking gjør at øltypen fortsatt har lang holdbarhet. Vørteren er gjæret med kveik, der denne gir særpreg som fruktighet, nøtter, fenoler og umami ut fra sine særpreg. Gjæringen starter på over 30 grader og er ferdig i løpet av et par dager. Ølet er friskt, fruktig og komplekst i smak og aroma.',
        '1060', '1080', '1015', '1025', '6.5', '8.5', '0', '15', '10', '30',
        'Tydelig fruktig aroma som kan ha preg av sitrus, appelsin, pære, røde epler, banan, plommer, ananas, gress og/eller korn/halm. Kan ha merkbare sæpreg som melkesyre, jord, skogbunn, sopp, nøtter og/eller blomster ut fra typen kveik som er brukt. Svaktil tydelig aroma av einer. Fraværende til merkbar humlearoma. Fraværende til merkbart innslag av fløtekaramell og/eller toffee, fraværende til merkbare fenoler med røyk elle andre fenoler (nellik). Fraværende til svakt vingummi- eller marsipanpreg, hasselnøtter. Fraværende til merkbar alkohol ut fra styrke.',
        'Halmgul til gyldengul, tåkete til uklar. Fraværende til lite skum.',
        'Svak til tydelig maltsødme, kan ha merkbart preg av korn eller mel. Fraværende til merkbar syre, da med preg av melkesyre, sitron og/eller appelsin. Fraværende til kraftig preg av einer. Fraværende til svak bitterhet fra humle, og/eller einer. Svake, men komplekse fruktestere (ofte sitrus) kan bidra til kompleksitet, og gjenspeiler aromaen. Kan ha merkbart preg av karamell og/eller toffee, samt svakt røykpreg dersom det er brukt røykmalt (da ofte røkt med bjørkeved).',
        'Lett til medium kropp. Ingen til lav karbonering.', 'Bygland Framgarden For the love of kveik, Brulandselva Kornøl'),
       ('7e0334c6-c7bd-5856-ae30-e9524b2a2cd0', '00595932-7481-500d-907a-86b744f3e7d7', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'A', 'Frukt/grønnsaksøl', '2024-11-27', NULL,
        'En harmonisk forening av frukt/grønnsak og øl. Det grunnleggende øl skal følge en klassisk øltype og i konkurranser skal både øltype og tilsetning angis. Merk at de kommersielle bryggerier, og dermed eksemplene, sjelden går etter å treffe en spesifikk grunnleggende øltype.',
        NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL,
        'Ølet skal følge den grunnleggende øltypen. Den valgte tilsetning skal bemerkes, men samtidig være i harmoni med ølet. Bemerk at forskjellige tilsetninger kan være mer eller mindre markante i deres karakter.',
        'Farge og skum skal følge den grunnleggende øltype, men den valgte tilsetning kan avspeiles.',
        'Ølet skal følge den grunnleggende øltypen. Den valgte tilsetning skal bemerkes, men samtidig være i harmoni med ølet. Bemerk at forskjellige tilsetninger kan være mer eller mindre markante i deres karakter.',
        'Kropp og karbonering skal følge den grunnleggende øltypen.', 'Haandbryggeriet Kreklingøl, Jacobsen Rosé Wit, Wittekerke Rosé (Wit med bringebær), Herslev Asparges (Weissbier med asparges).'),
       ('49c13590-7928-5f6a-8ece-6983228ca62d', '00595932-7481-500d-907a-86b744f3e7d7', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'B', 'Krydret øl', '2024-11-27', NULL,
        'En harmonisk forening av krydder og øl. Det grunnleggende øl skal følge en klassisk øltype og i konkurranser skal både øltype og tilsetninger angis. Juleøl hvor f.eks. appelsinskall inngår hører til i denne øltypen. Merk at de kommersielle bryggerier, og dermed eksemplene, sjelden går etter å treffe en spesifikk grunnleggende øltype.',
        NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL,
        'Ølet skal følge den grunnleggende øltype. Den valgte tilsetning skal kjennes, men samtidig være i harmoni med ølet. Merk at forskellige tilsetninger kan være mer eller mindre markante i deres karakter.',
        'Farge og skum skal følge den grunnleggende øltype, men den valgte tilsetning kan avspeiles.',
        'Ølet skal følge den grunnleggende øltype. Den valgte tilsetning skal kjennes, men samtidig være i harmoni med ølet. Bemerk at forskjellige tilsetninger kan være mer eller mindre markante i deres karakter.',
        'Kropp og karbonering skal følge den grunnleggende øltypen.', 'Nøgne Ø Spesial Holiday Ale, Nøgne Ø Underlig Jul, Thisted Porse Guld (Lys bock med pors).'),
       ('e25e78dd-47b9-5790-b770-0eb87262a732', '00595932-7481-500d-907a-86b744f3e7d7', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'C', 'Trelagret øl', '2024-11-27', NULL,
        'Øl lagret på trefat eller -spon. Det kan være noter fra sprit, enten fra tidligere bruk av fatet eller hvis sponen har trukket i det. Det grunnleggende øl skal følge en klassisk øltype og fungere harmonisk med trekarakteren. I konkurranser skal øltypen angis. Bemerk at de kommersielle bryggerier, og dermed eksemplene, sjeldent går etter å treffe en spesifikk grunnleggende øltype.',
        NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'Ølet skal følge den grunnleggende øltypen. Trelagring skal bemerkes, men samtidig være i harmoni med ølet.',
        'Farge og skum skal følge den grunnleggende øltype.', 'Ølet skal følge den grunnleggende øltypen. Trelagring skal kjennes, men samtidig være i harmoni med ølet.',
        'Kropp og karbonering skal følge den grunnleggende øltypen.',
        'Great Divide Oak Aged Yeti (Imperial stout på eikespon), Goose Island Bourbon County Stout (Imperial stout på bourbon-fat), Harviestoun Ola Dubh (Imperial stout på røykt whiskyfat).'),
       ('30af9e71-1cd4-5c4d-bf45-449f7f20beef', '00595932-7481-500d-907a-86b744f3e7d7', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'D', 'Andre røykøl', '2024-11-27', NULL,
        'Øl brygget på røykmalt, som ikke tilhører Klassisk røykøl. En harmonisk forening av røyk og øl. Det grunnleggende øl skal følge en klassisk øltype som i konkurranser skal angis.', NULL, NULL,
        NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 'Ølet skal følge den grunnleggende øltypen. Røyken skal bemerkes, men samtidig være i harmoni med ølet.',
        'Farge og skum skal følge den grunnleggende øltype.', 'Ølet skal følge den grunnleggende øltypen. Røyken skal bemerkes, men samtidig være i harmoni med ølet.',
        'Kropp og karbonering skal følge den grunnleggende øltypen.',
        'Haandbryggeriet Røyk Uten Ild, Nøgne Ø Sunturnbrew, Schlenkerla Weizen Rauchbier (Weissbier) og Ur-Bock Rauchbier (Doppelbock).'),
       ('744283e8-6364-5169-8f56-425358403cf3', '00595932-7481-500d-907a-86b744f3e7d7', '4cfcad25-dac7-5be5-859d-0f33ff5d10e6', 'E', 'Andre tilsetninger', '2024-11-27', NULL,
        'Øl med tilsetninger (f.eks. kaffe, sjokolade, honning og hylleblomst), som faller utenfor frukt, grønnsaker, krydder, krydderurter, tre og røyk; eller som kombinerer flere typer tilsetninger. Det grunnleggende øl skal følge en klassisk øltype og i konkurranser skal både øltype og tilsetning angis. Bemerk at de kommersielle bryggerier, og dermed eksemplene, sjeldent går etter å treffe en spesifikk grunnleggende øltype. Juleøl hvor f.eks. appelsinskall inngår hører til i øltypen krydret øl.',
        NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL,
        'Ølet skal følge den grunnleggende øltypen. Den eller de valgte tilsetninger skal bemerkes, men samtidig være i harmoni med ølet. Merk at forskellige tilsetninger kan være mer eller mindre markante i deres karakter.',
        'Farge og skum skal følge den grunnleggende øltype, men den valgte tilsetning kan avspeiles.',
        'Ølet skal følge den grunnleggende øltype. Den eller de valgte tilsetninger skal bemerkes, men samtidig være i harmoni med ølet. Merk at forskjellige tilsetninger kan være mer eller mindre markante i deres karakter.',
        'Kropp og karbonering skal følge den grunnleggende øltype.',
        'Mikkeller Beer Geek Brunch (Imperial stout med kaffe), Fraoch Heather Ale (Engelsk pale ale med lyng), Youngs Double Chocolate Stout (Sweet stout med sjokolade), Svaneke Choko Stout (Sweet stout med sjokolade og vanilje).');

INSERT INTO style_entry_fields (style_id, field_order, field_id, label, field_type, is_required)
SELECT s.id, f.field_order, f.field_id, f.label, f.field_type, f.is_required OR s.style_code = 'E'
FROM beer_styles s
JOIN style_categories c ON c.id = s.category_id
CROSS JOIN (SELECT NULL                                   AS style_code,
                   0                                      AS field_order,
                   '61c7a3db-a1f8-4cbc-8648-8f2c06c90055' AS field_id,
                   'Grunnleggende stil'                   AS label,
                   'BASE_STYLE'                           AS field_type,
                   TRUE                                   AS is_required
            UNION ALL
            SELECT NULL, 1, '662c8ca1-2afa-470f-8976-016e849c44e6', 'Tilsetningsstoffer', 'TEXT', FALSE
            UNION ALL
            SELECT 'A', 2, '74df9400-8ad7-48f6-8980-f27dcabf00aa', 'Frukt og grønnsaker', 'TEXT', TRUE
            UNION ALL
            SELECT 'B', 2, '4139c9dc-7f9d-4162-99f6-4786bb5913a8', 'Krydder og urter', 'TEXT', TRUE
            UNION ALL
            SELECT 'C', 2, 'b4a9f29e-72a6-48e8-9838-a0430d1ad431', 'Lagringsform og treslag', 'TEXT', FALSE
            UNION ALL
            SELECT 'C', 3, '3826c6da-387a-4479-a964-d650a15e843c', 'Tidligere innhold i fatet', 'TEXT', FALSE
            UNION ALL
            SELECT 'D', 2, 'e34096bd-7fd1-45e2-b7c3-339eac5e6819', 'Røykmalt og røykkilde', 'TEXT', FALSE
) f
WHERE c.version_id = '4cfcad25-dac7-5be5-859d-0f33ff5d10e6'
  AND c.category_number = 13
  AND s.style_code IN ('A', 'B', 'C', 'D', 'E')
  AND (f.style_code IS NULL OR f.style_code = s.style_code);
