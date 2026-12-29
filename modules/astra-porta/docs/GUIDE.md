# Astra Porta player guide

On NeoForge with GuideME installed, craft a book with an iron ingot to read this in the game. Numbers are the defaults; a server can change them. Written from the code and the automated tests: the screens and
messages have not yet been checked by a person in a game.

**Astra Porta needs Astra Fabrica** installed beside it, on the server and on the client.

## In short

Astra Porta adds gates that you build yourself in any shape. Each gate has a 7-character address. Give the gate energy,
dial another gate's address and walk through. A connection goes **one way**, from the gate that dialed to the
destination.

## Your first gate

1. Build a closed, flat ring around an opening, standing or lying: exactly **1 Portal Core** and **8 Portal Nodes**, the
   rest Portal Frame or Portal Interface. Corners do not count, so the smallest openings (2×3 and 1×4) take 10 blocks.
   The opening must be empty. At most 64 blocks across, 2048 blocks of opening, 512 construction blocks.

   **Every Node must share a side with the opening.** A Node touching it only by a corner, or hidden behind a Frame,
   does not count, and the gate is refused for a wrong number of nodes. The same holds for the Core and Interfaces.

2. Connect a cable or generator of another mod to the Core or a Portal Interface.
3. Place a **Dialing Console** within 16 blocks of the Core and use it. With several gates in range, sneak and use it to
   pair the next one.
4. Use the Core of the *other* gate to read its address, type it into your console and dial. Dialing takes about two
   seconds a character.
5. Walk through. The connection closes after 60 seconds without use and at the latest after 300 seconds.

## Typing and copying addresses

In the Dialing Console and the Portal Tablet just type on your computer keyboard. Small and capital letters both work
and are written as capitals; the digit row writes digits on every layout, also the Czech one. **Enter** dials,
**Ctrl+V** replaces the field with a copied address. On the tablet, keys go to the name field while you type in it.

Click a gate's address (on the *Info* page of the Core, at the top of the console and the tablet) to copy it.

## The devices

| Device | What it does |
| --- | --- |
| Portal Core | The heart of the gate. Holds the address, energy and modules. Pages: modules, look, access, state. It does not dial. |
| Dialing Console | Dials and disconnects. Anyone who may use the gate may use it. |
| Portal Tablet | Dials, shows the gate, switches the shield, sends keys, keeps an address book. Reaches gates within 32 blocks. While held, blue sparks mark the gate it will open on. |
| Gate Battery | Holds 8 million FE and takes and gives 4,096 FE per tick. It fills a Portal Core or Interface it touches, and keeps its energy when mined. It makes no energy of its own. |
| Portal Interface | Part of the ring. Takes energy; a comparator reads 15 while connected; redstone power closes the outgoing connection; lets machines dial with an Automation Module. |

With AE2 (NeoForge only), put the tablet into a Wireless Access Point to control gates near that access point.

## Energy

The dialing gate pays: at least 2 million FE per opening, plus the distance (100 FE per block, 1 million per dimension
unit) and a little for size, then an upkeep every second. Half of the spent energy arrives in the destination's storage,
so an empty gate can slowly fill up for the way back. **It is not automatic that you can return**: check that the other
side has energy.

A Core stores 50 million FE and takes 1 million FE per tick.

**For testing:** any endless source of another mod will do, such as the *Creative Energy Source* of
[Astra Fabrica](../../astra-fabrica/README.md), put against the Core or a Portal Interface.

## Modules

Put them into the Core's 8 slots, or use the module on the Core. Modules other than capacitors, Input, Efficiency,
Range and Shield Capacitor go in once. A capacitor cannot be taken out while its energy would not fit.

| Module | Effect |
| --- | --- |
| Capacitors: Basic, Advanced, Elite, Ultimate, Singular | +100 million, 1, 10, 100 billion, 1 trillion FE storage |
| Input Upgrade | +10 million FE per tick of input |
| Efficiency Upgrade | saves 10 % of the cost |
| Shield Module | lets this gate raise a shield against whoever comes to it |
| Shield Capacitor | +50 million FE of shield storage |
| Destination Scanner | warns of dangers at the other end of your connection |
| Range Upgrade | +32 blocks of tablet range, up to 512 |
| Wireless Module | the owner and allowed players reach the gate with a tablet from anywhere |
| Security Module | keeps a log of refused requests and incoming connections |
| Automation Module | machines may dial and close through the Portal Interface |
| Portal Vision Module | shows the destination in the opening, if a supported view mod is installed (not on Forge) |
| Memory Module | the console offers the last destinations again |
| Zero Point Module | the gate gathers 100 FE a second by itself; only from gates of the world |

Every gate of the world comes with a **Zero Point Module**. It charges its gate whether or not anybody is near: real
time is counted, also while the server is off. It gathers about 17 million FE in two days, enough for a trip to the
Nether, and fills a basic store of 50 million in about six days. The server setting `energy.zeroPointPerSecond` changes
the rate. It cannot be crafted. Take it out and it charges whichever Core you put it in.

## Who may use your gate

The player who first places the Core owns it. Strangers cannot use your gate's console or tablet until you make it
public on the *Access* page. There you can also allow single players; they can dial, close, scout and work the shield,
but not change the settings. Anyone who knows your address can dial **to** your gate: the address is your first secret,
the shield your protection.

## Shield and keys

A gate with a Shield Module can block arrivals. The barrier stands at the *dialing* side, powered from the destination,
which holds 10 million FE for it and spends 100 000 FE a second and 50 000 per impact. Set how much power goes to the
shield on the Core, switch it on the tablet. To let a friend in, create a key card on the *Access* page. Use the card
while holding a tablet in your other hand to load the key, or use it on your own Core; after dialing, send the key from
the tablet. Success switches the shield off for everyone.

## Finding addresses

Scrolls, journals, data crystals and address fragments turn up in chests, by fishing and by archaeology. Use one to read
it. Collect every part of a fragmented address, then use any of them. Some writings hide the address in a puzzle. Rare
ruins in the Overworld, Nether and End hold a gate with a console and a chest.

## A Core

There are two ways to a Core. A **Damaged Portal Core** lies in one of four chests of the gate ruins; repaired with
rare things on a crafting table it is a new Core with its own address. Later, Astra Fabrica's Molecular Fabricator
builds a new one with the technology card L, which the Research Laboratory finds.

A destination of a data pack can ask a property of the player (`"property": "mod:name"` in its file), which another
mod gives out. Only a player who has it can dial there; machines cannot, unless the server allows it
(`connections.automationDialsProtected`). Without a mod that gives the property, nobody has it.

## The emergency return

Where the server offers it (`connections.emergencyReturn`, off by default), `/astraporta return` brings you back beside
the gate you last went through. It dials nothing and tells no address. When that gate is gone, broken or shielded
against you, you come to your own spawn point.

A server can also switch off finished gates (`generated.gates`; the ruins and their chests stay) and each way writings
are found: `found.inLoot`, `found.byFishing`, `found.byArchaeology`.

## Moving a gate

Mine the Core and place it in a new ring. **The address, energy and modules come with it.** The Core always drops;
**frame and nodes drop only with Silk Touch**. A player's Core lying on the ground does not despawn or burn; only the
void destroys it. A gate without its Core or with a broken ring is simply unavailable until you repair it.

A Core exists once. A copy made by creative mode or another tool does nothing while the original stands.

## Gates of the world

Ruins and other generated gates belong to the world. Every dimension also has at least one such gate, though the game
does not yet tell you the address of the default one. You may use
them, rebuild them or carry their Core away (only within the same dimension). But if such a gate is **broken when
someone dials it**, the world builds it again at its original place:

- blocks in the way of the ring and the opening are overwritten, nothing around them,
- the old Core you carried away stops working: its tooltip says so, and placing it makes it disappear,
- a claim protecting any of those blocks stops the rebuild (on Fabric and Forge this check sees only some claims).

So do not build your home on a ruin you took apart.

## Toughness

Frame, node, Core and interface are about as hard as obsidian, resist explosions, and the Wither and the dragon cannot
destroy them. Theft by players is stopped by your claim mod, not by the gate.

## Looks

On the Core's *Look* page three slots set the look of the whole gate: ring, locks (nodes) and lit locks. Drag a block
onto a slot from your inventory, or from JEI on NeoForge; nothing is used up. Only full blocks work. Click a slot empty-handed to clear it.
The *Colour (hex)* field takes a colour such as `FF8800` and tints the gate's blocks while connected.

Seen through water or glass standing in front of the gate, its surface is not drawn.

Use a full block on a ring block to borrow its look. With glowstone dust in your other hand you set the look used while
connected. Astra Fabrica draws the borrowed looks. Sneak and use with an empty hand to undo. Water colour, tint, light and particles are on the Core's *Look*
page.

## Messages you may see

| Message | What to do |
| --- | --- |
| No gate answers | check the address |
| The construction is not a complete gate | at either end: count the nodes, look for a gap or a second Core |
| Something blocks the opening | clear it, at both ends |
| Not enough energy | charge the dialing gate or add capacitors |
| The gate is busy | wait; each gate holds one connection |
| No room on the other side | the destination exit is too small or obstructed |
| A player must come through first | only then can the destination side close the connection |
| This Core is no longer valid | its gate was rebuilt with a new Core |
| This Core is a copy | the original holds the address |
| The gate is not available | the other gate has no Core in place or cannot be loaded |
| The gate cannot be made again: the place is protected | a claim covers the ruin's original place |
| This Core works only in the dimension its gate was made in | take it back there |
| This Core works only where the world put it | the server does not let such Cores move |
| This gate cannot be changed | the server protects gates of the world |
| Checking where this Core's gate was | try again in a moment |

## For server owners

`config/astraporta-synced.toml` (file name on NeoForge) holds the limits, costs and ranges. Under `[generated]`,
`breakable`, `coreMovable` and `editable` (1 = allowed) restrict what players do with gates of the world. With all on,
players can mine such a gate's ring with Silk Touch, dial it to have it rebuilt and repeat; set `breakable` or
`editable` to 0 to prevent that. Operators read figures with `/astraporta stats`. Operators and
players in creative list the addresses of the gates of every dimension with `/astraporta addresses` (click an address
to copy it); gates built by players are not listed. A pack keeps entity types out of gates
with the entity type tag `astraporta:no_travel`.

## Recipes

Rows of the crafting grid are separated by `/`; `.` is an empty slot. The Logic Board and the Power Cell are Astra
Fabrica's parts, crafted from the game's own materials; the Logic Board needs Nether quartz.
The Horizon mod has no Astra Fabrica, so its Node and Console keep their earlier recipes (`GRG / RFR / GRG` with
gold ingot, redstone and Portal Frame; `QGQ / RFR / III` with quartz, glass pane, redstone, Portal Frame and iron
ingot). Its Core keeps the recipe `DED / EBE / DED` (diamond, ender eye, iron block); the Damaged Core, the
Stabilizer and the Battery are not in the Horizon mod.

| Item | Grid | Key |
| --- | --- | --- |
| Portal Frame ×8 | `OIO / G.R / OIO` | O obsidian, I iron ingot, G glass, R redstone |
| Portal Node ×2 | `.A. / OLO / .R.` | A amethyst shard, O obsidian, L Logic Board, R redstone |
| Portal Core, repaired | any order | 1 Damaged Portal Core, 2 end rods, 2 sculk shriekers, 1 nether star, 1 netherite ingot, 1 dragon's breath (the bottle comes back) |
| Portal Core, new | Molecular Fabricator, card L, 1,000 FE/t for 25 s | 4 Spatial Plates, 2 Resonance Matrices, 2 Gate Stabilizers, 1 Containment Ring, 1 Navigation Processor, 1 nether star, 1,000 mB Resonant Fluid |
| Gate Stabilizer ×2 | Molecular Fabricator, card K, 240 FE/t for 7 s | 1 Spatial Plate, 1 Resonance Matrix, 1 end rod |
| Gate Battery | Molecular Fabricator, card A, 120 FE/t for 7 s | 4 Power Relays, 1 Reinforced Frame, 2 Power Cells |
| Dialing Console | `.G. / LEP` | G glass, L Logic Board, E ender pearl, P Power Cell |
| Portal Interface | `CRC / RFR / CRC` | C copper ingot, R redstone, F Portal Frame |
| Portal Tablet | `IGI / RER / III` | I iron ingot, G glass pane, R redstone, E ender eye |
| Basic Capacitor | `CRC / RIR / CRC` | C copper ingot, R redstone, I iron block |
| Advanced Capacitor | `MCM / CRC / MCM` | M gold ingot, C Basic Capacitor, R redstone block |
| Elite Capacitor | `MCM / CRC / MCM` | M diamond, C Advanced Capacitor, R redstone block |
| Ultimate Capacitor | `MCM / CRC / MCM` | M netherite ingot, C Elite Capacitor, R redstone block |
| Singular Capacitor | `MCM / CRC / MCM` | M nether star, C Ultimate Capacitor, R redstone block |
| Input Upgrade | `CCC / RGR / CCC` | C copper ingot, R redstone, G gold ingot |
| Efficiency Upgrade | `LRL / RDR / LRL` | L lapis lazuli, R redstone, D diamond |
| Shield Module | `DAD / ASA / DAD` | D diamond, A amethyst shard, S shield |
| Shield Capacitor | `ACA / CRC / ACA` | A amethyst shard, C copper ingot, R redstone block |
| Destination Scanner | `IAI / AEA / IAI` | I iron ingot, A amethyst shard, E ender eye |
| Range Upgrade | `.P. / CRC / CCC` | P ender pearl, C copper ingot, R redstone |
| Wireless Module | `IPI / REI / IPI` | I iron ingot, P ender pearl, R redstone, E ender eye |
| Security Module | `ILI / RDR / ILI` | I iron ingot, L lapis lazuli, R redstone, D diamond |
| Automation Module | `CRC / RQR / CRC` | C copper ingot, R redstone, Q quartz |
| Portal Vision Module | `IGI / REP / IGI` | I iron ingot, G glass pane, R redstone, E ender eye, P ender pearl |
| Memory Module | `ILI / RBR / ILI` | I iron ingot, L lapis lazuli, R redstone, B book |
