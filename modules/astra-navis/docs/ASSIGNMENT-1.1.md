# Version 1.1.0: assignment 0.2

What Astra Navis owns in the assignment (the assignment itself is not committed). The numbers are the
assignment's; the names are proposals until registered.

## Content

| Done | Number | Name | Kind | Registry name and notes |
| --- | --- | --- | --- | --- |
| yes | s14 | Caelium Ore | ore | caelium_ore |
| yes | s17 | Gravitite | material | gravitite |
| yes | s18 | Phase Salt | material | phase_salt |
| yes | s19 | Raw Unobtanium | material | raw_unobtanium |
| yes | s20 | Origin Seed | material | origin_seed |
| yes | s21 | Meteoric Nickel | material | meteoric_nickel |
| yes | s24 | Void Geode | material | void_geode |
| yes | f06 | Lift Fluid | fluid | lift_fluid |
| yes | f07 | Phase Coolant | fluid | phase_coolant |
| yes | f08 | Void Condensate | fluid | void_condensate, flowing_void_condensate (Fabrica's stellar generator takes these names) |
| yes | p22 | Caelium Ingot | part | caelium_ingot |
| yes | p23 | Lift Chamber | part | lift_chamber (Fabrica offers it as a research prototype, weight 50) |
| yes | p31 | Hull Segment | part | hull_segment |
| yes | p34 | Gravity Lattice | part | gravity_lattice |
| yes | p35 | Phase Coupler | part | phase_coupler |
| yes | p36 | Unobtanium Ingot | part | unobtanium_ingot |
| yes | p37 | Singularity Anchor | part | singularity_anchor |
| yes | p38 | Meteor Alloy | part | meteor_alloy |
| yes | p41 | Void Prism | part | void_prism |
| yes | p42 | City Bearing | part | city_bearing |
| yes | p44 | Drive Segment | part | drive_segment |
| yes | p46 | Jump Circuit | part | jump_circuit |
| yes | p57 | Inertial Damper | part | inertial_damper |
| yes | p58 | Superdense Plate | part | superdense_plate |
| yes | p60 | Flight Recorder | part | flight_recorder (registered) |
| yes | b20 | Ship Helm | block | helm, new recipe |
| yes | b21 | Ion Thruster | block | engine, with the recipe of the Ion Thruster (research prototype in Fabrica, weight 10) |
| yes | b22 | Ship Power Bank | block | ship_power_bank; keeps the charge when the ship is set down |
| covered | b24 | Deflector | block | Fabrica's shield block does it |
| covered | b25 | Pulse Cannon | block | Fabrica's turret blocks do it |
| covered | b26 | Autopilot | block | part of the helm |
| yes | b27 | Orbital Drive | block | travel_drive, with the recipe of the Orbital Drive |
| yes | b28 | Gravity Engine | card | strength_card_5: an engine with this card, not a block of its own |
| no | b29 | Phase Relay | block | phase_relay: 100 kFE a signal between own terminals (vyzkum.md); what a terminal is, is open |
| yes | b30 | City Lift Engine | card | strength_card_6: an engine with this card, not a block of its own |
| partly | b31 | City Helm | block | part of helm, the only helm: Fabrica's property rules are asked for assembling, driving, calling and travel; the owner's consent for another heir is open |
| yes | b34 | Shield Projector | card | ship_shield_card: an energy shield of Fabrica with this card, on the ground and aboard; not a block of its own |
| yes | b40 | Jump Beacon | block | jump_beacon: ships of its owner arrive above it when travelling within 512 blocks, their compass calls them to it |

## Behaviour

- [x] An ordinary ship needs only energy, a helm and thrust, and flies in an atmosphere.
- [ ] Travel between worlds through an optional adapter: Mundis confirms the destination, Navis owns the move;
  cabin, reserve for the way back and target space are checked, and a restart never doubles a ship.
- [ ] Repairing an abandoned city and building one anew follow the same rules; protected blocks, public gates and
  land without permission are refused; adapters for moving particular blocks.
- [ ] A ship with AE2 or Mekanism networks refuses to start with a list of what cannot be moved.
- [ ] Mass limit and number of engines are data of a profile.
- [ ] Ancient helms need the pilot's gene; a lost profile in flight still allows a safe landing.
- [ ] Tests: the first ship before asteroid mining, a move with two players, a break during a move, the way back,
  a pilot losing permission, trying to assemble Aetheris; large ships measured on a dedicated server.

## Beside the table of content

- [x] Research fields Orbital physics (cards Q, R) and Megastructures (S, T), which Fabrica leaves to this mod.
- [x] Substitute recipes at the crafting table for the seven raw materials, `recipe/substitute/`; their inputs and
  amounts are this mod's proposal, not the assignment's. A pack that places the materials removes them.
- [x] A game test that everything of the mod can be reached from the game's own things.
- [ ] Templates of veins and crystal growth, off until a pack turns them on (the assignment allows them; Mundis places
  the materials in the planets). The origin seed growing back belongs with them.
- [ ] Windows of Fabrica's machines draw the three fluids of this mod grey-blue; their own colour needs a change there.
