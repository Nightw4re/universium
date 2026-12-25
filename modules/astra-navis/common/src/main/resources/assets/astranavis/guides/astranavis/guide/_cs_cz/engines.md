---
navigation:
  title: Motory a vyvážení
  icon: astranavis:engine
  position: 20
item_ids:
  - astranavis:engine
  - astranavis:heavy_engine
  - astranavis:gyroscope
  - astranavis:heavy_gyroscope
  - astranavis:stabiliser
  - astranavis:heavy_stabiliser
---

# Motory a vyvážení

<ItemLink id="astranavis:engine" /> tlačí oběma směry podél toho, kam se díváš, když ho pokládáš.

- Položený **při pohledu dolů nebo nahoru** drží loď ve vzduchu.
- Položený **vodorovně** ji pohání.

Záleží na tom, kde motory jsou vzhledem k **těžišti** lodi. Silnější strana dá jen tolik co slabší, takže vyvážená loď
jede rovně. Slabý motor daleko od středu vyváží silný blízko něj.

## Motory na obou stranách

Loď jede a zatáčí. Víc motorů, nebo dál od středu, ji otáčí rychleji.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:oak_planks" x="0" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="2" />
  <Block id="astranavis:helm" x="2" y="1" z="1" p:facing="south" />
  <Block id="astranavis:engine" x="0" y="1" z="0" p:facing="south" />
  <Block id="astranavis:engine" x="4" y="1" z="0" p:facing="south" />
  <IsometricCamera yaw="225" pitch="35" />
</GameScene>

## Motory jen na jedné straně

Loď se jen točí. Rovně jet neumí.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:oak_planks" x="0" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="2" />
  <Block id="astranavis:helm" x="2" y="1" z="1" p:facing="south" />
  <Block id="astranavis:engine" x="0" y="1" z="0" p:facing="south" />
  <Block id="astranavis:engine" x="1" y="1" z="0" p:facing="south" />
  <IsometricCamera yaw="225" pitch="35" />
</GameScene>

## Jeden motor uprostřed

Loď jede dopředu a dozadu, ale nezatáčí.

<GameScene zoom="4" interactive={true}>
  <Block id="minecraft:oak_planks" x="0" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="0" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="1" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="2" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="3" y="0" z="2" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="0" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="1" />
  <Block id="minecraft:oak_planks" x="4" y="0" z="2" />
  <Block id="astranavis:helm" x="2" y="1" z="1" p:facing="south" />
  <Block id="astranavis:engine" x="2" y="1" z="0" p:facing="south" />
  <IsometricCamera yaw="225" pitch="35" />
</GameScene>

## Udržení ve vzduchu

- Když pod jednou stranou nic není, loď klesá, tou stranou napřed. Na zemi se srovná, takže ji můžeš posadit
  a opravit.
- Bez svislých motorů se loď udrží jen rychlostí jako letadlo: asi 14 bloků za sekundu unese celou váhu. Viset na místě
  neumí a potřebuje dlouhou ranvej.
- Ve vesmíru není co držet.

U velké lodi není těžiště tam, kde bys čekal. Rozlož svislé motory po celém trupu, ne na jedno místo.

## Snazší ovládání

- <ItemLink id="astranavis:gyroscope" /> pomáhá držet loď rovně a pomáhá zatáčet, pokud to motory umožňují.
- <ItemLink id="astranavis:stabiliser" /> brzdí posun, který nikdo nepovelil.

Větší loď reaguje pomaleji a bere víc energie. Na velké lodě použij těžké bloky.
