---
navigation:
  title: "Give the shape to the emitter"
  icon: astrafabrica:assembly_drill
  position: 5
  parent: energy-shield.md
---

# Give the shape to the emitter

Hold the <ItemLink id="astrafabrica:assembly_drill" />.

1. **Sneak** and use it on the emitter. The message says to pick a block.
2. Use it on **one** block of your shape.

All of that kind that touch it vanish. They are the shield now, and sparks show where:

<GameScene zoom="3" interactive={true}>
  <Block id="astrafabrica:creative_energy_source" />
  <Block id="astrafabrica:energy_shield" y="1" />
  <BoxAnnotation min="-1 0 -3" max="0 1 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="-1 1 -3" max="0 2 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="-1 2 -3" max="0 3 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -3" max="1 1 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="0 2 -3" max="1 3 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="1 0 -3" max="2 1 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="1 1 -3" max="2 2 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="1 2 -3" max="2 3 -2" color="#40d0ff">
    A part of the shield: shots are stopped here
  </BoxAnnotation>
  <BoxAnnotation min="0 1 -3" max="1 2 -2" color="#ff4040">
    The hole stays open
  </BoxAnnotation>
  <IsometricCamera yaw="45" pitch="30" />
</GameScene>

Use the drill on the emitter again to get the blocks back.
