# Unfinished work

Recorded on 2026-12-25, after the first version of creatures (`config/additum/entities`).

## Creatures

- Models from `.glb` files. A creature can only look like an entity, block or item of the game or of another mod.
  This is the main gap, since own models are what Additum is for.
- Only the swing of an arm is drawn: a look with an attack animation of its own, such as an iron golem, keeps still.
- From the Vitae mod, not carried over: dialogue, intro and death animations, health and summon locks, turning friendly
  on defeat, spawning in structures, KubeJS and external spells.
- A creature summoned with `/summon` takes its hostile or friendly kind from the command, not from its file.

## What has not been tried

- Nobody has looked at creatures in the game. The client smoke test only checks that they are drawn without errors.
- A dedicated server with a connected player: creative tab eggs and translated names after the download.
- Natural spawning over a long time, in the Nether and in the End; only the search for a floor is tested.
- Minecraft versions and loaders other than NeoForge 26.3.
