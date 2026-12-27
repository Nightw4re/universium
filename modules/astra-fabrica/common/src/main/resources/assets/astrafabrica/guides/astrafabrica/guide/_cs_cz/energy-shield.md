---
navigation:
  title: Energetický štít
  icon: astrafabrica:energy_shield
  position: 31
item_ids:
  - astrafabrica:energy_shield
---

# Energetický štít

Dokud má energii, střely jím neprojdou. Je to buď koule kolem vysílače, nebo tvar, který si postavíš.

## 1. Dej mu energii

Přímo vedle vysílače postav energetický zdroj nebo naplněné energetické rozhraní. Kliknutí prázdnou rukou kouli
zvětší (3 až 12 bloků), se Shiftem se mění, zda zastavuje dovnitř, ven, nebo oběma směry.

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
- Každá zastavená střela stojí energii. Štít, kterému došla, zůstane chvíli vypnutý; kolik sekund, říká
  `shield_cooldown` v `config/astrafabrica.json` (10).
- Hráče, moby ani výbuchy zvenčí nezastaví.
- Vybraný do skupiny turretu se otáčí s ním a bere jeho energii.

<RecipeFor id="astrafabrica:energy_shield" />
