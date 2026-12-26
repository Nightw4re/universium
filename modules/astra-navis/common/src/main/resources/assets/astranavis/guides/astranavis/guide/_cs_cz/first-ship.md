---
navigation:
  title: Tvoje první loď
  icon: astranavis:helm
  position: 10
---

# Tvoje první loď

Malá loď, která jede, zatáčí a drží se ve vzduchu. Tažením myši ji otočíš.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:oak_planks" x="0" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="3" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="4" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="3" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="4" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="3" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="4" />
  <Block id="astranavis:engine" x="1" y="0" z="2" p:facing="up" />
  <Block id="astranavis:helm" x="1" y="1" z="2" p:facing="south" />
  <Block id="astrafabrica:energy_interface" x="2" y="1" z="2" p:facing="up" />
  <Block id="astranavis:engine" x="0" y="1" z="0" p:facing="south" />
  <Block id="astranavis:engine" x="2" y="1" z="0" p:facing="south" />
  <IsometricCamera yaw="225" pitch="35" />
</GameScene>

1. Postav ji a spoj její bloky [montážní vrtačkou](block-assembly-drill.md): klikni na dva protilehlé rohy kolem ní.
   Lodí se stanou jen spojené bloky, které souvisí s kormidlem, nejvýš 300 000.
2. Předek lodi je tam, kam se díváš, když pokládáš <ItemLink id="astranavis:helm" />.
3. Přidej <ItemLink id="astrafabrica:energy_interface" /> a před vzletem ho nabij.
4. Přidej motory: jeden svislý pod střed, aby loď držel, a dva vodorovné dozadu, aby ji poháněly a otáčely.
5. Použij kormidlo a loď se sestaví. Pak použij loď v místě kormidla a usedneš.

## Sedadla

Polštáře položené na lodi letí s ní a spolucestující si na ně můžou sednout.

## Když se loď nepovede

Úpravy děláš na posazené lodi: přikrč se a použij kormidlo, loď se změní zpět na bloky. Loď se nikdy nestane
předmětem v inventáři.

Víc v [Když něco nejde](problems.md).
