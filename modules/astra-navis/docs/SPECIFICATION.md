# Specification

A draft from the owner's description. Details and numbers are not decided yet.

## Required

1. Players build their own ships out of blocks, and the ships fly.
2. Ships move by physics.
3. Ships take configurable modules: engines, shields and weapons among them.
4. Ships carry things.
5. Ships fly through space and between planets.
6. The mod runs on Minecraft 26.3 and 26.4.1 (Java) and on Rust (Horizon).
7. An oxygen generator lets players breathe where they could not: on planets without breathable air, in space
   dimensions, also those of other mods, and under water. A kind of shield can hold the breathable air.
8. This is part of the mod and depends on no space mod. Compatibility with Ad Astra or Stellaris may follow if they
   reach these Minecraft versions.
9. These are spaceships. Modules such as a gyroscope and sensors stabilise a ship and make it easy to control.
10. The larger a ship, the slower it answers, unless more or better control modules make up for it.
11. The larger a ship, the more energy it takes to move it or hold it up. A ship is a structure, so it can carry its own
    generators.
12. It has to be possible to fly builds as large as whole flying cities, gardens and water included (see
    [large ships](LARGE-SHIPS.md)).
13. Ships are made better with blocks. How those blocks are crafted is decided later.
14. Running out of air works as under water, with its bubbles; space also freezes. Overworld, Nether and End stay as
    they are. Which dimensions and biomes lack air or warmth is set in a config.
15. Whoever is aboard stays aboard, also after leaving and joining while the ship has moved on. If the ship is no more,
    they appear at their spawn.
16. A ship is built and changed, never carried in an inventory. When it is destroyed, its blocks and the containers and
    things it carried are there to be taken.
17. A ship moves as its engines allow: more and larger ones at the sides turn it faster, it needs engines on both sides
    or in the middle to go straight, and upright ones to hang in the air. Without them it flies only by speed.

## Inspiration

Valkyrien Skies and similar mods. The owner would like to start from the libraries of
[Eureka](https://github.com/ValkyrienSkies/Eureka) and its
[unofficial port](https://github.com/BalloonKoala/valkyrien-skies-eureka-port). Their licences and platforms limit that,
see [Prior work](PRIOR-WORK.md). No code or assets have been taken yet.
