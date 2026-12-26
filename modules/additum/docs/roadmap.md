# Unfinished work

Recorded on 2026-12-25, after the first version of creatures (`config/additum/entities`).

## Creatures

Updated on 2026-12-26.

- No attack animation for a `.glb` model. Only the swing of an arm is drawn: a look with an attack animation of its
  own, such as an iron golem, keeps still.
- Equipment is not drawn on a `.glb`, companion or block look.
- From the Vitae mod, not carried over: dialogue, intro and death animations, health and summon locks, turning friendly
  on defeat, spawning in structures, KubeJS and external spells. Which of them are wanted is not decided.

## What has not been tried

- Nobody has looked at creatures in the game: size, facing, animations and held items. The client smoke test only
  checks that they are drawn without errors, `.glb` models included when `run/smoke` has them and MCglTF.
- A dedicated server with a connected player: creative tab eggs, translated names and creature models after the
  download.
- Natural spawning over a long time, in the Nether and in the End; the client smoke test only checks that a creature
  appears in the overworld.
- Minecraft versions and loaders other than NeoForge 26.3.
