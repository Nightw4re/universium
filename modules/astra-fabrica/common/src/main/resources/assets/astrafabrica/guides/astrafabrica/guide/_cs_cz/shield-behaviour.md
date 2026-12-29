---
navigation:
  title: "Dobré vědět"
  icon: astrafabrica:energy_shield
  position: 6
  parent: energy-shield.md
---

# Dobré vědět

- Nic se nestalo? Bez energie štít nejiskří. A když máš vybraný řídicí blok pohybu, obyčejné kliknutí vrtačkou
  přidá blok do jeho skupiny: na vysílač klikni se Shiftem.
- Zničený vysílač si nechá poloměr, směr i tvar.
- Stojí 1 FE za tik za každý blok, který vytváří: povrch koule (314 při poloměru 5), nebo bloky tvého tvaru.
- Zastavení stojí tím víc, čím silnější věc to je: zachycená raketa nebo ohnivá koule roste s prostorem, který by
  její výbuch zaplnil, a u výbuchu ubere 10 za každý blok, který štít uchránil. Nejsilnější rány ho prorazí.
- Štít, kterému došla energie nebo dostal ránu nad svou nálož, zůstane chvíli vypnutý. V `config/astrafabrica.json` se nastavují sekundy
  (`shield_cooldown`) a obě ceny (`fe_per_block`, `fe_per_blast_block`).
- Redstone signál ho vypne, pokud v okně nenastavíš jinak.
