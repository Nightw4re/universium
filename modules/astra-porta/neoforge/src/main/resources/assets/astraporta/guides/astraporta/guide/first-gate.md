---
navigation:
  title: "Your first gate"
  icon: astraporta:portal_frame
  position: 1
  parent: index.md
item_ids:
  - astraporta:portal_frame
  - astraporta:portal_node
  - astraporta:portal_core
---

# Your first gate

<GameScene zoom="4" interactive={true}>
  <Block x="1" y="0" id="astraporta:portal_core" />
  <Block x="2" y="0" id="astraporta:portal_node" />
  <Block x="0" y="1" id="astraporta:portal_node" />
  <Block x="0" y="2" id="astraporta:portal_node" />
  <Block x="0" y="3" id="astraporta:portal_node" />
  <Block x="3" y="1" id="astraporta:portal_node" />
  <Block x="3" y="2" id="astraporta:portal_node" />
  <Block x="3" y="3" id="astraporta:portal_node" />
  <Block x="1" y="4" id="astraporta:portal_node" />
  <Block x="2" y="4" id="astraporta:portal_frame" />
  <Block x="5" y="0" id="astraporta:dialing_console" />
  <IsometricCamera yaw="200" pitch="20" />
</GameScene>

1. Build a closed, flat ring around an opening, standing or lying: exactly **1 Portal Core** and **8 Portal Nodes**, the
   rest Portal Frame or Portal Interface. Corners do not count. The smallest openings are 2x3 and 1x4.

   **Every Node must share a side with the opening.** A Node touching it only by a corner, or hidden behind a Frame,
   does not count, and the gate is refused for a wrong number of nodes. The same holds for the Core and Interfaces.

2. Keep the opening empty. At most 64 blocks across, 2048 blocks of opening and 512 construction blocks.
3. Connect a cable or generator to the Core or an Interface.
4. Place a Dialing Console within 16 blocks and use it. Sneak and use it to pair the next gate in range.
5. Use the Core of the other gate to read its address, type it into your console and dial (about two seconds a
   character).
6. Walk through. The connection closes after 60 seconds without use, at the latest after 300.

<RecipeFor id="astraporta:portal_core" />

<RecipeFor id="astraporta:portal_node" />

<RecipeFor id="astraporta:portal_frame" />

<RecipeFor id="astraporta:dialing_console" />
