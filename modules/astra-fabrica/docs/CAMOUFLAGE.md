# Camouflage

A block in the block tag `astrafabrica:camouflage` can borrow the look of a full block. Another mod only adds its
blocks to the tag (`data/astrafabrica/tags/block/camouflage.json`, `"replace": false`, entries with
`"required": false` for an optional dependency).

- `camo/Camouflage`: looks by place in each level's saved data; a look is dropped when another block stands there.
  Clients get all looks of their dimension whenever they change.
- Client: a mixin on `RenderSectionRegion.getBlockState` gives the chunk mesher the borrowed state; another keeps the
  disguised block's block entity rendered.
- API: `api/Camouflages` (`look`, `set`, `rule` to veto a change).

Limits: shape, light and mining stay the real block's. Motion controllers refuse to move a disguised block. Sodium and
other replacements of the chunk mesher are not handled. Flying Astra Navis ships draw their own blocks, so Navis has
to carry looks itself.
