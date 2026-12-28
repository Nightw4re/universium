# Moving parts from ordinary blocks

Steps 1 to 10 of the order of work are built, apart from the ship test of step 10: the controller, the drill, picking blocks, and one group shifting into
free space, with a journal for crashes. The movement is animated; how it looks has not been seen in a client. The specification is the owner's, given on 2026-12-26, in their words (Czech); the
plan and the open questions below it are Claude's.

## Specification

### Astra Fabrica: pohyblivé části z obyčejných bloků

Zadání pro Claude Code. Minecraft 26.3, stejně jako ostatní mody Astra pro NeoForge i Fabric. Společnou logiku drž
odděleně od částí závislých na platformě.

Astra Fabrica je samostatný pomocný mod vedle Astra Porta (brány), Astra Navis (lodě) a Astra Mundi (vesmír). Není to
společná knihovna a žádný z nich na něm nesmí povinně záviset. Časem v něm mohou přibýt další užitečné věci, proto drž
pohyblivé části jako oddělený celek.

Než začneš psát větší kus kódu, navrhni postup a vypiš nejasnosti.

#### Hlavní myšlenka

Hráč si z obyčejných bloků postaví dveře, vrata nebo podvozek a sám určí, jak se mají pohybovat. Po signálu se plynule
rozjedou a po dalším se vrátí zpátky.

Nejsou to předem vyrobené dveře. Mod dodá jen řídicí blok a nástroj, tvar je na hráči.

#### Jak to vidí hráč

Příklad: dveře, které sjedou dolů do podlahy.

1. Hráč postaví zeď s otvorem a do otvoru dá dveře z obyčejných bloků, například tři bloky vysoké. Stojí v zavřené
   poloze.
2. Vedle umístí řídicí blok.
3. Vezme nástroj a kliknutím na řídicí blok ho vybere.
4. Kliká na bloky dveří. Ty se zvýrazní, takže je vidět, co k nim patří. Dalším kliknutím je zase odebere.
5. Se Shiftem klikne na blok v podlaze a tím ho označí jako místo, kam se dveře schovají.
6. V řídicím bloku vybere druh pohybu a směr dolů, případně rychlost.
7. Stiskne tlačítko vedle a dveře sjedou do podlahy.

Pro větší skupiny ať jde vybrat i celá oblast dvěma rohy, podobně jako ve WorldEditu.

V obrazovce řídicího bloku má být náhled pohybu, který ukáže cílovou polohu, aniž by se něco změnilo. Když nastavení
nejde provést, napiš proč a překážející bloky zvýrazni.

#### Co se dá nastavit

- Jeden řídicí blok ovládá jednu nebo více skupin. Každá má vlastní směr, vzdálenost a rychlost.
- Dvoukřídlé dveře jsou dvě skupiny: levá jede doleva, pravá doprava, obě najednou.
- Křídla nemusí být rovná. Skupina může mít jakýkoli tvar, i schodovitý spoj uprostřed.

#### Druhy pohybu

Každá skupina má jeden z těchto pohybů. V jednom řídicím bloku jdou kombinovat.

| Pohyb | Příklad | Kde bloky skončí |
| --- | --- | --- |
| Posun | vysunutí podvozku, vrata do strany | na novém místě jako skutečné bloky |
| Schování | vysoké dveře do jednoho bloku podlahy | v bloku „složené dveře“ |
| Zasunutí do sebe | vrata z několika plátů | v posledním plátu nebo v označeném bloku |
| Otočení | křídlo dveří, rampa, sklápěcí noha | pootočené o 90 nebo 180 stupňů |
| Stálé otáčení | radar, prstenec reaktoru, vrtule | po zastavení na původním místě |

##### 1. Posun

Skupina se přesune o zadaný počet bloků a zůstane tam. Když jsou v cíli jiné bloky, na tu dobu je nahradí. Řídicí blok
si je zapamatuje i s natočením a stavem a při návratu je vrátí.

##### 2. Schování

Skupina zajede do označeného bloku, i když je větší než on.

- Dveře jedou jako celek a mizí za hranou označeného bloku. Co je za hranou, se nekreslí. V místnosti pod podlahou proto
  nic nevyčnívá.
- Po dojetí zmizí a označený blok se vymění za „složené dveře“. Původní blok si řídicí blok pamatuje a při zavření ho
  vrátí.
- Široké dveře potřebují označený blok pod každým sloupcem. Hráč označí celou řadu najednou.
- Jde to všemi směry: dolů, nahoru i do stran.

Příklad: dveře 2 široké a 3 vysoké, pod nimi 2 bloky podlahy. Po otevření zmizí 6 bloků dveří a 2 bloky podlahy se
změní na složené dveře. Po zavření je všech 8 bloků jako předtím.

##### 3. Zasunutí do sebe

Skupina se rozdělí na pláty, které zajíždějí jeden do druhého jako teleskop.

- Pláty jsou řady bloků kolmé ke směru pohybu. Mod je rozdělí sám, ve výchozím nastavení po jednom bloku. Hráč může
  tloušťku plátu změnit.
- Pláty se rozjedou všechny najednou jako celek. Který dojede do cíle, zůstane stát (změněno 27. 12. 2026).
- Překrývající se pláty kresli každý o trochu menší než předchozí, aby neproblikávaly.
- Na konci zůstane vidět jen poslední plát, nebo celý sloupec zajede do označeného bloku jako u schování. Vybere si
  hráč.
- Bloky zasunutých plátů si pamatuje řídicí blok. Při zavírání běží všechno přesně obráceně.

Příklad: vrata ze 4 řad zajíždějí doleva. Jedou všechny 4 řady najednou, řada 1 už stojí na místě a řady 2, 3 a 4 se postupně
zastaví. Otevřená vrata zabírají jedinou řadu.

##### 4. Otočení

Skupina se otočí kolem pantu a zůstane tam jako skutečné bloky.

- Hráč nástrojem označí blok pantu a vybere osu: svislou pro dveře, vodorovnou pro rampy a sklápěcí nohy. Potom směr a
  úhel 90 nebo 180 stupňů.
- Osa prochází středem bloku pantu, takže bloky po otočení přesně sednou do mřížky.
- Konec v šikmé poloze, například 45 stupňů, nejde. Minecraft neumí šikmo postavený skutečný blok.
- Bloky se otočí i samy: schody, kmeny a podobně mají po dojetí správný směr.
- Při otáčení kolem vodorovné osy některé bloky otočenou podobu nemají, například ležící deska nemůže stát na výšku.
  Takový blok při nastavení zvýrazni a pohyb nepovol.
- Volná musí být celá dráha, kterou skupina opíše, nejen cíl. Drobný přesah rohů těsně u pantu nevadí. Překážky zvýrazni
  v náhledu.

Příklad: křídlo 3 široké, pant na levém kraji. Po otočení o 90 stupňů míří z průchodu ven. Pant zůstal na místě, druhý
blok se posunul o 1 a třetí o 2 bloky od zdi.

##### 5. Stálé otáčení

Skupina se točí kolem osy, dokud má signál.

- Hráč vybere střed, osu, směr a rychlost. Rozjezd a zastavení jsou plynulé.
- Skutečné bloky zůstávají ve světě na místě, jen se při otáčení nekreslí a místo nich je vidět točící se model. Nic se
  tedy nemůže ztratit.
- Pevné zůstává výchozí místo bloků. Točící se část hráče neodstrčí ani nezraní.
- Při vypnutí se skupina dotočí do výchozí polohy a zase se ukážou skutečné bloky.

##### Více skupin

- Skupiny jedou najednou, nebo po sobě. U každé jde nastavit zpoždění, takže se nejdřív otevře kryt a potom vyjede
  podvozek. Zavírání běží v opačném pořadí.
- Skupiny si nesmějí překážet. Zkontroluj to v náhledu, ne až při pohybu.

#### Jak má pohyb fungovat

- Bloky se během jízdy neposouvají světem a nevzniká z nich pohybující se entita jako u Create contraptions. Plynulý
  pohyb se jen vykresluje.
- Skutečné bloky se změní najednou, v jednom okamžiku na serveru. Stálé otáčení je nemění vůbec.
- Při jízdě nesmí být původní bloky vidět zároveň s těmi pohybujícími se a nesmí nic problikávat.
- Při otevírání je průchod volný až po dojetí.
- Rozjezd a dojezd jsou mírně zpomalené, ať pohyb nepůsobí trhaně.
- Signál uprostřed jízdy pohyb otočí zpátky z místa, kde právě je.
- Platný stav určuje server, klient jen kreslí. Kdo se připojí nebo přiletí během jízdy, uvidí správnou polohu.
- Řídicí blok si ukládá polohy vůči sobě, ne absolutní souřadnice. Funguje tak i po otočení stavby nebo přesunu na loď.
- Mimo jízdu mod nic nepočítá.

#### Ovládání

- Základem je redstone: tlačítko, páčka nebo nášlapná deska.
- V nastavení jde vybrat, zda signál stav přepíná, nebo zda jsou dveře otevřené jen po dobu signálu.
- Připrav rozhraní pro jiné mody: otevřít, zavřít, zjistit stav a zda je pohyb u konce. Astra Navis přes něj později
  jedním tlačítkem v kokpitu vysune všechny nohy a Astra Mundi zjistí, zda jsou dveře vzduchotěsně zavřené.

#### Bezpečnost bloků

Tohle je nejdůležitější část. Nic se nesmí ztratit ani zdvojit.

- Bloky s obsahem, například truhly nebo pece, nejde přidat do skupiny ani přepsat.
- Stejně tak nejde použít nerozbitné bloky, bloky brány z Astra Porta, jiný řídicí blok a jednotlivé poloviny dveří nebo
  postelí. Seznam zakázaných bloků ať jde upravit tagem.
- Uložený stav musí přežít restart i pád serveru uprostřed jízdy. Po načtení se pohyb dokončí, nebo vrátí.
- Pohyb se spustí, jen když jsou všechny dotčené bloky načtené a cíl je v pořádku.
- Když hráč při otevřených dveřích rozbije řídicí blok, uložené bloky se vrátí na místo. Kde to nejde, vypadnou jako
  předměty.
- Když někdo mezitím do otvoru něco postaví, dveře se nezavřou a hráč dostane zprávu.
- Když někdo během otevření rozbije nebo vymění blok skupiny, vezme se skutečný stav světa, ne uložená kopie.
- Zkopírovaný řídicí blok (WorldEdit, schematika) nesmí vytvořit bloky navíc.
- Respektuj claimovací mody. Nikdo nesmí řídicím blokem měnit bloky tam, kde sám stavět nesmí.
- Největší velikost skupiny a vzdálenost pohybu jsou v nastavení serveru.

#### Na později

Teď to nedělej, jen si tím nezavři cestu:

- **Zvuky a efekty**, například sykot vzduchu.

#### Ještě nerozhodnuto

Autor tyhle body zatím nepotvrdil. Použij navržené řešení, drž ho na jednom místě v kódu a upozorni na něj.

1. **Hráč ve dveřích při zavírání.** Návrh: dveře se nezavřou, vrátí se do otevřené polohy a zkusí to znovu. Nikoho
   nerozdrtí ani nezazdí. Totéž platí pro moby a předměty je odsunou.
2. **Bloky tam, kam podvozek vyjíždí.** Návrh: automatické nahrazení platí jen pro bloky, které hráč při nastavení
   potvrdí. Do čehokoli jiného skupina nevjede. Loď tak při přistání nepřepíše terén pod sebou.
3. **Vzhled složených dveří.** Návrh: blok vypadá jako původní podlaha a nahoře je vidět hrana dveří.
4. **Signál uprostřed jízdy.** Návrh: pohyb se obrátí zpátky.
5. **Stálé otáčení.** Návrh: je jen na pohled, hráče neodstrkuje ani nezraňuje.

#### Postup

Po každém kroku mod sestav, spusť a napiš, co je opravdu vyzkoušené a co ne.

1. Řídicí blok, nástroj a výběr bloků se zvýrazněním.
2. Posun jedné skupiny na volné místo, nejdřív bez animace. Hned i ukládání a obnova po restartu.
3. Plynulé vykreslení.
4. Schování do označeného bloku a dočasné nahrazení bloků.
5. Více skupin najednou i po sobě, tedy dvoukřídlé dveře a kryt s podvozkem.
6. Zasunutí do sebe.
7. Otočení, nejdřív kolem svislé osy, potom kolem vodorovné.
8. Stálé otáčení.
9. Obrazovka s nastavením a náhledem pro všechny druhy pohybu.
10. Rozhraní pro ostatní mody a zkouška na malé lodi, až ji Astra Navis bude umět.

#### Co otestovat

| Situace | Očekávaný výsledek |
| --- | --- |
| Dveře vysoké tři bloky zajedou do jednoho bloku podlahy a zpět | Všechny bloky jsou zpátky, podlaha je původní |
| Pod podlahou se schovanými dveřmi je místnost | Během jízdy ze stropu nic nevyčnívá |
| Vrata ze čtyř řad se zasunou do jedné a zpět | Řady jsou ve správném pořadí a neproblikávají |
| Křídlo se schody a kmeny se otočí o 90 stupňů a zpět | Bloky míří správně, po návratu jsou jako na začátku |
| Překážka v oblouku, kterým se křídlo otáčí | Pohyb se nespustí a překážka se zvýrazní |
| Deska v rampě otáčené kolem vodorovné osy | Nejde použít, je vidět důvod |
| Restart, zatímco se radar točí | Bloky jsou na místě a otáčení pokračuje podle signálu |
| Kryt a podvozek po sobě | Zavírají se v opačném pořadí |
| Stokrát za sebou otevřít a zavřít | Žádný blok nechybí ani nepřibyl |
| Restart serveru při otevřených dveřích i uprostřed jízdy | Dveře jdou dál normálně používat |
| Rozbití řídicího bloku při otevřených dveřích | Bloky se vrátí nebo vypadnou |
| Hráč stojí ve dveřích při zavírání | Nic se mu nestane, dveře se nezavřou |
| Blok postavený do otvoru | Dveře zůstanou otevřené, přijde zpráva |
| Truhla ve výběru nebo v cíli | Nejde použít, je vidět důvod |
| Schody a desky ve skupině | Po návratu mají stejné natočení |
| Zkopírování otevřených dveří WorldEditem | Nevzniknou bloky navíc |
| Rychlé opakované mačkání tlačítka | Pohyb se nerozbije |
| Dva hráči se dívají najednou, jeden se připojí během jízdy | Oba vidí stejný stav |
| Řídicí blok na hranici cizího claimu | Cizí bloky se nezmění |

## Proposed approach

The moving parts stay a unit of their own, as the specification asks: package `motion` in each layer, nothing of it used
by the air and power code.

| Layer | What it holds |
| --- | --- |
| `core/` | Groups and offsets relative to the controller, timing and easing, slices of a telescope, rotation and the swept path, the states of a movement and its journal. Plain Java with unit tests. |
| `common/` | Controller block, tool, selection, checks of blocks and claims, the swap of real blocks, saved data, screen, drawing. |
| loaders | Registration, networking, the hook into drawing, claim events. |

The owner's ten steps stay as they are, each ending with a build, game tests and a note of what was not tried. Two
pieces of work come first:

1. **Before step 2, the journal.** A swap in one tick is not one write on disk: the controller and the blocks may lie in
   chunks saved at different times, so a crash could lose or double blocks. The saved data of the world holds each
   movement (what was there, what will be, how far it got) and is compared with the real blocks on load. The controller
   holds only the id of its record.
2. **Before step 3, a prototype of hiding real blocks.** The biggest technical unknown. Either a hook into the drawing of
   chunks (may clash with Sodium and alike), or the real blocks become invisible placeholders with the same collision
   when a movement starts, which needs no hook. Constant rotation must not change blocks, so it may need the hook anyway.

Other points of the design:

- **Copy and move.** A record is bound to the position of its controller, so a copied controller owns nothing and makes
  no blocks. Moving a building on purpose (a ship of Astra Navis) calls an explicit transfer of the record.
- **Claims.** Redstone has no player. The controller stores who placed it and every change is checked as that player,
  also while offline, through the break and place events of the loader.
- **Network.** The server sends the start time and the movement; clients only draw. A client that joins gets the same.
- **The five undecided points** are built as proposed, together in one place in the code.

## Open questions

1. **Turrets.** Asked for on 2026-12-26 together with moving parts (aiming, choice of targets, built from the player's own
   blocks, like the Sentry Turret of PneumaticCraft). The specification does not mention them, and free aiming does not
   fit rotation by 90 or 180 degrees. Proposed: a later, separate part that reuses the drawing of constant rotation.
2. **Dependency.** The specification says no Astra mod may require Fabrica. Astra Navis does today: its power and air
   blocks moved here, and it finds rooms with `core/Rooms`. Keep that exception?
3. **Targets.** The specification names NeoForge and Fabric on 26.3; the module also builds Forge and 26.4.1.
4. **Undecided points of the specification**, with its proposals: a player in a closing door makes it open again and
   retry; blocks are replaced only where the player confirmed it; folded doors look like the floor with the edge on top;
   a signal during a movement turns it back; constant rotation is for the eye only.
5. **Which group the tool edits.** Proposed: the one chosen in the screen of the controller.
6. **Blocks with data but no contents** (signs, banners, heads). Proposed: refused at first, like chests.
7. **Attached and loose blocks** (torches, buttons, sand, water and waterlogged blocks). Proposed: refused at first.
8. **Who may change a controller.** Proposed: who placed it, and operators.

## Answers (2026-12-26)

- 1: turrets are a later, separate part.
- 2: decided later: Astra Navis keeps requiring Fabrica, as the one exception to the rule of the specification. Porta
  and Mundis must not require it.
- 3: NeoForge and Fabric on 26.3 now; Forge and 26.4.1 later.
- 4: the five points as proposed.
- 5 to 8: the reply numbered six points after the chat summary, which merged 6 and 7 into its fifth ("disputed blocks")
  and 5 and 8 into its sixth. The sixth is agreed: the tool edits the group chosen in the screen; who placed the
  controller and operators change it. The disputed blocks (6 and 7 here) were open then.
- Blocks a world means to stay (decided 2026-12-28): neither a group nor a shield shape takes what cannot be broken,
  what the wither spares (`#minecraft:wither_immune`, which has reinforced deepslate) or what a mod tags
  `#c:relocation_not_supported`. Moving them would be a way past barriers such as the roof of the Nether.
- 6 and 7, decided later: refused as proposed, except buttons and levers. Those may be part of a group, and redstone
  on a moved part should ideally keep working.
- One drill for both: the Assembly Drill moves from Navis to Fabrica. With a controller chosen it selects the blocks
  of a group; without one, and with Navis installed, it joins a ship as today. The old item id keeps working.
  As built: a use on a controller chooses it, and on the chosen one lets it go. Then a use adds or takes out one
  block, Shift and a use marks a storage block, and Shift and a use in the air switches between single blocks and boxes
  by two corners. In a box, Shift at the second corner takes the box out.
- Turrets: the owner's specification is still to come.

## Turrets and modules in a row (2026-12-26)

The owner's words (Czech):

> Tak, ty turety. Tady bych asi ještě doplnil nejenom střílny, máme tam vlastně ty raketomety, máme tam normálně
> střílny na bulety a máme tam motory. Tohle jsou bloky, které by se měly, jestli tedy nejsou, řadit v řadě za sebou.
> To znamená, že když já dám 4 bloky engineu, toho motoru, nebo 4 bloky raketek, tak ve stejném směru a za sebou, tak
> na konci vlastně se vystřelí nebo použije vlastně jenom ten jeden poslední blok, ale bude 4násobně zesílený. Tím
> pádem ten turret by měl mít dvě možnosti, buď by byl ovládaný hráčem, nebo by byl nějak automaticky, jako je sentry
> turret v Pneumatic Craftu Repressurized modu.

- Engines, rocket launchers and bullet guns that stand one behind another and face the same way act as one: only the end
  block acts, as many times stronger as there are blocks in the row.
- A turret is steered by a player or acts by itself.
- Astra Navis does not add up blocks in a row today. That is work in Astra Navis, apart from the steps above.
- Proposed, not confirmed: a row costs as many times more energy and ammunition as it is stronger.

Added by the owner on the same day:

> Tak stejně my tam potřebujeme nějaké bearing, nějaké otáčení vymyslet, aby ty turety byly schopné se otáčet a
> naklánět.

- A turret needs a bearing: it turns (yaw) and tilts (pitch) to any angle, unlike the groups above.
- Proposed: the blocks on the bearing stay in place and are drawn turned, as in constant rotation, so turrets come
  after step 8.

## Notes for step 2

- Run `Movable.refusal` on every block again when a movement starts: a picked place may hold another block by then.
- A button or a lever may move only if the block it hangs on is in the same group.
- Blocks that hang on a moving block without being picked, such as a torch on a door, would pop off: look for them
  before the swap.

## Step 2 as built

- Until the screen (step 9), an empty hand turns the way of the group and a sneaking use adds distance.
- A signal that comes on toggles. Opening only while the signal lasts is not built.
- The journal is a file of the world, `astrafabrica_movements.dat`, written in the tick that moves the blocks and deleted
  when the server stops cleanly. After a crash, the chunks that show nothing of a movement are brought up to it; a
  movement that the last save already held is left alone.
- Known limit: a group built and moved across a chunk border, then a crash before the first save, cannot be told from
  one that had moved already; its blocks may appear although they were never saved as built.
- Crashes are only simulated by the game tests; no server was killed and started again.
- Not built in this step: claims of other mods (see Claims as built) and replacing blocks of the target (step 4).

## Step 3 as built

- On the way, unseen and unbreakable blocks (`astrafabrica:moving_part`) hold both the places left and the places aimed
  at; the real blocks change once, on arrival. No hook into the drawing of chunks is needed.
- The controller draws the blocks on the way (`ControllerRenderer`), so no network messages of our own are needed and a
  client that comes later gets the movement with the controller.
- Four blocks a second, slow to start and stop. A signal on the way turns the group back from where it is. Breaking the
  controller lets the group arrive at once.
- A held place is solid only where the block that leaves it or arrives there has a shape; somebody in a solid one stops
  the movement. A button can be passed through, a slab holds the whole block.
- A movement belongs to the controller that set it off. A copied or relocated controller forgets it and changes nothing.
  Astra Navis does not assemble a ship while a part of it is moving.
- After a crash the newest movement decides about a place.
- A block of a group may be 64 blocks from its controller, which draws it.
- `:neoforge:runClientSmoke` starts a hidden client, moves a group and checks that it is drawn.
- Constant rotation (step 8) must not change blocks, so it cannot use this and needs its own way of hiding them.

## Step 4 as built

- A group either shifts or hides. Until the screen, an empty hand goes through the six ways of shifting, then the six
  of hiding.
- Hiding: sneaking use of the drill marks full blocks. Every block of the group needs a marked block straight ahead with
  only air or the group between. The group goes as far as its farthest block needs; the set distance is not used.
- The floor stays in the world while the group goes in and is swapped for `astrafabrica:folded` on arrival; it is put
  back as soon as closing starts. A floor broken on the way turns the group back. The folded block can be broken and
  drops nothing; closing restores the floor.
- A block is drawn until it is wholly past the near face of its floor; inside the floor it is a touch smaller. The
  controller draws the floor and the edge of the group on it, so with the controller out of view distance a folded
  block is invisible.
- Replacing: a shifting group takes the place only of blocks marked with the drill, and only while they are still what
  was marked. They are kept by the controller and come back on closing.
- What an open controller holds is bound to its place. A copy holds nothing. Breaking the controller closes the group at
  once; a block whose place is taken, or where somebody stands, drops.
- Astra Navis refuses to assemble a ship with a group moving, hidden or holding replaced blocks, and nothing is set
  moving aboard a ship until step 10.
- Not built: the choice between staying open and opening only while the signal lasts.

## Step 5 as built

- A controller has up to eight groups, each with its own way, distance, kind, delay and speed. A block or a mark belongs
  to one group; the size limit counts them all.
- Sneaking use of the drill on the chosen controller goes to the next group, or a new one after a last that holds
  something. Delay and speed have no control yet and wait for the screen (step 9); only tests set them.
- All groups are one movement: one record in the journal, and the real blocks change when the last group arrives. A
  group that cannot go stops all. A group whose blocks are gone is left out.
- Closing runs the opening backwards in time, so groups close in the opposite order, also when turned back half way.
- A group may end where another one was. Two groups may not end in one place or share a floor.
- Not checked: whether the ways of two groups cross on the way; only the ends are.

## Step 6 as built

- A third kind of group: a telescope. The rows across its way are slats, one block deep unless set otherwise (no control
  until the screen). The group's way says where it slides to.
- All slats set off together and move as one; each stands once it is over the slat at the end. In each end cell the
  block of the slat nearest the end stays real, the controller keeps the others. A gap in a column is filled by the
  block behind it.
- With marked blocks ahead of the columns, everything goes on into them, as in hiding.
- Closing is the same backwards. A block that stayed real is taken as the world holds it then: broken while open, only
  it is missing.
- One eased movement for the whole group, so slats never come apart on the way; each is drawn a touch smaller than the
  one it slides into.

## Step 7 as built

- A fourth kind of group turns about its hinge: its one marked block, which may be of the group. The group's way is the
  axis, by the right-hand rule, so up and down are the two senses of a door and a level way raises a ramp. The distance
  is one or two quarter turns. A quarter takes a second at the normal speed.
- The whole way is checked, opening and closing. What the block passes is computed with a square of 0.7 of a block, so
  corners brushing a frame or the wall beside the hinge do not count (`core/Sweep`). What is on the axis itself never
  counts. No block may be farther from the hinge than `largest_move`.
- Blocks turn with the group. About a level axis only what has a form for it: pillars such as logs, six-way facings,
  straight stairs across the axis, double slabs, and single slabs for a half turn. Anything else with a direction is
  refused; so is a turn that could not be undone exactly.
- Obstacles are shown to the owner as red dots.
- A turned group is in the world as real blocks; closing takes it from where it is, as shifting does.
- Not checked: players and mobs in the way of the swing, other than where a block starts and ends.

## Step 8 as built

- A fifth kind of group spins about its hinge for as long as the controller has a signal. A turn takes four seconds at
  the normal speed. It gets up to speed over a second and, without a signal, goes on to the next full turn it can slow
  down into (`core/Spin`). A signal that returns before it slows down keeps it running.
- The blocks never leave the server's world. A client keeps them out of its own level, under an unseen stand-in with the
  same shape, and draws them turning. They come back when the spinning ends, when the controller goes, and when it is too
  far away to be drawn.
- Nothing is pushed, hit or checked for room: the turning is only seen. A spinning group may pass through walls.
- Other groups of the same controller still open and close on each new signal.
- A ship is not assembled around a spinning controller.
- Blocks that give light are likely to leave the client darker while they spin. Blocks with a block entity or a fluid
  put into a spinning place are left as they are.

## Step 9 as built

- A use of the controller with an empty hand opens its settings, for whoever may change it: group (go to, add, delete),
  kind, direction or axis, distance or angle, delay, speed, slat thickness and the signal mode. The server checks each
  change: the player is near and may change it, and nothing is open, moving or spinning. Values are kept within limits:
  delay 0 to 200 ticks, speed 1 to 40 ticks a block, thickness 1 to 16.
- The signal either switches between open and closed, as before, or holds the groups open for as long as it lasts.
- While the screen is open its player sees small blocks where the groups would end, red around what is in the way and a
  bar along each hinge. The reason is written under the settings. The preview is made with the same planning as a
  movement; only whoever stands in the way and what would not hold at its new place are found out by moving.
- A kind without a hinge drops marks that lie on blocks of the group.
- Which blocks a group holds, and its marks, are still picked with the drill in the world.

## Step 10 as built

- `com.universium.astrafabrica.api.Movers` is what other mods use: `open` and `close` (commands, not a switch; both say
  why not, and turn back a movement going the other way), `state`, `progress`, `sealed` and `onArrival`.
- `sealed` means closed, at rest and whole. Whether the blocks hold air is for the asking mod to say.
- `Movers.rule` adds a check every movement and spinning has to pass, with the controller's owner and the places that
  change. Any number of mods may add one. Astra Navis uses it to keep everything aboard still; claims are not done this way (see Claims as built).
- On a controller that holds its groups open with its signal, a command lasts until the signal next changes.
- **Not done: the test on a small ship.** Nothing moves aboard yet. It needs work in Astra Navis: refusing to land while
  anything is away, keeping movements inside the ship, its block list and mass after one, people aboard standing in the
  way, and drawing.

## Claims as built

- Before a movement sets off, every place it changes is asked about as the one who placed the controller, through a
  stand-in player with their id and name, also while they are online: spawn protection and the world border, a break
  event where a block leaves and a place event where one arrives. A refusal stops all of it, with `claimed`.
- Asked once, after all other checks and before the journal is written. Not by the preview, not while spinning, which
  changes nothing, and never while blocks are being given back: on arriving, turning back, a broken controller or
  recovery.
- NeoForge and Forge fire both events. **Fabric has none for placing**, so there a place is asked about as breaking
  would be; a mod that protects only placing is not heard.
- A controller placed before this keeps its owner's id, but the name is `AstraFabrica` until it is chosen again by hand.
- Tested with listeners of the loaders' own events, not with any particular claim mod.

## Turret steered by a player, as built (2026-12-27)

A group kind **Turret** (the fifth): blocks picked with the drill and a pivot marked by sneaking. An empty hand on the
controller takes it over, Space fires, Shift leaves, a sneaking use opens the settings.

- A controller that touches the group seats the player on itself and turns with the group; otherwise it is steered
  from within 8 blocks.
- The blocks stay where they are on the server and are drawn turned, so an ammunition store and the power beside the
  controller stay put.
- Cannons standing one behind another, facing alike, are one barrel: the front one fires, as many times as strong, and
  each piece of ammunition and its energy is used. Ammunition: firework rockets or fire charges for cannons (a charge
  is stronger than any rocket), bullets (iron, diamond, netherite) for bullet cannons, the block that keeps the id `arrow_cannon`.
- A shot costs energy from a source or an energy interface beside the controller: 200 a rocket, 50 a bullet.

The drill now draws outlines around what is picked instead of particles: white the group being edited, grey the other
groups, orange marks, yellow the controller.

Not built: automatic targeting, rows in ship guns, larger engines.


### A turret on a flying ship (for Astra Navis, not built)

The owner wants it to be possible; the work is Astra Navis's. A flying ship's blocks stand in the shipyard dimension
and only their picture flies, so Navis needs: a gunner's seat on the ship, drawing of the turned blocks in the ship's
model, aim and shots turned by the ship, and ammunition and power from what the ship holds. Fabrica would offer the
turret's groups, what each costs and how its blocks turn (`core.Aim`), and the shot (`turret.Shots`).

**Bullets** are Fabrica's own items (`turret.BulletItem`): no bow or dispenser knows them. `turret.Shots.make` sends a
`Bullet` for one. The guns of Astra Navis load them too.
