--liquibase formatted sql

--changeset bryggerkonkurranse:006-import-bjcp-cider
-- Source: BJCP Style Guidelines, English PDF export for cider.
INSERT INTO style_guidelines (id, name, beverage_type) VALUES
    ('e9c33f26-cc6b-5d97-af96-4861f0755e75', 'BJCP – Sider', 'CIDER');

INSERT INTO style_guideline_versions (id, guideline_id, label) VALUES
    ('5f56fb24-86b1-5c97-a6af-515c5b257088', 'e9c33f26-cc6b-5d97-af96-4861f0755e75', '2015');

INSERT INTO style_categories (id, version_id, category_number, name) VALUES
    ('b04989d5-42ec-5a57-88d5-4a0a10aa0c5f', '5f56fb24-86b1-5c97-a6af-515c5b257088', 1, 'STANDARD CIDER AND PERRY'),
    ('2410e71d-1e8c-58ee-bf93-854589af097a', '5f56fb24-86b1-5c97-a6af-515c5b257088', 2, 'SPECIALTY CIDER AND PERRY');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, aroma, look, flavor, mouthfeel, examples)
VALUES ('1a7ddadf-0b97-5625-937f-5492c0dab3c5', 'b04989d5-42ec-5a57-88d5-4a0a10aa0c5f', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C1A', 'New World Cider', 'Source heading: C1A. New World Cider

A New World Cider is made from culinary/table apples, with wild or crab apples often used for acidity/tannin balance. Compared to other styles in this category, these ciders are generally relatively lower in tannin and higher in acidity. “New World” references the style, not a location, as ciders in this style are also made in eastern England, Australia, Germany, etc.

Overall Impression: A refreshing drink of some substance – not bland or watery. Sweet ciders must not be cloying. Dry ciders must not be too austere.

Comments: An ideal cider serves well as a “session” drink, and suitably accompanies a wide variety of food.

Varieties: Common (Winesap, Macintosh, Golden Delicious, Braeburn, Jonathan), multi-use (Northern Spy, Russets, Baldwin), crabapples, any suitable wildings.

Entry Instructions: Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (5 categories). If OG is substantially above typical range, entrant should explain, e.g., particular variety of apple giving high-gravity juice.

Vital Statistics: • OG: 1.045 - 1.065 • FG: 0.995 - 1.020 • ABV: 5.0 - 8.0%', 1045.000, 1065.000, 995.000, 1020.000, 5.0, 8.0, NULL, 'Clear to brilliant, pale to medium gold in color.', 'Aroma/Flavor: Sweet or low-alcohol ciders may have apple aroma and flavor. Dry ciders will be more wine-like with some esters. Sugar and acidity should combine to give a refreshing character. Acidity is medium to high, refreshing, but must not be harsh or biting.', 'Medium body. Some tannin should be present for slight to moderate astringency, but little bitterness.', '[US] Uncle John’s Fruit House Winery Apple Hard Cider, Tandem Ciders Pretty Penny (MI), Bellwether Spyglass (NY), West County Pippin (MA), White Winter Hard Apple Cider (WI), Wandering Aengus Ciderworks Bloom (OR), Æppeltreow Appely Brut and Doux (WI).'),
       ('7ff1e7f0-2dd4-5906-8d2e-768797f4b07e', 'b04989d5-42ec-5a57-88d5-4a0a10aa0c5f', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C1B', 'English Cider', 'Source heading: C1B. English Cider

English Cider includes the English “West Country” plus ciders inspired by that style. These ciders are made with bittersweet and bitter-sharp apple varieties cultivated specifically for cider making. English ciders are traditionally fermented and aged in wood barrels, which adds some character; however, the barrels used are rarely new, so there is no overt wood character.

Overall Impression: Generally dry, full-bodied, austere. Complex flavor profile, long finish.

Comments: Sweet examples exist, but dry is most traditional, particularly when considering the drying contributions of tannin.

Varieties: Kingston Black, Stoke Red, Dabinett, Porter’s Perfection, Nehou, Yarlington Mill, Major, various Jerseys, etc.

Entry Instructions: Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (dry through medium-sweet, 4 levels). Entrants MAY specify variety of apple for a single varietal cider; if specified, varietal character will be expected.

Vital Statistics: • OG: 1.050 - 1.075 • FG: 0.995 - 1.015 • ABV: 6.0 - 9.0%', 1050.000, 1075.000, 995.000, 1015.000, 6.0, 9.0, NULL, 'Barely cloudy to brilliant. Medium yellow to amber color.', 'Aroma/Flavor: No overt apple character, but various flavors and esters that suggest apples, particularly tannic varieties. English-style ciders commonly go through MLF (see Introduction/Aroma-and-Flavor) which produces desirable spicy/smoky, phenolic, and farmyard/old-horse characters. These flavor notes are positive but not required. If present, they must not dominate; in particular, the phenolic and farmyard notes should not be heavy. A strong farmyard character without spicy/smoky or phenolic suggests a Brettanomyces contamination, which is a fault. Mousiness is a serious fault.', 'Full. Moderate to high tannin, perceived as astringency and some bitterness. Carbonation still to moderate. Bottle-fermented or -conditioned ciders may have high carbonation, up to champagne levels, but not gushing or foaming.', '[US] Westcott Bay Traditional Very Dry, Dry and Medium Sweet (WA), Farnum Hill Extra-Dry, Dry, and Farmhouse (NH), Wandering Aengus Oaked Dry (OR), Montana CiderWorks North Fork (MT), Bellwether Heritage (NY). [UK] Oliver’s Traditional Dry, Hogan’s Dry and Medium Dry, Henney’s Dry and Vintage Still, Burrow Hill Medium, Aspall English Imperial.'),
       ('bb26ffd2-c46c-523a-8c96-e364558dea34', 'b04989d5-42ec-5a57-88d5-4a0a10aa0c5f', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C1C', 'French Cider', 'Source heading: C1C. French Cider

French Cider includes Normandy styles plus ciders inspired by those styles, including ciders made by various techniques to achieve the French flavor profile. These ciders are made with bittersweet and bitter-sharp apple varieties cultivated specifically for cider making. Traditional French procedures use small amounts of salt and calcium compounds (calcium chloride, calcium carbonate) to aid the process of pectin coagulation. These compounds may be used, pre-fermentation, but in limited quantity. It is a fault if judges can detect a salty or chalky taste. The enzyme PME (pectin methyl esterase) may also be used pre-fermentation for pectin coagulation. Note that the sweetness/gravity levels indicate an overall tendency, not a sharp delineation between English and French ciders.

Overall Impression: Medium to sweet, full-bodied, rich.

Comments: Typically made sweet to balance the tannin levels from the traditional apple varieties.

Varieties: Nehou, Muscadet de Dieppe, Reine des Pommes, Michelin, etc.

Entry Instructions: Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (medium to sweet only, 3 levels). Entrants MAY specify variety of apple for a single varietal cider; if specified, varietal character will be expected.

Vital Statistics: • OG: 1.050 - 1.065 • FG: 1.010 - 1.020 • ABV: 3.0 - 6.0%', 1050.000, 1065.000, 1010.000, 1020.000, 3.0, 6.0, NULL, 'Clear to brilliant, medium yellow to amber color.', 'Aroma/Flavor: Fruity character/aroma. This may come from slow or arrested fermentation (in the French technique of défécation) or approximated by back-sweetening with juice. Tends to a rich fullness. MLF notes of spicy-smoky, phenolic, and farmyard are common but not required (just as with English style), and must not be pronounced. The French expect more subtle MLF character than do the English.', 'Medium to full, mouth-filling. Moderate tannin, perceived mainly as astringency. Carbonation moderate to champagne-like, but at higher levels it must not gush or foam.', '[US] West County Reine de Pomme (MA), [France] Eric Bordelet (various), Etienne Dupont, Etienne Dupont Organic, Bellot'),
       ('6ba08a2b-2143-5a38-972f-2a46526e43d1', 'b04989d5-42ec-5a57-88d5-4a0a10aa0c5f', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C1D', 'New World Perry', 'Source heading: C1D. New World Perry

New World Perry is made from culinary/table pears.

Overall Impression: Mild. Medium to medium-sweet. Still to lightly sparkling. Only very slight acetification is acceptable. Mousiness, ropy/oily characters are serious faults.

Comments: Some table pears may contain significant amounts of sorbitol, in which case a dry perry may give an impression of sweetness due to sorbitol in the pears. Perception of sorbitol as sweet is highly variable from one person to the next. Hence, entrants should specify sweetness according to actual residual sugar amount, and judges must be aware that they might perceive more sweetness than how the perry was entered.

Varieties: Bartlett, Kiefer, Comice, Conference, etc.

Entry Instructions: Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (5 categories).

Vital Statistics: • OG: 1.050 - 1.060 • FG: 1.000 - 1.020 • ABV: 5.0 - 7.0%', 1050.000, 1060.000, 1000.000, 1020.000, 5.0, 7.0, NULL, 'Slightly cloudy to clear. Generally quite pale.', 'Aroma/Flavor: There is a pear character, but not obviously fruity. It tends toward that of a young white wine. No bitterness.', 'Relatively full, low to moderate tannin apparent as astringency.', '[US] White Winter Paarynat (WI), Uncle John’s Fruit House Winery Perry (MI)'),
       ('dc97b7de-5701-5ea2-8fd0-35b4361b03dc', 'b04989d5-42ec-5a57-88d5-4a0a10aa0c5f', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C1E', 'Traditional Perry', 'Source heading: C1E. Traditional Perry

Traditional perry is made from pears grown specifically for that purpose rather than for eating or cooking. Many “perry pears” are nearly inedible due to high tannins; some are also quite hard. Perry pears may contain substantial amounts of sorbitol, a non-fermentable sweet-tasting compound. Hence a perry can be completely dry (no residual sugar) yet taste sweet.

Overall Impression: Tannic. Medium to medium-sweet. Still to lightly sparkling. Only very slight acetification is acceptable. Mousiness and ropy/oily characters are serious faults.

Comments: Note that a dry perry may give an impression of sweetness due to sorbitol in the pears, and perception of sorbitol as sweet is highly variable from one person to the next. Hence entrants should specify sweetness according to actual residual sugar amount, and judges must be aware that they might perceive more sweetness than how the perry was entered.

Varieties: Butt, Gin, Brandy, Barland, Blakeney Red, Thorn, Moorcroft, etc.

Entry Instructions: Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (5 categories).

Vital Statistics: • OG: 1.050 - 1.070 • FG: 1.000 - 1.020 • ABV: 5.0 - 9.0%', 1050.000, 1070.000, 1000.000, 1020.000, 5.0, 9.0, NULL, 'Slightly cloudy to clear. Generally quite pale.', 'Aroma/Flavor: There is a pear character, but not obviously fruity. It tends toward that of a young white wine. Some slight bitterness.', 'Relatively full, moderate to high tannin apparent as astringency.', '[US] Æppeltreow Orchard Oriole Perry (WI); [France] Bordelet Poire Authentique and Poire Granit, Christian Drouin Poire, [UK] Oliver’s Classic, Blakeney Red, and Herefordshire Dry; Hogan’s Vintage Perry.'),
       ('392e3b83-141a-5b94-8d46-0e4fe7321ebe', '2410e71d-1e8c-58ee-bf93-854589af097a', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C2A', 'New England Cider', 'Source heading: C2A. New England Cider

This is a cider made with characteristic New England apples for relatively high acidity, with additives to raise alcohol levels and contribute additional flavor notes.

Overall Impression: Substantial body and character. Typically relatively dry, but can be somewhat sweet if in balance and not containing hot alcohol.

Comments: Additives may include white and brown sugars, molasses, small amounts of honey, and raisins. Additives are intended to raise OG well above that which would be achieved by apples alone. This style is sometimes barrel-aged, in which case there will be oak character as with a barrel-aged wine. If the barrel was formerly used to age spirits, some flavor notes from the spirit (e.g., whisky or rum) may also be present, but must be subtle.

Varieties: Northern Spy, Roxbury Russet, Golden Russet, Baldwin, etc.; many traditional New England apples.

Entry Instructions: Entrants MUST specify if the cider was barrel-fermented or aged. Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (5 levels).

Vital Statistics: • OG: 1.060 - 1.100 • FG: 0.995 - 1.020 • ABV: 7.0 - 13.0%', 1060.000, 1100.000, 995.000, 1020.000, 7.0, 13.0, NULL, 'Clear to brilliant, pale to medium yellow.', 'Aroma/Flavor: A flavorful cider with robust apple character, strong alcohol, and derivative flavors from sugar additives; traditionally dry.', 'Substantial, alcoholic. Moderate tannin.', '[US] Snowdrift Semi-Dry (WA), Blackbird Cider Works New England Style (NY).'),
       ('681a0ceb-833f-5260-a34c-b87bf2de9b0b', '2410e71d-1e8c-58ee-bf93-854589af097a', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C2B', 'Cider with Other Fruit', 'Source heading: C2B. Cider with Other Fruit

This is a cider with other fruits or fruit-juices added – for example, berry. This is the correct style to enter a beverage fermented from a combination of apple and pear juice.

Overall Impression: Like a white wine with complex flavors. The apple character must marry with the added fruit so that neither one dominates the other.

Entry Instructions: Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (5 categories). Entrants MUST specify all fruit(s) and/or fruit juice(s) added.

Vital Statistics: • OG: 1.045 - 1.070 • FG: 0.995 - 1.010 • ABV: 5.0 - 9.0%', 1045.000, 1070.000, 995.000, 1010.000, 5.0, 9.0, NULL, 'Clear to brilliant. Color appropriate to added fruit, but should not show oxidation characteristics. (For example, red berries should give red-to-purple color, not orange.)', 'Aroma/Flavor: The cider character must be present and must fit with the other fruits. It is a fault if the added fruit(s) completely dominate; a judge might ask, Would this be different if neutral spirits replaced the cider? A fruit cider should not be like an alco-pop. Oxidation is a fault.', 'Substantial. May be significantly tannic, depending on fruit added.', '[US] West County Blueberry-Apple Wine (MA), Bellwether Cherry Street (NY), Uncle John’s Fruit Farm Winery Apple Cherry, Apple Blueberry, and Apricot Apple Hard Cider (MI)'),
       ('d2f2f9ab-1cac-5df8-9a2e-c19bd0c1eb42', '2410e71d-1e8c-58ee-bf93-854589af097a', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C2C', 'Applewine', 'Source heading: C2C. Applewine

The term for this category is traditional but possibly misleading: it is simply a cider with substantial added sugar to achieve higher alcohol than a standard cider. As such it comes closer to a white wine than any other style. No fruit other than apples may be used in this style.

Overall Impression: Typically like a dry white wine, balanced, and with low astringency and bitterness.

Entry Instructions: Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (5 categories).

Vital Statistics: • OG: 1.045 - 1.070 • FG: 0.995 - 1.010 • ABV: 5.0 - 9.0%', 1045.000, 1070.000, 995.000, 1010.000, 5.0, 9.0, NULL, 'Clear to brilliant, pale to medium-gold. Cloudiness or hazes are inappropriate.', 'Aroma/Flavor: Comparable to a New World Cider. Cider character must be distinctive. Very dry to sweet, although often dry.', 'Lighter than other ciders, because higher alcohol is derived from addition of sugar rather than juice. Carbonation may range from still to champagne-like.', '[US] West County Blueberry-Apple Wine (MA), Bellwether Cherry Street (NY), Uncle John’s Fruit Farm Winery Apple Cherry, Apple Blueberry, and Apricot Apple Hard Cider (MI)'),
       ('66389652-8c53-50e8-bfa7-139d6188078b', '2410e71d-1e8c-58ee-bf93-854589af097a', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C2D', 'Ice Cider', 'Source heading: C2D. Ice Cider

This is a cider style in which the juice is concentrated before fermentation either by freezing fruit before pressing or freezing juice and removing water. Fermentation stops or is arrested before reaching dryness. The character differs from Applewine in that the ice cider process increases not only sugar (hence alcohol) but acidity and all fruit flavor components proportionately. No additives are permitted in this style; in particular, sweeteners may not be used to increase gravity. This style originated in Quebec in the 1990s.

Varieties: Usually North American classic table fruit such as McIntosh or Cortland.

Entry Instructions: Entrants MUST specify starting gravity, final gravity or residual sugar, and alcohol level. Entrants MUST specify carbonation level (3 levels).

Vital Statistics: • OG: 1.130 - 1.180 • FG: 1.060 - 1.085 • ABV: 7.0 - 13.0%', 1130.000, 1180.000, 1060.000, 1085.000, 7.0, 13.0, NULL, 'Brilliant. Color is deeper than a standard cider, gold to amber.', 'Aroma/Flavor: Fruity, smooth, sweet-tart. Acidity must be enough to prevent it being cloying.', 'Full body. May be tannic (astringent and/or bitter) but this should be slight, to moderate at most.', '[US] various from Eden Ice Cider Company and Champlain Orchards. [Canada] Domaine Pinnacle, Les Vergers de la Colline, and Cidrerie St-Nicolas (Quebec).'),
       ('f36ff381-560b-569c-a7fa-e44ac5190d0d', '2410e71d-1e8c-58ee-bf93-854589af097a', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C2E', 'Cider with Herbs/Spices', 'Source heading: C2E. Cider with Herbs/Spices

This is a cider with any combination of “botanicals” added. Hopped ciders are included in this category. Other examples are ciders with “apple pie” spices (cinnamon, nutmeg, allspice), ginger, lemon grass, herbal tea blends, etc.

Overall Impression: Like a white wine with complex flavors. The apple character must marry with the botanicals and give a balanced result.

Entry Instructions: Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (5 categories). Entrants MUST specify all botanicals added. If hops are used, entrant must specify variety/varieties used.

Vital Statistics: • OG: 1.045 - 1.070 • FG: 0.995 - 1.010 • ABV: 5.0 - 9.0%', 1045.000, 1070.000, 995.000, 1010.000, 5.0, 9.0, NULL, 'Clear to brilliant. Color appropriate to added botanicals.', 'Aroma/Flavor: The cider character must be present and must fit with the botanicals. As with a fruit cider, it is a fault if the botanicals dominate; a judge might ask, Would this be different if neutral spirits replaced the cider? Oxidation of either the base cider or the additions is a fault.', 'Average or more. Cider may be tannic from effect of botanicals but must not be bitter from over-extraction.', '[US] Colorado Cider Grasshop-ah (CO), Wandering Aengus Anthem Hops (OR).');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, aroma, look, flavor, mouthfeel, examples)
VALUES ('8664800e-f153-509d-8709-07b6496f23de', '2410e71d-1e8c-58ee-bf93-854589af097a', '5f56fb24-86b1-5c97-a6af-515c5b257088', 'C2F', 'Specialty Cider/Perry', 'Source heading: C2F. Specialty Cider/Perry

This is an open-ended category for cider or perry with other ingredients such that it does not fit any of the categories above. This includes the use of other sweeteners. A cider with added honey may be entered here if the cider character remains dominant; otherwise it should be entered as mead in the cyser sub-category. Examples also include wood-fermented or aged ciders in which the wood/barrel character is a significant part of the overall flavor profile.

Entry Instructions: Entrants MUST specify all ingredients. Entrants MUST specify carbonation level (3 levels). Entrants MUST specify sweetness (5 categories).

Vital Statistics: • OG: 1.045 - 1.100 • FG: 0.995 - 1.020 • ABV: 5.0 - 12.0%', 1045.000, 1100.000, 995.000, 1020.000, 5.0, 12.0, NULL, 'Clear to brilliant. Color should be that of a standard cider unless other ingredients are expected to contribute color.', 'Aroma/Flavor: The cider character must always be present, and must fit with added ingredients. If a spirit barrel was used, the character of the spirit (rum, whiskey, etc.) must be no more than just recognizable; it must not be a substantial element of the flavor.', 'Average body, may show tannic (astringent) or heavy body as determined by other ingredients.', '[US] Finn River Fire Barrel (WA)');

INSERT INTO style_guideline_versions (id, guideline_id, label) VALUES
    ('1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'e9c33f26-cc6b-5d97-af96-4861f0755e75', '2025');

INSERT INTO style_categories (id, version_id, category_number, name) VALUES
    ('5411f595-eeca-5d16-a49c-1b0d934edc6b', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 1, 'TRADITIONAL CIDER'),
    ('aa10b827-24ab-54e3-b698-147eab1386f4', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 2, 'STRONG CIDER'),
    ('bfef0495-2d74-546b-a55e-f2138f74cfb8', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 3, 'SPECIALTY CIDER'),
    ('6a883396-a3be-5dc0-bb82-6532b7081862', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 4, 'PERRY');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, aroma, look, flavor, mouthfeel, examples)
VALUES ('ad8a9357-616b-5d76-9b52-04fb5b82c058', '5411f595-eeca-5d16-a49c-1b0d934edc6b', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C1A', 'Common Cider', 'Source heading: C1A. Common Cider

A Common Cider is made primarily from culinary (table) apples. Compared to most other styles in this category, these ciders are generally lower in tannin and higher in acidity.

Overall Impression: A refreshing drink with the fruity and floral aroma of apples, and a bright, juicy acidity. Fresh, with a clean fermentation, but possibly showing a slight yeast character.

Comments: A refreshing drink of some substance – neither bland nor watery. Sweet ciders must not be cloying. Dry ciders must not be too austere (subtle, muted, tight fruit flavor with high acidity). Sometimes called New World Cider or Modern Cider. The name common implies lack of rarity, not lack of quality or class. Common cider may use heirloom apple varieties, if they do not have appreciable tannin levels, significant non- fruity character, or unusual intensity – ciders with these qualities are best entered in other Traditional Cider styles.

Varieties: Common (e.g., Winesap, McIntosh, Golden Delicious, Braeburn, Jonathan), multi-use (e.g., Northern Spy, some Russets, Baldwin), any suitable wildings

Entry Instructions: Entrants MUST specify both carbonation and sweetness levels. Entrants MAY specify apple varieties, particularly if those varieties introduce unusual characteristics.

Vital Statistics: • OG: 1.045 - 1.065 • FG: 0.995 - 1.020 • ABV: 4.5 - 8.0%', 1045.000, 1065.000, 995.000, 1020.000, 4.5, 8.0, NULL, 'Slightly cloudy to brilliant. Color ranges from very pale straw to medium gold. Red-fleshed apple varieties can produce ciders with a blush hue.', 'Aroma/Flavor: Apple character noticeable, either as the flavor of the fruit or as a fruity-floral aroma. Sweet or low-alcohol ciders may have noticeable apple aroma and flavor. Dry ciders will be more neutral-flavored and wine-like with some apple- derived esters and floral notes. Apple-derived esters are not necessarily apple-like; other fruit notes are possible (similar to what occurs when grapes are fermented into wine). Sweetness and acidity should combine to give a refreshing character. Medium to high acidity adds a refreshing quality, but must not be harsh or biting. Restrained tannin may contribute to an increased perception of dryness in the finish. Generally clean fermentation without the rustic or MLF notes of some other regional ciders. Light yeast character acceptable.', 'Medium-light to medium body. Light tannin can provide a slight to medium-low astringency, but little bitterness. Any level of carbonation.', 'Æppeltreow Barn Swallow Cider, Bellwether Liberty Spy, Doc’s Hard Apple Cider, Seattle Cider Dry, Tandem Ciders Smackintosh, 2 Towns BrightCider, Uncle John’s Apple Hard Cider'),
       ('8982b3aa-db1a-57b6-bf0d-0fdf4a1c1a9d', '5411f595-eeca-5d16-a49c-1b0d934edc6b', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C1B', 'Heirloom Cider', 'Source heading: C1B. Heirloom Cider

Heirloom Cider is a broadly-defined style that often uses at least some cider apples to create a product having more tannin than Common Cider. It is usually made outside the regions associated with English, French, and Spanish Cider styles, and lacks the distinguishing MLF or rustic characteristics of those styles. It is a type of ‘craft’ cider produced in North America, eastern England, and elsewhere in the world.

Overall Impression: Combining the apple character and acidity of a Common Cider with the tannin of an English or French Cider, while retaining a clean fermentation profile.

Comments: Probably most similar to English Cider, but without any MLF phenols or barnyard character, and having a higher acid balance. Sometimes called Heritage Cider or Traditional Cider. The name heirloom implies the use of older, not-widely-grown cider apple varieties, not that there is some added prestige, especially relative to Common Cider.

Varieties: Multi-use varieties from Common Cider and many of the same bittersweet and bittersharp varieties used in English or French Ciders, or other heirloom or cider varieties, crabapples, hybrids, tannic wildings

Entry Instructions: Entrants MUST specify both carbonation and sweetness levels. Entrants MAY specify varieties of apples used; if specified, a varietal character will be expected.

Vital Statistics: • OG: 1.050 - 1.080 • FG: 0.995 - 1.020 • ABV: 6.0 - 9.0%', 1050.000, 1080.000, 995.000, 1020.000, 6.0, 9.0, NULL, 'Slightly cloudy to brilliant. Color ranges from straw to deep gold. Red-fleshed apple varieties can produce ciders with a blush hue.', 'Aroma/Flavor: The intensity of apple character, esters, and sweetness typically varies with the sweetness level. Heirloom variety cider apples may bring their own unique, often rustic, qualities. Acidity can be moderate to high. Tannins can be medium-low to medium-high. Tannins may add to the impression of dryness in the finish, while contributing flavors that are reminiscent of wood, leather, or apple skins. Acidity and tannin together balance the sweetness and provide structure to the cider; they are both typically present, and do not have to be at equal levels. Has a clean fermentation profile without MLF- derived phenol or barnyard character. Mousiness is a serious fault. Light yeast character acceptable.', 'Medium to full body, depending on tannin level. Any astringency and bitterness from tannin should be no more than moderate. Any level of carbonation.', 'Eve’s Cidery Autumn’s Gold, Farnum Hill Extra Dry, Redbyrd Orchard Cloudsplitter, Sea Cider Flagship, Snowdrift Cliffbreaks Blend, Tandem Ciders Crabster, West County Cider Redfield'),
       ('7878a581-277a-561b-a1e3-63d02e13923a', '5411f595-eeca-5d16-a49c-1b0d934edc6b', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C1C', 'English Cider', 'Source heading: C1C. English Cider

English Cider is a regional product originating in the West Country, a group of counties in the southwest of England. Made from bittersweet and bittersharp apples, it is higher in tannin and lower in acidity than Common Cider. It may optionally have a phenolic-smoky character from intentional MLF. Not all cider from England fits this category; some are in the Heirloom Cider style.

Overall Impression: Full-bodied and often seeming quite dry with a long finish from high tannin content. The fruit expression may seem subtle due to a lower estery apple character than most styles, but the fruit-derived flavor profile can be complex but non-fruity. Can optionally have a phenolic, smoky, or light barnyard MLF complexity.

Comments: Sweeter examples exist, but dry is most traditional, particularly when considering the drying contributions of tannin.

Varieties: Kingston Black, Stoke Red, Dabinett, Porter’s Perfection, Nehou, Yarlington Mill, Major, various Jerseys

Entry Instructions: Entrants MUST specify carbonation level. Entrants MUST specify sweetness, restricted to dry through semi-sweet. Entrants MAY specify varieties of apples used; if specified, a varietal character will be expected.

Vital Statistics: • OG: 1.050 - 1.075 • FG: 0.995 - 1.015 • ABV: 6.0 - 9.0%', 1050.000, 1075.000, 995.000, 1015.000, 6.0, 9.0, NULL, 'Barely cloudy to brilliant. Medium yellow to amber color.', 'Aroma/Flavor: The intensity of apple character tends to be subtle, but not absent. Esters and tannins can suggest apples without being overtly apple-flavored. This style often uses fruit giving significantly spicy, earthy, non-fruity flavors that are much different than those from common table apples. Acidity tends to be lower (especially if MLF has been conducted), with tannin providing much of the structure. Tannins can be moderate to high, and can add flavors reminiscent of leather, wood, dried leaves, or apple skins. MLF may add a desirable phenolic or barnyard character, with spicy, smoky, phenolic, leathery, or horsey qualities. These flavor notes are positive but are not required. If present, they must not dominate; in particular, the phenolic and farmyard notes should not be heavy. A strong farmyard character without spicy, smoky, or phenolic notes suggests a Brett contamination, which is a fault. Mousiness is a serious fault.', 'Full body. Moderate to high tannin, perceived as astringency with some bitterness. Any carbonation level, although traditional cask versions tend to be still to moderate. Should not gush or foam.', 'Aspall Imperial Cyder, Burrow Hill Cider Bus, Farnum Hill Farmhouse, Henney’s Vintage Cider, Hogan’s Dry Cider (UK), Montana CiderWorks North Fork Traditional, Oliver’s Traditional Dry, Sea Cider Wild English'),
       ('09ae256b-0271-5f6f-8088-4e41e1e33085', '5411f595-eeca-5d16-a49c-1b0d934edc6b', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C1D', 'French Cider', 'Source heading: C1D. French Cider

French Cider is a regional product originating in the northwest of France, predominantly Normandy and Brittany. Made using bittersweet and bittersharp apples, it can have a higher tannin level, but it is often made sweeter to balance. The French also use MLF as do the English, but the character is often lower. Salts may be adjusted and nutrients may be deprived to arrest fermentation.

Overall Impression: Medium to sweet, full-bodied, rich. Somewhat fruity. May have a background level of phenolic, smoky, or farmyard character.

Comments: Typically made sweet to balance the tannin levels from the traditional apple varieties. The French technique of défécation (keeving in English) can be used to slow fermentation by depriving nutrients. Some may approximate this by back- sweetening with juice. Commercial examples are frequently carbonated in the bottle. The French expect a subtler MLF character than do the English. Known as Cidre in French, and often sold by sweetness level.

Varieties: Nehou, Muscadet de Dieppe, Reine des Pommes, Michelin

Entry Instructions: Entrants MUST specify carbonation level. Entrants MUST specify sweetness, restricted to medium through sweet. Entrants MAY specify varieties of apples used; if specified, a varietal character will be expected.

Vital Statistics: • OG: 1.045 - 1.065 • FG: 1.005 - 1.020 • ABV: 3.0 - 6.0%', 1045.000, 1065.000, 1005.000, 1020.000, 3.0, 6.0, NULL, 'Clear to brilliant. Medium yellow to amber color. Color may be deeper than other traditional styles. Higher carbonation levels may create a brief foam stand similar to soda.', 'Aroma/Flavor: Fruity, often fairly sweet with a full, rich flavor. The sweetness and tannin combine to give a palate fullness that often delivers considerable apple flavor. Tannins can dry the finish slightly. MLF notes of spicy-smoky, phenolic, lightly funky, and farmyard are common but not required (just as with English Cider), but must not be pronounced if present.', 'Medium to full body, mouth-filling. Moderate tannin, perceived mainly as palate fullness and astringency rather than bitterness. Carbonation moderate to champagne-like, but at higher levels it must not gush or foam.', 'Bellot Vintage Cider, Domaine Dupont Cidre Bouché, Écusson Cidre Bio Doux, Eric Bordelet Sidre Tendre, Etienne Dupoint Brut, Maison Hérout Cuvée Tradition'),
       ('d0f6b980-1553-5a04-8d35-79bb6e47f307', '5411f595-eeca-5d16-a49c-1b0d934edc6b', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C1E', 'Spanish Cider', 'Source heading: C1E. Spanish Cider

Spanish Cider is a regional product originating in the north of Spain, predominantly in Asturias, Cantabria, and Basque regions. Produced from sharp and bittersharp apples using a natural co-fermentation of yeast and bacteria. Often exhibits a wild note, with elevated volatile acidity (ethyl acetate or acetic acid) that traditionally is liberated using an exaggerated pour known as Escanciar.

Overall Impression: Dry and fresh, with a bright acidity that may contain light to moderate acetic and wild notes. Rustic and earthy impression, traditionally unfiltered.

Comments: Each Spanish cider-producing region has its own traditions and products, but these are combined within this broad style. Basque cider is more earthy, leathery, and woody, with more bitterness and a stronger sourness compared to the milder, floral and fruity Asturias cider. Traditionally slow- fermented in chestnut vessels with wild and acetic notes coming from the natural process. Typically enjoyed young. Traditional ciders are called Sidra Natural, and only have residual carbonation from fermentation. Sparkling sidras are a modern product using secondary refermentation in the bottle. Known as Sidra in Spanish and Sagardoa in Basque. Ciders that are simply infected or vinegary should not be entered in this style. If volatile acidity is noted, judges may attempt to liberate it by pouring the cider between tasting glasses or by using a Spanish Cider or wine aerator. Do not attempt theatrical pours during competitions.

Varieties: Regona, Raxao, Limón Montés, Verdialona, De la Riega, San Juan, Errezil, Gezamin, Moko

Entry Instructions: Entrants MUST specify carbonation level. Entrants MUST specify sweetness, restricted to dry through medium. Entrants MAY specify varieties of apples used; if specified, a varietal character will be expected.

Vital Statistics: • OG: 1.040 - 1.055 • FG: 0.995 - 1.010 • ABV: 5.0 - 6.5%', 1040.000, 1055.000, 995.000, 1010.000, 5.0, 6.5, NULL, 'Clear to cloudy, but most often cloudy. Straw to deep gold in color. A head may appear after the pour, but is not persistent. Traditional products are unfiltered and virtually flat after the carbonation is liberated during the pour.', 'Aroma/Flavor: Aromatic, with pome fruit and floral notes. Often has a light wild, barnyard, or funky quality, but this should not be strong or dominating in the balance. May have a light leather, spice, or smoke quality. Tangy, sharp, tart flavor often with citrus (lemon or grapefruit) accents. Light to moderate acetic character and tannin acceptable, but should not be overtly vinegary. Dry palate and finish are typical. Herbal and hay notes are acceptable. Excessively funky, vinegary, or cheesy flavors are faults.', 'Medium body. Traditional products have natural carbonation from fermentation but this is liberated during the pour to result in a nearly still drinking experience. However, modern bottled products can be up to sparkling. Little to no astringency or bitterness, except in Basque versions.', 'Barrika Basque Country Cider, El Gaitero Sidra, Fanjul Sidra Natural Llagar de Fozana, Gurutzeta Sagardo Sidra Natural, Kupela Natural Basque Cider, Mayador Sidra Natural M. Busto, Trabanco Sidra Natural, Zapiain Sidra Natural'),
       ('38519a90-8f19-5bee-a4ec-c7c997c9078e', 'aa10b827-24ab-54e3-b698-147eab1386f4', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C2A', 'New England Cider', 'Source heading: C2A. New England Cider

This cider is made using traditional New England apples with relatively high acidity, and adjuncts to raise alcohol levels and contribute additional flavor notes. New England is a multi-state region in the northeast United States, east of New York state.

Overall Impression: Substantial body and character. Typically is relatively dry, but can be somewhat sweet if in balance and not containing hot alcohol. Sometimes has a barrel character. Often has flavors from adjuncts, especially raisins.

Comments: Adjuncts may include any of white sugar, brown sugar, molasses, maple syrup, or small amounts of honey. Raisins are common. These adjuncts are intended to raise the OG well above what could be achieved by apples alone. Sometimes barrel-aged, which can add an oak character similar to a barrel- aged wine. If the barrel previously held spirits, some of their flavor notes (e.g., whisky, rum) may be present, but must be subtle and balanced. New England Cider is a traditional style; do not interpret it to mean any cider from New England. It also has nothing to do with New England (Hazy) IPA.

Varieties: Traditional New England apples, such as Northern Spy, Roxbury Russet, Golden Russet, Baldwin

Entry Instructions: Entrants MUST specify if the cider was barrel-fermented or -aged. Entrants MUST specify both carbonation and sweetness levels.

Vital Statistics: • OG: 1.060 - 1.100 • FG: 0.995 - 1.020 • ABV: 7.0 - 13.0%', 1060.000, 1100.000, 995.000, 1020.000, 7.0, 13.0, NULL, 'Clear to brilliant. Yellow to amber color. Darker colors allowable with declared ingredients and barrel aging.', 'Aroma/Flavor: A flavorful cider with robust apple character, strong but neutral alcohol, and derivative flavors from adjuncts and sugar additives. Traditionally dry, but sweetness can be present to balance stronger flavors. If sugary adjuncts have a flavor or aroma, those should be balanced with the apple flavor and not dominate. A raisin-like flavor is common. Any barrel or wood character should be restrained, not dominant. Tannins can add to the dryness of the finish. Acid levels are moderate to high, and should be in balance with other flavors. Alcohol should not be hot or harsh. There are many possible flavors present; the best examples show an integration and harmonization between components.', 'Moderate to full body. Alcohol warmth typical, but should not have a hot character. Medium-low to moderate tannins, which can be higher if barrel-aged. Variable carbonation.', 'Blackbird Cider Works New England Style, Doc’s New England Small Batch Cider, Dressler Estate Outpost, Gypsy Circus New England Pantomime, Tandem Ciders Scrumpy Little Woody'),
       ('f139034b-f2b9-59c5-a55e-88233971e7c5', 'aa10b827-24ab-54e3-b698-147eab1386f4', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C2B', 'Applewine', 'Source heading: C2B. Applewine

A cider fermented with added neutral sugar that increases the starting gravity, and thus the resulting alcohol, to levels well above those typical for Common Cider. The amount of added sugar is greater than what could be used in other styles to compensate for low gravity. Uses no fruit other than apples, and uses only sugar to increase the starting gravity.

Overall Impression: Typically presents like a dry white wine, with fruity and floral notes. Balanced, with low astringency and bitterness. Alcohol is typically noticeable.

Comments: Differs from a New England Cider by using flavorless adjuncts. Sugar is added for chaptalization, or increasing the gravity of the juice in order to create more alcohol; it is not intended to increase residual sweetness. Does not contain grapes or fruit other than apples. Not related to Apfelwein, which is a German word for cider. Fortified or distilled products should not be entered in this style. Some commercial examples may be labeled as applewine based on ABV levels and local laws; when seeking examples, pay attention to the profile, not the labeling.

Varieties: Same as Common Cider

Entry Instructions: Entrants MUST specify both carbonation and sweetness levels.

Vital Statistics: • OG: 1.070 - 1.100 • FG: 0.995 - 1.020 • ABV: 9.0 - 12.0%', 1070.000, 1100.000, 995.000, 1020.000, 9.0, 12.0, NULL, 'Clear to brilliant. Straw to medium-gold. Cloudiness or hazes are inappropriate.', 'Aroma/Flavor: Comparable to a Common Cider in apple character, fruity and floral. Cider character must be distinctive. Very dry to sweet, although often dry. Dry versions can be fairly neutral. Light to moderate yeast character acceptable. Alcohol usually noticeable but should not be harsh, hot, or burning. Acidity typically medium to high. Tannins low to none. The combination of acidity, alcohol, and dryness must not make the finish too hard and tight.', 'Dry versions may seem lighter in body than other ciders, because higher alcohol levels are derived from sugar additions rather than juice. Carbonation may range from still to Champagne-like. Typically has a light alcohol warmth.', 'Æppeltreow Autumn Glory Apple Wine, McClure’s Sweet Apple Wine, 1911 Established Empire Dry Applewine'),
       ('ba9baf21-6cb3-5f4c-a61e-cb84a18d27ba', 'aa10b827-24ab-54e3-b698-147eab1386f4', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C2C', 'Ice Cider', 'Source heading: C2C. Ice Cider

A cider fermented from juice concentrated either by freezing fruit before pressing or by freezing juice to remove water. Fermentation stops or is arrested before reaching dryness.

Comments: The character differs from Applewine in that the ice cider process increases not only sugar (and hence, potential alcohol) but also acidity and all fruit flavor components proportionately. Differs from Fire Cider in that it lacks deeply caramelized flavors, but has a higher acidity to balance the sweetness. No additives are permitted in this style; in particular, sweeteners may not be used to increase gravity. This style originated in Quebec in the 1990s.

Varieties: Usually North American classic table fruit such as McIntosh or Cortland.

Entry Instructions: Entrants MUST specify starting gravity, final gravity or residual sugar, and alcohol level. Entrants MUST specify carbonation level.

Vital Statistics: • OG: 1.130 - 1.180 • FG: 1.050 - 1.085 • ABV: 7.0 - 13.0%', 1130.000, 1180.000, 1050.000, 1085.000, 7.0, 13.0, NULL, 'Brilliant. Color is deeper than a standard cider, in the range of gold to amber. Aged examples may show darker shades of color.', 'Aroma/Flavor: Fruity, with a depth and complexity of apple flavor. Smooth, rich, sweet, and dessert wine-like but with a balancing acidity, like in a Sauternes or other high-quality dessert wine. Acidity must be high enough to prevent it from being cloying. Has a bright character when fresh. Age can bring a deeper complexity with a darker fruit and sugar character, but this should not seem strongly caramelized. Noticeable volatile acidity, typically perceived as acetone, is a fault.', 'Full body. May be tannic (astringent or bitter) but this is generally slight to moderate, although higher balanced levels are allowable. Can be warming but should not be hot.', 'Champlain Orchards Honeycrisp Ice Cider, Cidrerie St-Nicolas Glace Du Verger Iced Orchard Cider, Domaine Pinnacle Cidre de Glace, Eden Heirloom Blend Ice Cider, Eve’s Cider Essence, Les Vergers de la Colline Le Glacé, Windfall Orchard Ice Cider'),
       ('a67193d1-7d19-540e-82b1-c44b01b985cf', 'aa10b827-24ab-54e3-b698-147eab1386f4', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C2D', 'Fire Cider', 'Source heading: C2D. Fire Cider

A Canadian cider style (cidre de feu) using classic North American table fruit varietals, and fermented from boiled, concentrated juice. Fermentation may be intentionally arrested or stopped while a substantial amount of residual sugar is present. No additives are permitted; in particular, sweeteners may not be used to increase gravity. Commercial versions may be aged for up to five years prior to release.

Overall Impression: A dark gold to brown cider with a very sweet, caramelized, maple sugar-like impression. Well-aged versions often exhibit a dark fruit or sherry-like character.

Comments: Caramelization is desirable, but scorched or burnt flavors are a fault. Differs from Ice Cider in that it should have a character from caramelization, and the acidity is generally lower in the balance.

Varieties: Classic North American table fruit such as McIntosh, Cortland, or Spartan

Entry Instructions: Entrants MUST specify starting gravity, final gravity or residual sugar, and alcohol level. Entrants MUST specify carbonation level.

Vital Statistics: • OG: 1.130 - 1.180 • FG: 1.040 - 1.075 • ABV: 9.0 - 16.0%', 1130.000, 1180.000, 1040.000, 1075.000, 9.0, 16.0, NULL, 'Clear to brilliant. Color is much deeper than a Common Cider or Ice Cider, ranging from deep gold to brown.', 'Aroma/Flavor: Deep, sweet aroma of caramelized sugars that can have a character like maple syrup or brown sugar, with hints of caramel, dried apricots, baked apples, or butterscotch. Aged versions may have elements of dark fruits and often exhibit a sherry-like character. A very light smoke-like character, if present, is not a fault. Acidity and tannins are typically restrained in the balance. High to very high sweetness, yet not cloying. Up to moderate alcohol may be present, but must be well-integrated.', 'Full body, sometimes with a thick, chewy viscosity. Some examples can have moderate tannin levels, but not to the point where they seem overly astringent or harsh. Carbonation typically still to moderate. Alcohol warmth may be perceived at a low to moderately-low level, sometimes less obvious than the strength would otherwise indicate. Well-aged examples can exhibit a characteristic smoothness.', 'Cideri Milton Cidre de Feu, Domain Labranche Fire Cider, Lacroix Feu Sacré, Petit et Fils Le Jaseux, Union Libre Fire Cider'),
       ('e07ee4eb-a3bb-5265-944a-748aa06daaaf', 'bfef0495-2d74-546b-a55e-f2138f74cfb8', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C3A', 'Fruit Cider', 'Source heading: C3A. Fruit Cider

A cider with additional non-apple fruit or fruit juices added. This is the correct style to enter a beverage fermented from a combination of apple and pear juice.

Overall Impression: A pleasant integration of cider and added fruit. The apple character and the added fruit must be noticeable, balanced, and complementary. If a base style is declared, should show some evidence of that style. If no base style is declared, assume to be a Common Cider.

Comments: Typically made from at least 75% apple juice, but this value does not need to be declared. The final product must retain a cider character from the apples. The description of the cider is critical information for judges, and should be sufficient for them to understand the concept. If special ingredients are declared, they should be perceived (exception: potential allergens do not need to be perceivable, but must be declared).

Varieties: Any, depending on base cider

Entry Instructions: Entrants MUST specify both carbonation and sweetness levels. Entrants MUST specify all fruit or fruit juice added. Entrants MAY specify a base cider style. Entrants MAY specify the color of added fruit.

Vital Statistics: • OG: 1.045 - 1.070 • FG: 0.995 - 1.010 • ABV: 5.0 - 9.0%', 1045.000, 1070.000, 995.000, 1010.000, 5.0, 9.0, NULL, 'Clear to brilliant, as appropriate for the base style. Color appropriate to added fruit, but should not show brownish or dull oxidation characteristics (for example, red berries should give red-to-purple color, not orange). Fruit varieties can come in a range of colors often broader than those traditionally associated with the declared fruit.', 'Aroma/Flavor: The cider character must be present and must meld well with the other declared fruits. The fruit character can seem like fresh fruit or somewhat jam-like, but should always have a fermented quality. It is a fault if the added fruit completely dominates the cider, the fruit seems like raw unfermented juice, or the cider otherwise tastes artificial. Oxidation of the base cider or of the fruit is a fault, but the cider can have a fresh or aged character.', 'Reflecting base style. Some ingredients may contribute additional acidity or tannins.', 'Apple Valley Black Currant, Bauman’s Cider Loganberry, Tandem Ciders Strawberry Jam, Tieton Cranberry, Uncle John’s Apple Cherry Hard Cider, Vander Mill Bluish Gold');

INSERT INTO beer_styles (id, category_id, version_id, style_code, name, notes, og_min, og_max, fg_min, fg_max, abv_min, abv_max, aroma, look, flavor, mouthfeel, examples)
VALUES ('27f63999-ce67-5616-bfd5-e040284bdb8c', 'bfef0495-2d74-546b-a55e-f2138f74cfb8', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C3B', 'Spiced Cider', 'Source heading: C3B. Spiced Cider

A cider with any combination of “botanicals” added. Hopped ciders are allowable in this category, in addition to ciders with the spices, herbs, and vegetables referenced in the Specialty Cider preamble.

Overall Impression: A pleasant integration of cider and added spices. The apple character must combine with the botanicals to give a balanced result. If a base style is declared, should show some evidence of that style.

Comments: The final product must retain a cider character from the apples. Hopped ciders typically display a fresh ‘dry hop’ character, not bitterness, from the hops. The description of the cider is critical information for judges, and should be sufficient for them to understand the concept. If special ingredients are declared, they should be perceived (exception: potential allergens do not need to be perceivable, but must be declared).

Varieties: Any, depending on base cider

Entry Instructions: Entrants MUST specify both carbonation and sweetness levels. Entrants MUST specify all spices added. If hops are used, entrant MUST specify the varieties. Entrants MAY specify a base cider style.

Vital Statistics: • OG: 1.045 - 1.070 • FG: 0.995 - 1.010 • ABV: 5.0 - 9.0%', 1045.000, 1070.000, 995.000, 1010.000, 5.0, 9.0, NULL, 'Clear to brilliant, as appropriate for the base style. Color appropriate to the added botanicals and base style.', 'Aroma/Flavor: The apple character and added botanicals must both be noticeable and complementary. As with a fruit cider, it is a fault if the botanicals dominate or seem artificial. Likewise, harsh or raw spice flavors are undesirable. Hops, if used, should have a fresh, green character, not a grassy, vegetal quality. Note that some botanicals are stronger than others. Oxidation of either the special ingredients or the base cider is a fault.', 'Reflecting base style. Cider may be tannic or astringent from the effect of added botanicals but must not be bitter from over-extraction. Some ingredients may contribute tannins, bitterness, sourness, or other effects.', 'Æppeltreow Sparrow Spiced Cider, Finnriver Dry Hopped Cider, Left Foot Charley Cinnamon Girl, Montana CiderWorks Hopped Up, Oliver’s At the Hop, Seattle Cider Basil Mint, Uncle John’s Atomic Apple'),
       ('d4606475-3d5c-5e58-a3b1-6bc362ba5f96', 'bfef0495-2d74-546b-a55e-f2138f74cfb8', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C3C', 'Experimental Cider', 'Source heading: C3C. Experimental Cider

This is an open-ended, catch-all category for cider with other ingredients or processes that do not fit any of the previous cider styles in categories C1 through C3. It also may be used for any other type of historical or regional traditional cider not already described. If the cider fits a previous style description, then it is not an Experimental Cider.

Comments: Some examples fitting this category include: • Cider with added honey (unless used in New England Cider, or if honey is dominant in the balance, which should be entered as a M2A Cyser under the Mead Guidelines) • Cider with other sweeteners • Ciders with both spices and other (non-apple) fruit • Cider/beer hybrids (graff/graf, snakebite) • Cider with a wood or barrel character that is a significant part of the flavor profile • Cider that otherwise meets existing guideline definitions, except that it is noticeably outside listed style parameters (e.g., strength, sweetness, carbonation) • Regional, traditional, or historical styles not in the guidelines. Regardless of experimental nature, the resulting beverage must be recognizable as a cider. The description of the cider is critical information for judges, and should be sufficient to allow them to understand the concept. If special ingredients are declared, they should be perceived (exception: potential allergens do not need to be perceivable, but must be declared). Experimental cider may exceed the typical Vital Statistics ranges for declared base styles, especially when based on concentrated styles (C2C or C2D).

Varieties: Any, depending on base cider

Entry Instructions: Entrants MUST specify the ingredients or processes that make the entry an experimental cider. Entrants MUST specify both carbonation and sweetness levels. Entrants MAY specify a base style, or provide a more detailed description of the concept.

Vital Statistics: • OG: 1.045 - 1.100 • FG: 0.995 - 1.020 • ABV: 5.0 - 12.0%', 1045.000, 1100.000, 995.000, 1020.000, 5.0, 12.0, NULL, 'Clear to brilliant, as appropriate for the base style. Color should be that of a standard cider unless other ingredients or processes are expected to contribute color.', 'Aroma/Flavor: The cider character must always be present, and must fit with added ingredients or process effects. If a spirit barrel was used, the character of the spirit (rum, whiskey, etc.) may range from subtle (barely recognizable) to balanced and complementary (short of dominating and overwhelming the cider character). Overall balance and drinkability are the critical success factors for this style. The resulting cider should contain recognizable experimental components, and be pleasant to drink.', 'Reflects the base style, but may also show tannic, astringent, bitter, heavy body, or other characteristics as determined by declared ingredients or processes.', 'Cidergeist Beezy, Domaine Dupoint Cidre Reserve, Finnriver Fire Barrel, Snowdrift Cornice, Tandem Ciders Bee’s Dream, Uncle John’s Blossom Blend, Uncle John’s Sidra de Tepache'),
       ('c10c3642-bcc8-51cb-93ce-12fbc2bd0ee1', '6a883396-a3be-5dc0-bb82-6532b7081862', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C4A', 'Common Perry', 'Source heading: C4A. Common Perry

Common Perry is made from culinary (table) pears.

Overall Impression: Mildly fruity, fuller-bodied. Usually semi-dry to semi-sweet. Still to pétillant, typically. Only very slight acetification is acceptable.

Comments: Compared to Heirloom Perry, Common Perry has less tannin, more of a table fruit character, and can have more acidity. Some table pears contain significant amounts of sorbitol, which may give a dry perry an impression of sweetness. The perception of sorbitol as sweet is highly variable from one person to the next. Hence, entrants should specify sweetness according to actual residual sugar amount, and judges must be aware that they might perceive more sweetness than how the perry was entered. Back-sweetening with raw pear juice to achieve a recognizable flavor profile can be found in commercial examples, but this is not necessarily authentic or expected in perry from areas with a long, continuous tradition. The name common implies lack of rarity, not lack of quality or class. Sometimes called New World Perry or Modern Perry.

Varieties: Bartlett, Kiefer, Comice, Conference

Entry Instructions: Entrants MUST specify both carbonation and sweetness levels.

Vital Statistics: • OG: 1.050 - 1.060 • FG: 1.000 - 1.020 • ABV: 5.0 - 8.0%', 1050.000, 1060.000, 1000.000, 1020.000, 5.0, 8.0, NULL, 'Slightly cloudy to clear. Generally quite pale, with a straw to gold color.', 'Aroma/Flavor: There is a fruity pear character, which can be mild but increases in sweeter examples. The pear character reflects flavors expected of fermented table pears, which may not taste strongly like fresh pears. Drier versions tend toward a profile similar to a young white wine. The acidity level should be mild to balanced, not sharp. Tannins can be mild to balanced, but should not add significant bitterness. The balance of acid and tannins is variable, but is generally even to acid-forward. Should not be mousy, ropy, or oily.', 'Relatively full body. Low to moderate tannins apparent as astringency. Still to sparkling carbonation, although most are no more than medium.', 'Æppeltreow Perry, EdenVale Pear Cider, Seattle Cider Perry, Snowdrift Semi-Dry Perry, Twin Pines Hammer Bent Perry, Uncle John’s Perry'),
       ('f6c267ea-d73b-5c89-9e42-2c89ab54a8d4', '6a883396-a3be-5dc0-bb82-6532b7081862', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C4B', 'Heirloom Perry', 'Source heading: C4B. Heirloom Perry

A traditional perry made from “perry pears” grown specifically for that purpose, rather than for eating or cooking. Many of these varieties are nearly inedible due to high tannins; some are also quite hard. Perry pears may contain substantial amounts of sorbitol, a non-fermentable, sweet-tasting sugar alcohol. Hence a perry can exhibit the impression of sweetness, yet be completely dry (no RS).

Overall Impression: Tannic and somewhat fruity, with a fuller body. English examples tend to be drier than French examples, so the sweetness level is variable. English and French examples may be carbonated to higher levels.

Comments: Compared to Common Perry, Heirloom Perry is more tannin-forward, may have some bitterness, and has a more complex pear flavor. Note that a dry perry may give an impression of sweetness due to sorbitol in the pears, and perception of sorbitol as sweet is highly variable from one person to another. Hence entrants should specify sweetness according to actual residual sugar amount, and judges must be aware that they might perceive more sweetness than how the perry was entered. Back-sweetening with raw pear juice to achieve a recognizable flavor profile can be found in some commercial examples, but this is not necessarily authentic or expected in perry from areas with a long, continuous tradition. Sometimes called Traditional Perry or Heritage Perry. The name heirloom implies the use of older, not-widely-grown perry pear varieties, not that there is some added prestige, especially relative to Common Perry.

Varieties: Butt, Gin, Brandy, Barland, Blakeney Red, Thorn, Moorcroft

Entry Instructions: Entrants MUST specify both carbonation and sweetness levels.

Vital Statistics: • OG: 1.050 - 1.070 • FG: 1.000 - 1.020 • ABV: 4.0 - 9.0%', 1050.000, 1070.000, 1000.000, 1020.000, 4.0, 9.0, NULL, 'Slightly cloudy to clear. Generally quite pale, with a straw to gold color. Still to sparkling carbonation, although most are no more than medium.', 'Aroma/Flavor: There is a noticeable fermented pear character, which can be subtle to quite fruity. The pear character can be more complex than a Common Perry, and does not taste strongly of table pears. The impression often tends toward that of a young white wine. A slight tannic bitterness is possible. The acidity level should be balanced, not sharp, as typically more tannin is present than acidity. Sorbitol may contribute to the impression of sweetness. Should not be mousy, ropy, or oily. Perry can sometimes have a very low level of natural acetification, which is unrelated to contamination.', 'Relatively full body. Moderate to high tannin apparent as astringency. Sorbitol can provide a smooth and slick texture. Should not seem syrupy.', 'Æppeltreow Orchard Oriole Perry, Burrow Hill Perry, Christian Drouin Poiré, Dragon’s Head Sparkling Perry, Eric Bordelet Poiré Authentique, EZ Orchards Poire, Hogan’s Classic Perry (UK), Oliver’s Classic Perry'),
       ('9ba57767-c66d-530d-937d-ba934692d175', '6a883396-a3be-5dc0-bb82-6532b7081862', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C4C', 'Ice Perry', 'Source heading: C4C. Ice Perry

A regional style (Poiré de Glace) originating in Quebec in the 2000s, often produced by cideries or domaines where ice cider is made using a similar process. Pear juice is frozen before fermentation to concentrate sugars. Fermentation is often arrested before completion to achieve the desired sweetness level. Sweeteners must not be used to adjust the starting or finishing gravity.

Overall Impression: Full-bodied, bright, and fruity, with a balanced acidity. Sweet, but not cloying. Still to pétillant.

Comments: While originating in Canada, not exclusively a Canadian product. The level of tannin and acidity is noticeably lower than in Ice Cider.

Varieties: Bartlett, Bosc, Flemish Beauty, other table pears

Entry Instructions: Entrants MUST specify starting gravity, final gravity or residual sugar, alcohol level, and carbonation level.

Vital Statistics: • OG: 1.130 - 1.170 • FG: 1.050 - 1.085 • ABV: 9.0 - 12.0%', 1130.000, 1170.000, 1050.000, 1085.000, 9.0, 12.0, NULL, 'Gold to amber color. Clear to crystal clear. Usually still, but light evidence of carbonation is allowed.', 'Aroma/Flavor: Fruity, smooth, sweet-tart. The fruit aroma is clear and bright, often like poached pears, fruit preserves, or candied peaches. The light to moderate fruit flavors can seem like pears that have been cooked, dried, preserved, candied, or caramelized. The soft, rounded finish may have additional notes of honey, nuts, pastries, or tropical fruit. Acidity must be sufficient to prevent it from seeming to be cloying. May be tannic (astringent or bitter) but this should be slight to moderate at most. Should not be mousy, ropy, or oily. Noticeable acetone is a fault. Only very slight acetification is acceptable.', 'Full body. Supple, smooth texture, with a very long, silky finish. Alcohol warmth is light to moderately low, although may not be perceivable due to the sweetness. Most examples are still, but a light carbonation is acceptable.', 'Coteau Rougemont Poiré de Glace, Domaine de la Galotière Poiré de Glace, Domaine de Lavoie Poiré de Glace, Vergers Écologiques Philion Gaia, Domaine des Salamandres Le Classique'),
       ('8433688e-72db-563d-9122-ac178b9300b7', '6a883396-a3be-5dc0-bb82-6532b7081862', '1d40d1cd-d0d7-5142-a52f-88f54e6d1d2a', 'C4D', 'Experimental Perry', 'Source heading: C4D. Experimental Perry

This is an open-ended, catch-all category for perry with other ingredients or for perry using other processes that result in a product not fitting any other C4 styles, such as pear-based versions of C3A and C3B (fruited or spiced perry). It may also be used for any other type of historical or regional traditional perry not already described, or for perry that otherwise meets existing guideline definitions, except that it is noticeably outside listed style parameters (e.g., strength, sweetness, carbonation). If the perry fits a previously defined style, then it is not an Experimental Perry. Products derived from other pome fruit (e.g., quince) including those berry-like fruit in the Amelanchier genus (e.g., juneberry, serviceberry, saskatoon berry) may be entered here in lieu of a separate category, provided the experimental fruit is dominant in the formulation.

Comments: If a mixture of fruit is used, the perry character must remain dominant. Regardless of experimental nature, the resulting beverage must be recognizable as a perry. The description of the perry is critical information for judges, and should be sufficient to allow them to understand the concept. If special ingredients are declared, they should be perceived (exception: potential allergens do not need to be perceivable, but must be declared).

Varieties: Any

Entry Instructions: Entrants MUST specify the ingredients or processes that make the entry an experimental perry. Entrants MUST specify both carbonation and sweetness levels. Entrants MAY specify a base style, or provide a more detailed description of the concept.

Vital Statistics: • OG: 1.045 - 1.100 • FG: 0.995 - 1.020 • ABV: 5.0 - 12.0%', 1045.000, 1100.000, 995.000, 1020.000, 5.0, 12.0, NULL, 'Clear to brilliant. Color should be that of a standard perry unless other declared ingredients or processes contribute color.', 'Aroma/Flavor: The perry character must always be present, and must fit with added ingredients or process effects. If a spirit barrel was used, the character of the spirit (rum, whiskey, etc.) may range from subtle (barely recognizable) to balanced and complementary (short of dominating and overwhelming the perry character). Overall balance and drinkability are the critical success factors for this style. The resulting perry should contain recognizable experimental components, and be pleasant to drink.', 'If a base style has been declared, the body and mouthfeel should be reflective of that style. Declared ingredients or processes may result in additional body, or in increased tannic, astringent, bitter, or other characteristics.', 'Æppeltreow Pear Wine, Sea Cider Ginger Perry, Snow Capped Cider JalaPEARño');
