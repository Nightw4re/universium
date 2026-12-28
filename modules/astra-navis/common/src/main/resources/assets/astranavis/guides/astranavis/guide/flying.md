---
navigation:
  title: Flying
  icon: astranavis:travel_drive
  position: 30
---

# Flying

| At the helm | Does |
| --- | --- |
| <KeyBind id="key.forward" /> <KeyBind id="key.back" /> | drive ahead and back |
| <KeyBind id="key.left" /> <KeyBind id="key.right" /> | turn |
| <KeyBind id="key.jump" /> | climb |
| <KeyBind id="key.sprint" /> | sink |
| <KeyBind id="key.sneak" /> | get up |
| <KeyBind id="key.astranavis.fire" /> | fire the cannons |
| <KeyBind id="key.astranavis.travel" /> | charge the travel drive |

In third person (<KeyBind id="key.togglePerspective" />) the camera at the helm shows the whole ship. A very large ship fits whole only with a long render distance.

You can stand and walk on the ship while it flies. Other creatures fall through it.

If you leave the game while aboard, you come back to the same place on the ship, wherever it is by then. If the ship is
gone, you appear where you would respawn.

What is in chests and on signs travels with the ship. Blocks aboard work while it flies: containers
and machines open, and doors, levers and buttons move. Beds and signs do not.
A machine's window shows what the ship gives it: energy and shield charge are those of the whole ship. The radius
and cards of an energy shield change nothing aboard; the signal setting and redstone switch it as on the ground.

## Autopilot

At the helm <KeyBind id="key.astranavis.autopilot" /> passes on: hold the speed, heading and height you have; then
land below; then you steer again. Press any steering key to take over. It climbs over what it sees ahead.

## Stopping

At the helm <KeyBind id="key.astranavis.stop" /> brakes the ship in every direction until it stands, in space too and
without a stabiliser. It needs power and engines; pressing a steering key ends it. For a ship that stops by itself when
you let go, fit a [stabiliser](block-stabiliser.md): with a strength card it stops it at once, without one only slowly.

## Calling your ship

Hold the [ship compass](#the-ship-compass) of a ship you built and press <KeyBind id="key.astranavis.recall" />. It
flies to you and sets down beside you, if nobody is at its helm and it is in your dimension. A ship built before this is yours once you take its compass at the helm. It needs power,
upright engines and an engine pointing ahead. It can hit what it cannot see: tunnels and caves are not for it.

## Exhaust, shields and settings

Working engines blow flame and smoke the other way than they push. Shields show as a ball of dots when struck: blue
when full, through yellow to red when nearly gone. <KeyBind id="key.astranavis.settings" /> opens the settings, where
both can be changed or switched off.

## The ship compass

Use an ordinary compass on a ship. Its needle then points at that ship, and while you hold it you read how far it is
and how much higher. Take one along: it is the way back to a ship that flew off without you.

## The display and the view

Seated at the helm, the top left corner shows energy (stored, made and used a second), height, speed, how hard the
upright engines work, shields, air, the travel charge, cannons and parts lost. Yellow is worth a look, red is wrong.
<KeyBind id="key.astranavis.hud" /> hides it.

In third person, <KeyBind id="key.astranavis.camera" /> changes how the view turns: free, always behind the ship, or
free and back behind after the mouse rests. The choice is remembered.

## Speed

On a planet no ship goes faster than 50 blocks a second, faster than an elytra with rockets; in space better engines go beyond, see [Upgrade cards](upgrades.md). Climbing and sinking go up to 40,
the more strength the upright engines have to spare the faster; a ship that barely lifts itself does about 5. Engines
speed a ship up by no more than 15 blocks a second each second. Nothing slows a sinking
ship near the ground: let go in time, or let the shields take it. Autopilots always climb and sink slowly.

## Crashing

Hitting something at speed breaks blocks off the side that struck. Shields take it first; a gentle landing does nothing.

An energy shield of Astra Fabrica set to keep mobs or players out stops ships too, and
loses them nothing but their speed. It pays for every push, so a pilot who keeps at it drains its supply.
