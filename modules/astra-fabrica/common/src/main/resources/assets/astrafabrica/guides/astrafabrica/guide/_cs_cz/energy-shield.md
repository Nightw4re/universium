---
navigation:
  title: Energetický štít
  icon: astrafabrica:energy_shield
  position: 31
item_ids:
  - astrafabrica:energy_shield
---

# Energetický štít

Dokud má energii, neprojdou střely koulí kolem vysílače. Kliknutí prázdnou rukou ji zvětší (3 až 12 bloků),
se Shiftem se mění, zda zastavuje dovnitř, ven, nebo oběma směry. Koule, které se překrývají, nemají mezi sebou stěnu.
Hráče, moby ani výbuchy zvenčí nezastaví.

Napájej ho zdrojem nebo energetickým rozhraním vedle něj. Vybraný do skupiny turretu se otáčí s ním a bere energii
od jeho řídicího bloku.

**Vlastní tvar.** Postav ho z jednoho druhu bloku, klikni vrtačkou na vysílač a pak na jeden z bloků: všechny stejné,
které se ho dotýkají, i jen rohem, se stanou štítem a zmizí. Mezery zůstanou otevřené a funguje i plochá stěna.
Vrtačkou na vysílač bloky dostaneš zpátky.

Zničený vysílač si nechá poloměr, směr i tvar. Každá zastavená střela stojí energii. Štít, kterému došla, zůstane
chvíli vypnutý; kolik sekund, říká `shield_cooldown` v `config/astrafabrica.json` (10).
