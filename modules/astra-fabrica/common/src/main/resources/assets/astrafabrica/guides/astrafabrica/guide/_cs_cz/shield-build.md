---
navigation:
  title: "Postav svůj tvar"
  icon: astrafabrica:energy_shield
  position: 4
  parent: energy-shield.md
---

# Postav svůj tvar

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
