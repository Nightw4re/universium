---
navigation:
  title: Pohyblivé části
  icon: astrafabrica:motion_controller
  position: 50
item_ids:
  - astrafabrica:motion_controller
  - astrafabrica:assembly_drill
  - astrafabrica:motion_receiver
---

# Pohyblivé části

<Row>
  <BlockImage id="astrafabrica:motion_controller" scale="4" />
  <ItemImage id="astrafabrica:assembly_drill" scale="4" />
</Row>

Dveře a poklopy postavené z vlastních bloků. Každá skupina se posune, nebo se schová do bloků vedle.

1. Polož řídicí blok a klikni na něj montážní vrtačkou, tím ho vybereš.
2. Klikáním na bloky je přidáváš do skupiny, dalším kliknutím odebíráš.
3. Se Shiftem klikni na blok a tím ho označíš, viz Schování a nahrazení níže.
4. Shift a kliknutí do vzduchu přepne na výběr oblasti dvěma rohy; se Shiftem u druhého rohu oblast odebereš.
5. Dalším kliknutím na řídicí blok ho pustíš.

## Pohyb

- Kliknutím prázdnou rukou na řídicí blok otevřeš nastavení: skupina, druh pohybu, směr, vzdálenost nebo úhel,
  zpoždění, rychlost, tloušťka plátu a jestli signál přepíná, nebo drží. Dokud je otevřené, vidíš, kde by skupiny
  skončily; co překáží, je červené.
- Když přijde redstone signál, třeba z tlačítka, skupina se otevře; další signál ji zavře.
- Posouvaná skupina jede jen do vzduchu nebo do označených bloků. Dokud v cestě někdo stojí, čeká.
- Ujede čtyři bloky za sekundu; průchod je volný, až dojede. Signál během jízdy ji obrátí zpátky. Bloky smějí být nejvýš 64 bloků od řídicího bloku.
- Nepojede, když by něco ztratilo oporu, například pochodeň na dveřích nebo tlačítko, jehož zeď zůstane stát.

Když držíš vrtačku, žluté tečky ukazují skupinu a modré označené bloky. Nastavení smí měnit jen ten, kdo blok
položil, a operátoři. Skupina pojme nejvýš 4096 bloků; majitel serveru to mění jako `largest_group` v
`config/astrafabrica.json`.

Hýbat nejde bloky s daty nebo obsahem, nerozbitnými bloky, tekutinami a zatopenými bloky, padajícími bloky, dveřmi,
postelemi, vysokými rostlinami a bloky přichycenými na jiných. Tlačítky a páčkami ano.

<RecipeFor id="astrafabrica:motion_controller" />

**Montážní vrtačka** (fabrikátor, karta N): 1 × Zesílený rám, 1 × Řídicí servo, 1 × Energetický článek, 1 × Prizmatický čip → 1.

## Schování a nahrazení

V nastavení zvol schování. Se Shiftem označ vrtačkou bloky, do kterých má skupina zajet, například podlahu pod dveřmi. Každá část dveří potřebuje takový blok přímo před sebou.

Posouvaná skupina jede jen do vzduchu, ledaže bloky v cestě stejně označíš: ty po dobu otevření ustoupí a po zavření se vrátí.

## Více skupin

Řídicí blok má až osm skupin, třeba dvě křídla vrat. Vyber ho a se Shiftem na něj klikni vrtačkou znovu: přejdeš na další skupinu. Všechny jedou na jeden signál; když jedna nemůže, nejede žádná.

## Zasouvání do sebe

Třetí druh, po posunu a schování, zasune skupinu do sebe: všechny řady se rozjedou najednou k řadě na konci a která tam dojede, zůstane stát, jako pláty posuvných vrat. Když za tím koncem označíš bloky, zajedou celá vrata do nich.

## Otáčení

Čtvrtý druh otáčí skupinu kolem pantu: označ vrtačkou jeden blok, může patřit do skupiny. Svislý směr skupiny otevírá dveře, nahoru na jednu stranu a dolů na druhou; vodorovný zvedá rampu. Úhel v nastavení je čtvrtina nebo polovina otáčky. Dráha skupiny musí být volná; co v ní stojí, zčervená.

## Točení

Pátý druh se točí kolem pantu, dokud je signál: radar, větrák, kolo. Bloky zůstávají na místě a jen vypadají, že se otáčejí, takže nic neodstrkují. Bez signálu zpomalí a skončí tak, jak začaly.

## Energie vrtačky

Vrtačka pojme 10 000 FE a každé použití, které něco vybírá, stojí 100; v kreativu je zdarma. Nabiješ ji kliknutím
na energetické rozhraní nebo creative zdroj energie, když zrovna nic nevybíráš.

## Přijímač pohybu

Vybrané bloky musí navazovat na ovladač: každý se ho dotýká stěnou, nebo se dotýká jiného vybraného bloku, který k němu
vede. Část, která stojí zvlášť, potřebuje přijímač pohybu v sobě nebo vedle sebe.

<RecipeFor id="astrafabrica:motion_receiver" />
