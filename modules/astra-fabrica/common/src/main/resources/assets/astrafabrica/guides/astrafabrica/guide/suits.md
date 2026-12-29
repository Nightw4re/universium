---
navigation:
  title: Suits
  icon: astrafabrica:expedition_suit
  position: 12
item_ids:
  - astrafabrica:portable_respirator
  - astrafabrica:thermal_mantle
  - astrafabrica:shielded_suit
  - astrafabrica:flight_suit
  - astrafabrica:expedition_suit
  - astrafabrica:hull_seal
---

# Protective Suits

The respirator is worn on the head, the rest on the chest. New pieces are full.

| Piece | Air | Warmth | Vacuum |
|---|---|---|---|
| Respirator | 10 minutes | – | no |
| Thermal Mantle | – | 120 kFE, 10 FE/t | no |
| Shielded Suit | 10 minutes | 120 kFE | no |
| Unsealed Flight Suit | – | – | no |
| Expedition Suit | 30 minutes | 360 kFE | yes |

Air fills again by itself where it can be breathed, also in a room with an oxygen generator. Energy is put back by using the suit in hand, sneaking, on an Energy Interface or the creative source. The bar on the icon shows what is lowest.

A vacuum is a place without air where neither respirator nor shielded suit is enough. It is set in `config/astrafabrica.json` (`"vacuum": true` for a dimension or biome) or by a data pack.

## Portable Respirator

<ItemImage id="astrafabrica:portable_respirator" scale="2" />

1 × Pressure Vessel, 2 × Sealed Gasket, 1 × Copper Coil, 1 × Power Cell → 1 (fabricator, card A).

## Thermal Mantle

<ItemImage id="astrafabrica:thermal_mantle" scale="2" />

3 × Leather, 2 × Thermal Cell, 1 × Structural Plate → 1 (fabricator, card A).

## Shielded Suit

<ItemImage id="astrafabrica:shielded_suit" scale="2" />

1 × Thermal Mantle, 4 × Shielding Plate, 1 × Sealed Gasket, 1 × Portable Respirator → 1 (fabricator, card E).

## Unsealed Flight Suit

<ItemImage id="astrafabrica:flight_suit" scale="2" />

4 × Trinium Plate, 1 × Pressure Vessel, 2 × Sealed Gasket, 4 × Leather → 1 (fabricator, card E).

## Expedition Suit

<ItemImage id="astrafabrica:expedition_suit" scale="2" />

1 × Unsealed Flight Suit, 1 × Shielded Suit, 4 × Hull Seal, 1 × Oxygen Membrane → 1 (fabricator, card H).

## Hull Seal

<ItemImage id="astrafabrica:hull_seal" scale="2" />

2 × Sealed Gasket, 1 × Oxygen Membrane, 250 mB Dielectric Resin → 8 (fabricator, card H).

