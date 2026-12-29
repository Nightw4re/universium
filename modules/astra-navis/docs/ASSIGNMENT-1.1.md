# Version 1.1.0: assignment 0.2

What Astra Navis owns in the assignment (the assignment itself is not committed). The numbers are the
assignment's; the names are proposals until registered.

## Content

| Done | Number | Name | Kind | Registry name and notes |
| --- | --- | --- | --- | --- |
| no | s14 | Caelium Ore | ore | caelium_ore |
| no | s17 | Gravitite | material | gravitite |
| no | s18 | Phase Salt | material | phase_salt |
| no | s19 | Raw Unobtanium | material | raw_unobtanium |
| no | s20 | Origin Seed | material | origin_seed |
| no | s21 | Meteoric Nickel | material | meteoric_nickel |
| no | s24 | Void Geode | material | void_geode |
| no | f06 | Lift Fluid | fluid | lift_fluid |
| no | f07 | Phase Coolant | fluid | phase_coolant |
| no | f08 | Void Condensate | fluid | void_condensate, flowing_void_condensate (Fabrica's stellar generator takes these names) |
| no | p22 | Caelium Ingot | part | caelium_ingot |
| no | p23 | Lift Chamber | part | lift_chamber (Fabrica offers it as a research prototype, weight 50) |
| no | p31 | Hull Segment | part | hull_segment |
| no | p34 | Gravity Lattice | part | gravity_lattice |
| no | p35 | Phase Coupler | part | phase_coupler |
| no | p36 | Unobtanium Ingot | part | unobtanium_ingot |
| no | p37 | Singularity Anchor | part | singularity_anchor |
| no | p38 | Meteor Alloy | part | meteor_alloy |
| no | p41 | Void Prism | part | void_prism |
| no | p42 | City Bearing | part | city_bearing |
| no | p44 | Drive Segment | part | drive_segment |
| no | p46 | Jump Circuit | part | jump_circuit |
| no | p57 | Inertial Damper | part | inertial_damper |
| no | p58 | Superdense Plate | part | superdense_plate |
| partly | p60 | Flight Recorder | part | flight_recorder (registered) |
| partly | b20 | Ship Helm | block | helm (registered; new recipe) |
| no | b21 | Ion Thruster | block | undecided: the current engine, or a new one (research prototype in Fabrica, weight 10) |
| no | b22 | Ship Power Bank | block | ship_power_bank |
| no | b24 | Deflector | block | undecided: ship shields are Fabrica's shield block now |
| no | b25 | Pulse Cannon | block | undecided: ship weapons are Fabrica's turret blocks now |
| no | b26 | Autopilot | block | undecided: the autopilot is part of the helm now |
| no | b27 | Orbital Drive | block | undecided: the current travel_drive, or a new one |
| no | b28 | Gravity Engine | block | gravity_engine |
| no | b29 | Phase Relay | block | phase_relay |
| no | b30 | City Lift Engine | block | city_lift_engine |
| no | b31 | City Helm | block | city_helm |
| no | b34 | Shield Projector | block | shield_projector |
| no | b40 | Jump Beacon | block | jump_beacon |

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
