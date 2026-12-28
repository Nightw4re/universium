---
navigation:
  title: Řízení
  icon: astranavis:travel_drive
  position: 30
---

# Řízení

| U kormidla | Co dělá |
| --- | --- |
| <KeyBind id="key.forward" /> <KeyBind id="key.back" /> | dopředu a dozadu |
| <KeyBind id="key.left" /> <KeyBind id="key.right" /> | zatáčení |
| <KeyBind id="key.jump" /> | stoupání |
| <KeyBind id="key.sprint" /> | klesání |
| <KeyBind id="key.sneak" /> | vstát |
| <KeyBind id="key.astranavis.fire" /> | palba z děl |
| <KeyBind id="key.astranavis.travel" /> | nabíjení cestovního pohonu |

V pohledu třetí osoby (<KeyBind id="key.togglePerspective" />) ukazuje kamera u kormidla celou loď. Velmi velká loď se vejde celá jen s dlouhým dohledem.

Po letící lodi můžeš chodit. Ostatní tvorové jí propadnou.

Když se odpojíš na lodi, vrátíš se na stejné místo, ať je loď kdekoli. Když už loď neexistuje, objevíš se na svém
spawnu.

Obsah truhel a nápisy cestují s lodí. Bloky na palubě za letu fungují: truhly a stroje se
otevírají a dveře, páčky a tlačítka se hýbou. Postele a cedule ne.
Okno stroje ukazuje, co mu dává loď: energie a náboj štítu patří celé lodi. Dosah a karty energetického štítu na
palubě nic nemění; nastavení signálu a redstone ho vypínají jako na zemi.

## Autopilot

U kormidla <KeyBind id="key.astranavis.autopilot" /> přepíná: drž rychlost, směr a výšku, které máš; potom přistaň
pod sebou; potom zase řídíš ty. Stiskem řídicí klávesy převezmeš řízení. Překážky před sebou přelétá.

## Zastavení

U kormidla <KeyBind id="key.astranavis.stop" /> brzdí loď ve všech směrech, dokud nestojí, i ve vesmíru a bez
stabilizátoru. Potřebuje energii a motory; stisk řídicí klávesy brzdění zruší. Aby se loď zastavila sama, když řízení
pustíš, dej na ni [stabilizátor](block-stabiliser.md): s kartou síly ji zastaví hned, bez ní jen pomalu.

## Přivolání lodi

Drž lodní kompas lodi, kterou jsi postavil, a stiskni <KeyBind id="key.astranavis.recall" />. Přiletí k tobě a sedne
si vedle tebe, pokud u jejího kormidla nikdo nesedí a je ve stejné dimenzi. Starší loď se stane tvojí, když u jejího kormidla vezmeš kompas. Potřebuje energii, svislé motory a motor
mířící vpřed. Do toho, co nevidí, může narazit: tunely a jeskyně nejsou pro ni.

## Výfuk, štíty a nastavení

Běžící motory foukají plamen a kouř na opačnou stranu, než tlačí. Štíty se při zásahu ukážou jako koule z teček:
modrá, když jsou plné, přes žlutou po červenou, když dochází. <KeyBind id="key.astranavis.settings" /> otevře
nastavení, kde jde obojí změnit nebo vypnout.

## Lodní kompas

Použij obyčejný kompas na loď. Ručička pak ukazuje na tuhle loď a když ho držíš, vidíš, jak je daleko a o kolik
výš. Měj ho u sebe: je to cesta zpátky k lodi, která uletěla bez tebe.

## Údaje a pohled

U kormidla se vlevo nahoře ukazuje energie (zásoba, výroba a spotřeba za sekundu), výška, rychlost, vytížení
svislých motorů, štíty, vzduch, nabití cestovního pohonu, děla a ztracené díly. Žlutá stojí za pozornost, červená je
závada. <KeyBind id="key.astranavis.hud" /> je skryje.

Ve třetí osobě <KeyBind id="key.astranavis.camera" /> přepíná otáčení pohledu: volný, stále zezadu za lodí, nebo
volný s návratem za loď, když myš chvíli stojí. Volba se pamatuje.

## Rychlost

Na planetě žádná loď neletí rychleji než 50 bloků za sekundu, což je rychleji než elytra s raketami; ve vesmíru lepší motory dovolí víc, viz [Karty vylepšení](upgrades.md). Stoupá a klesá nejvýš 40,
tím rychleji, čím víc síly svislým motorům zbývá; loď, která se sotva unese, dělá asi 5. Motory zrychlují loď nejvýš
o 15 bloků za sekundu každou sekundu. U země loď sama nezpomalí: pusť klávesu včas, nebo to nech na
štítech. Autopilot stoupá a klesá vždy pomalu.

## Náraz

Náraz ve velké rychlosti odlomí bloky na straně, kterou loď narazila. Nejdřív ho berou štíty; měkké přistání neublíží.

Energetický štít z Astra Fabrica nastavený proti mobům nebo hráčům zastaví i loď;
ta přijde jen o rychlost. Štít platí za každý nápor, takže pilot, který tlačí dál, mu vyčerpává napájení.
