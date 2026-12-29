---
navigation:
  title: "Předej tvar vysílači"
  icon: astrafabrica:assembly_drill
  position: 5
  parent: energy-shield.md
---

# Předej tvar vysílači

Vezmi do ruky <ItemLink id="astrafabrica:assembly_drill" />.

1. Se **Shiftem** s ní klikni na vysílač. Hlášení tě vyzve k výběru bloku.
2. Klikni s ní na **jeden** blok svého tvaru.

Všechny stejné bloky, které se ho dotýkají, zmizí. Teď jsou štítem a jiskry ukazují kde:

<GameScene zoom="3" interactive={true}>
  <Block id="astrafabrica:creative_energy_source" />
  <Block id="astrafabrica:energy_shield" y="1" />
  <BoxAnnotation min="-1 0 -3" max="0 1 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="-1 1 -3" max="0 2 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="-1 2 -3" max="0 3 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="0 0 -3" max="1 1 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="0 2 -3" max="1 3 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="1 0 -3" max="2 1 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="1 1 -3" max="2 2 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="1 2 -3" max="2 3 -2" color="#40d0ff">
    Část štítu: tady se střely zastaví
  </BoxAnnotation>
  <BoxAnnotation min="0 1 -3" max="1 2 -2" color="#ff4040">
    Díra zůstává otevřená
  </BoxAnnotation>
  <IsometricCamera yaw="45" pitch="30" />
</GameScene>

Dalším kliknutím vrtačkou na vysílač dostaneš bloky zpátky.
