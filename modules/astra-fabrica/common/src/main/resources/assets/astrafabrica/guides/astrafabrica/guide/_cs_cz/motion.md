---
navigation:
  title: Pohyblivé části
  icon: astrafabrica:motion_controller
  position: 50
item_ids:
  - astrafabrica:motion_controller
  - astrafabrica:assembly_drill
---

# Pohyblivé části

<Row>
  <BlockImage id="astrafabrica:motion_controller" scale="4" />
  <ItemImage id="astrafabrica:assembly_drill" scale="4" />
</Row>

Dveře a poklopy postavené z vlastních bloků. Zatím jde bloky jen vybírat, nic se ještě nehýbe.

1. Polož řídicí blok a klikni na něj montážní vrtačkou, tím ho vybereš.
2. Klikáním na bloky je přidáváš do skupiny, dalším kliknutím odebíráš.
3. Se Shiftem klikni na blok, do kterého se skupina schová.
4. Shift a kliknutí do vzduchu přepne na výběr oblasti dvěma rohy; se Shiftem u druhého rohu oblast odebereš.
5. Dalším kliknutím na řídicí blok ho pustíš.

Když držíš vrtačku, žluté tečky ukazují skupinu a modré místa pro schování. Nastavení smí měnit jen ten, kdo blok
položil, a operátoři. Skupina pojme nejvýš 4096 bloků; majitel serveru to mění jako `largest_group` v
`config/astrafabrica.json`.

Hýbat nejde bloky s daty nebo obsahem, nerozbitnými bloky, tekutinami a zatopenými bloky, padajícími bloky, dveřmi,
postelemi, vysokými rostlinami a bloky přichycenými na jiných. Tlačítky a páčkami ano.

<RecipeFor id="astrafabrica:motion_controller" />

<RecipeFor id="astrafabrica:assembly_drill" />
