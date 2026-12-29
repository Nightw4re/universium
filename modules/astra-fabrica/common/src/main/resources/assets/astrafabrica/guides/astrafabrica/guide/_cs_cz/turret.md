---
navigation:
  title: "Věže"
  icon: astrafabrica:arrow_cannon
  position: 7
---

# Věže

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

- [Stavba věže](turret-use.md)
- [Dělo](block-cannon.md)
- [Munice do děla](cannon-ammunition.md)
- [Kulkové dělo](block-arrow-cannon.md)
- [Kulky](bullets.md)
- [Sklad munice](block-ammunition-store.md)
