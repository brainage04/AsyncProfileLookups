# AsyncProfileLookups icon

A spyglass in front of a name tag: a name is being looked up.

## Files

| File | Size | sha256 |
|---|---|---|
| `icon.png` (master) | 1024x1024 | `5ec58dae19dd3906998b54746d6e483f799a6ea3b2bc7dd142cad953dd9db7a8` |
| `icon-128.png` (in-jar) | 128x128 | `5d0124133cdd676ddbf07bbf378b89d30fb601e8bd94e80be78dfdb3c8c508d9` |

The in-jar copy is also at `common/src/main/resources/assets/asyncprofilelookups/icon.png`.

## How it was made

Pixel art on a 32x32 grid, enlarged 32x without smoothing to the master and 4x to the in-jar copy. Both halves are Minecraft textures doubled in size: `item/name_tag`, mirrored left to right, and `item/spyglass` in front of it.

Mojang owns those textures. Their files are not in this repo, so the script reads them from a Minecraft 26.3 client JAR.

## How to regenerate

```sh
cd docs/icon/provenance
python3 render.py <path to the client JAR> ..
```

Both files must match the hashes above.
