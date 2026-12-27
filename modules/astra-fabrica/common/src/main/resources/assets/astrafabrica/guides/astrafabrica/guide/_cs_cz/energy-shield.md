---
navigation:
  title: Energetický štít
  icon: astrafabrica:energy_shield
  position: 31
item_ids:
  - astrafabrica:energy_shield
  - astrafabrica:capacity_card
  - astrafabrica:recharge_card
---

# Energetický štít

Dokud má energii, střely ani výbuchy jím neprojdou. Je to buď koule kolem vysílače, nebo tvar, který si postavíš.

## 1. Dej mu energii

Přímo vedle vysílače postav energetický zdroj nebo naplněný energetický vstup.

Kliknutím prázdnou rukou otevřeš jeho okno: poloměr koule (3 až 12 bloků), zda zastavuje dovnitř, ven, nebo oběma
směry, co s ním dělá redstone, jeho nálož a karty, kolik energie má k dispozici a kolik spotřebuje.

## Nálož a kartičky

Štít má **nálož**, to je ten pruh v okně. Každá zastavená střela a výbuch z ní ubere tolik, co by napáchaly. Rána, na
kterou nálož nestačí, projde a vybije ji. Nálož se doplňuje z tvé energie, dokud je štít zapnutý, i když se zotavuje.
Nový štít začíná prázdný.

Do okna vlož až čtyři karty, v libovolné kombinaci:

- <ItemLink id="astrafabrica:capacity_card" />: o 4000 víc nálože. Bez karet 2000.
- <ItemLink id="astrafabrica:recharge_card" />: nabíjí o 30 FE za tik rychleji. Bez karet 10.

Železný náboj vezme 134, šíp 100, výbuch 5 za každý blok, který štít uchrání.

<RecipeFor id="astrafabrica:capacity_card" />
<RecipeFor id="astrafabrica:recharge_card" />

## 2. Postav svůj tvar

Postav tvar z **jednoho druhu bloku**, kdekoli do 64 bloků: dubová prkna, sklo, cokoli pevného. Bloky se musí jen
dotýkat, stačí rohem. Díry, které necháš, zůstanou dírami.

<GameScene zoom="3" interactive={true}>
  <Block id="astrafabrica:creative_energy_source" />
  <Block id="astrafabrica:energy_shield" y="1" />
  <Block id="minecraft:oak_planks" x="-1" z="-3" />
  <Block id="minecraft:oak_planks" x="-1" y="1" z="-3" />
  <Block id="minecraft:oak_planks" x="-1" y="2" z="-3" />
  <Block id="minecraft:oak_planks" z="-3" />
  <Block id="minecraft:oak_planks" y="2" z="-3" />
  <Block id="minecraft:oak_planks" x="1" z="-3" />
  <Block id="minecraft:oak_planks" x="1" y="1" z="-3" />
  <Block id="minecraft:oak_planks" x="1" y="2" z="-3" />
  <IsometricCamera yaw="45" pitch="30" />
</GameScene>

## 3. Předej tvar vysílači

Vezmi do ruky <ItemLink id="astrafabrica:assembly_drill" />.

1. Se **Shiftem** s ní klikni na vysílač. Hlášení tě vyzve k výběru bloku.
2. Klikni s ní na **jeden** blok svého tvaru.

Všechny stejné bloky, které se ho dotýkají, zmizí. Teď jsou štítem a jiskry ukazují kde:

<GameScene zoom="3" interactive={true}>
  <Block id="astrafabrica:creative_energy_source" />
  <Block id="astrafabrica:energy_shield" y="1" />
  <BoxAnnotation min="-1 0 -3" max="0 1 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="-1 1 -3" max="0 2 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="-1 2 -3" max="0 3 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -3" max="1 1 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="0 2 -3" max="1 3 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="1 0 -3" max="2 1 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="1 1 -3" max="2 2 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="1 2 -3" max="2 3 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="0 1 -3" max="1 2 -2" color="#ff4040">
    Díra zůstává otevřená
  </BoxAnnotation>
  <IsometricCamera yaw="45" pitch="30" />
</GameScene>

Dalším kliknutím vrtačkou na vysílač dostaneš bloky zpátky.

## Dobré vědět

- Nic se nestalo? Bez energie štít nejiskří. A když máš vybraný řídicí blok pohybu, obyčejné kliknutí vrtačkou
  přidá blok do jeho skupiny: na vysílač klikni se Shiftem.
- Zničený vysílač si nechá poloměr, směr i tvar.
- Stojí 1 FE za tik za každý blok, který vytváří: povrch koule (314 při poloměru 5), nebo bloky tvého tvaru.
- Zastavení stojí tím víc, čím silnější věc to je: zachycená raketa nebo ohnivá koule roste s prostorem, který by
  její výbuch zaplnil, a u výbuchu se platí 5 FE za každý blok, který štít uchránil. Nejsilnější rány ho prorazí.
- Štít, kterému došla energie nebo dostal ránu nad svou nálož, zůstane chvíli vypnutý. V `config/astrafabrica.json` se nastavují sekundy
  (`shield_cooldown`) a obě ceny (`fe_per_block`, `fe_per_blast_block`).
- Redstone signál ho vypne, pokud v okně nenastavíš jinak.
- V okně ho můžeš nastavit, ať zastaví i hráče, moby a položené předměty, stejným směrem jako střely. Vrací je
  zpátky, pokaždé za 20 FE. Diváci projdou. Redstone signál tě pustí dovnitř.
- Vybraný do skupiny turretu se otáčí s ním a bere jeho energii.

<RecipeFor id="astrafabrica:energy_shield" />
