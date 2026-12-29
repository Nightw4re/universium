---
navigation:
  title: Moving parts
  icon: astrafabrica:motion_controller
  position: 50
item_ids:
  - astrafabrica:motion_controller
  - astrafabrica:assembly_drill
  - astrafabrica:motion_receiver
---

# Moving parts

<Row>
  <BlockImage id="astrafabrica:motion_controller" scale="4" />
  <ItemImage id="astrafabrica:assembly_drill" scale="4" />
</Row>

Doors and hatches built of your own blocks. Each group shifts, or hides into blocks next to it.

1. Place a Motion Controller and use it with the Assembly Drill to choose it.
2. Use blocks to add them to its group. Use one again to take it out.
3. Sneak and use a block to mark it; see Hiding and replacing below.
4. Sneak and use the air to pick boxes by two corners instead; sneak at the second corner to take a box out.
5. Use the controller again to let it go.

## Moving

- Use the controller with an empty hand to open its settings: the group, the kind of movement, the direction, the
  distance or angle, the delay, the speed, the slat thickness and whether the signal switches or holds. While they are
  open you see where the groups would end; what is in the way shows red.
- A redstone signal that comes on, as of a button, opens the group; the next one closes it.
- A shifting group goes only into air or marked blocks. It waits while somebody stands in the way.
- It moves four blocks a second; the way is free once it has arrived. A signal on the way turns it back. Its blocks may be up to 64 blocks from the controller.
- It does not go when something would lose its hold, such as a torch on the door or a button whose wall stays.

While you hold the drill, yellow dots show the group and blue dots the marked blocks. Only who placed a controller,
and operators, can change it. A group holds up to 4096 blocks; server owners change that as `largest_group` in
`config/astrafabrica.json`.

Blocks that cannot move: those that keep data or items, unbreakable ones, fluids and waterlogged blocks, falling
blocks, doors, beds, tall plants and blocks that hang on others. Buttons and levers can.

<RecipeFor id="astrafabrica:motion_controller" />

**Assembly Drill** (fabricator, card N): 1 × Reinforced Frame, 1 × Control Servo, 1 × Power Cell, 1 × Prism Chip → 1.

## Hiding and replacing

Choose hiding in the settings. Sneak and use the drill on the blocks the group is to go into, such as the floor under a door. Every part of the door needs one straight ahead.

A shifting group goes only into air, unless you mark the blocks in its way the same way: those give way while it is open and come back when it closes.

## More groups

A controller has up to eight groups, such as the two halves of a double door. With the controller chosen, sneak and use it again with the drill to go to the next group. All of them move on one signal; if one cannot, none does.

## Telescopes

A third kind, after shifting and hiding, slides the group into itself: all its rows set off together towards the row at the end, and each stands once it gets there, as the plates of a sliding gate. Mark blocks beyond that end and the whole gate goes on into them.

## Turning

The fourth kind turns the group about a hinge: mark one block with the drill, it may be one of the group. An upright way of the group opens a door, up to one side and down to the other; a level way raises a ramp. The angle in the settings is a quarter or a half turn. The way the group swings must be clear; what is in it shows red.

## Spinning

The fifth kind goes round about its hinge while there is a signal: a radar, a fan, a wheel. The blocks stay where they are and only look as if they turned, so nothing is pushed. Without the signal it slows down and ends as it started.

## Drill energy

The drill holds 10,000 FE and every use that picks something takes 100; in creative it is free. Use it on an energy
interface or a creative energy source to charge it, when nothing is being picked.

## Motion Receiver

Picked blocks have to hang together with the controller: each touches it, or another picked block that leads to it, face
to face. A part that stands apart needs a motion receiver in it or beside it.

<RecipeFor id="astrafabrica:motion_receiver" />
