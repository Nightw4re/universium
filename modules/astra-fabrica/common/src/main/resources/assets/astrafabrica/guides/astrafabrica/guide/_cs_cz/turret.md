---
navigation:
  title: Turrety
  icon: astrafabrica:arrow_cannon
  position: 32
---

# Turrety

Turret si postavíš z vlastních bloků a sám ho ovládáš.

<GameScene zoom="3" interactive={true}>
  <Block id="minecraft:stone_brick_wall" />
  <Block id="minecraft:stone_brick_wall" y="1" />
  <Block id="minecraft:iron_block" y="2" />
  <Block id="astrafabrica:cannon" x="-1" y="2" p:facing="north" />
  <Block id="astrafabrica:cannon" x="1" y="2" p:facing="north" />
  <Block id="astrafabrica:cannon" x="-1" y="2" z="-1" p:facing="north" />
  <Block id="astrafabrica:cannon" x="1" y="2" z="-1" p:facing="north" />
  <Block id="minecraft:stone_brick_wall" z="1" />
  <Block id="astrafabrica:ammunition_store" y="1" z="1" />
  <Block id="astrafabrica:motion_controller" y="2" z="1" p:facing="south" />
  <Block id="astrafabrica:creative_energy_source" y="2" z="2" />
  <BoxAnnotation min="0 2 0" max="1 3 1" color="#ff9020">
    Střed otáčení: klikni na něj vrtačkou se Shiftem
  </BoxAnnotation>
  <BoxAnnotation min="0 2 1" max="1 3 2" color="#ffdd00">
    Řídicí blok pohybu: sedíš na něm
  </BoxAnnotation>
  <BoxAnnotation min="0 1 1" max="1 2 2" color="#60ff60">
    Zásobník střeliva
  </BoxAnnotation>
  <BoxAnnotation min="0 2 2" max="1 3 3" color="#40d0ff">
    Energie, zezadu u řídicího bloku
  </BoxAnnotation>
  <IsometricCamera yaw="45" pitch="30" />
</GameScene>

## Postup

1. Postav podstavec, na něj středový blok, vedle něj děla a hned za něj řídicí blok.
2. Vrtačkou klikni na řídicí blok a pak na každý blok, který se má otáčet: střed a děla.
3. Se Shiftem klikni vrtačkou na střed.
4. Se Shiftem a prázdnou rukou otevři řídicí blok a typ skupiny přepni na **Turret**.
5. Dej do zásobníku střelivo.
6. Klikni na řídicí blok prázdnou rukou: pohledem míříš, mezerník střílí, Shift pustí.

## Dobré vědět

- Střelivo: rakety nebo ohnivé koule pro děla, náboje pro kulkomety.
- Energii dává zdroj nebo energetické rozhraní vedle řídicího bloku: 200 za raketu, 50 za náboj.
- Děla stojící za sebou a mířící stejně vystřelí jednou z předního, tolikrát silněji, jako dvě dvojice nahoře.
- Zásobník vybraný do turretu se otáčí s ním; jinak musí stát vedle řídicího bloku.
