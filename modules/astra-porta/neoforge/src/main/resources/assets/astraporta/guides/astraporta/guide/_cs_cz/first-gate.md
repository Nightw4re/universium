---
navigation:
  title: "První brána"
  icon: astraporta:portal_frame
  position: 1
  parent: index.md
item_ids:
  - astraporta:portal_frame
  - astraporta:portal_node
  - astraporta:portal_core
---

# První brána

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

1. Postav uzavřený rovinný rámeček kolem otvoru, svisle nebo vodorovně: právě **1 Portal Core** a **8 Portal Node**,
   zbytek Portal Frame nebo Portal Interface. Rohy se nepočítají. Nejmenší otvory jsou 2x3 a 1x4.

   **Každý Portal Node musí sousedit s otvorem stranou.** Uzel, který se otvoru dotýká jen rohem nebo je schovaný za
   rámem, se nepočítá a brána hlásí špatný počet uzlů. Totéž platí pro Core a Interface.

2. Otvor nech prázdný. Nejvýš 64 bloků napříč, 2048 bloků otvoru a 512 stavebních bloků.
3. Ke Core nebo Interface připoj kabel či generátor.
4. Do 16 bloků polož Dialing Console a použij ji. Se shiftem spáruje další bránu v dosahu.
5. Na Core druhé brány si přečti adresu, zadej ji do své konzole a vytoč (asi dvě sekundy na znak).
6. Projdi. Spojení se zavře po 60 sekundách bez použití, nejpozději po 300.

<RecipeFor id="astraporta:portal_core" />

<RecipeFor id="astraporta:portal_node" />

<RecipeFor id="astraporta:portal_frame" />

<RecipeFor id="astraporta:dialing_console" />
