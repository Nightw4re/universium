---
navigation:
  title: Moving parts
  icon: astrafabrica:motion_controller
  position: 50
item_ids:
  - astrafabrica:motion_controller
  - astrafabrica:assembly_drill
---

# Moving parts

<Row>
  <BlockImage id="astrafabrica:motion_controller" scale="4" />
  <ItemImage id="astrafabrica:assembly_drill" scale="4" />
</Row>

Doors and hatches built of your own blocks. So far one group shifts into free space.

1. Place a Motion Controller and use it with the Assembly Drill to choose it.
2. Use blocks to add them to its group. Use one again to take it out.
3. Sneak and use a block to mark where the group will hide.
4. Sneak and use the air to pick boxes by two corners instead; sneak at the second corner to take a box out.
5. Use the controller again to let it go.

## Moving

- Use the controller with an empty hand to turn the way the group goes; sneaking adds to the distance, up to 32
  (`largest_move` in the config).
- A redstone signal that comes on, as of a button, opens the group; the next one closes it.
- It goes only into air. It waits while somebody stands in the way.
- It moves four blocks a second; the way is free once it has arrived. A signal on the way turns it back. Its blocks may be up to 64 blocks from the controller.
- It does not go when something would lose its hold, such as a torch on the door or a button whose wall stays.

While you hold the drill, yellow dots show the group and blue dots the hiding places. Only who placed a controller,
and operators, can change it. A group holds up to 4096 blocks; server owners change that as `largest_group` in
`config/astrafabrica.json`.

Blocks that cannot move: those that keep data or items, unbreakable ones, fluids and waterlogged blocks, falling
blocks, doors, beds, tall plants and blocks that hang on others. Buttons and levers can.

<RecipeFor id="astrafabrica:motion_controller" />

<RecipeFor id="astrafabrica:assembly_drill" />
