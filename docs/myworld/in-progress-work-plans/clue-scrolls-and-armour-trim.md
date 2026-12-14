# Clue scrolls and armour trim

## Creature eligibility and drop rates

Only attackable NPCs at combat level 30 or higher can drop a clue. NPC combat
level determines the tier and odds. The game makes one personal roll per
eligible death, including ordinary, group and scripted player-credited kills.
The clue roll is independent of ordinary loot.

| Clue | NPC combat level | Odds per eligible kill | Casket armour |
| --- | --- | --- | --- |
| Easy | 30–54 | 1 in 280 | Bronze, Iron |
| Medium | 55–79 | 1 in 200 | Steel, Black |
| Hard | 80–109 | 1 in 140 | Mithril, Adamant |
| Elite | 110+ | 1 in 100 | Rune, Dragon |

## Trail and rewards

The current trail uses the Lumbridge Castle signpost, Hans and a spade at the
castle fountain. Each step and difficulty travel with the item through banking
and relogging. Opening a casket replaces it in the same inventory slot with
one equally weighted eligible piece and finish. Every tier has 30 rewards in a
members world without item restrictions. The trim voucher definition redeems for
an Easy reward. Published item IDs were allocated ahead of the pilot's original
range, so pre-integration test items from that unpublished range are not
migrated automatically.

Each set has a full helm, platebody, platelegs, Paladin shield and square shield
in gold (G), light trim (T) and black (B). Rewards copy their effective base
item definitions, including stats and equip requirements. Trimmed Rune
platebodies and Dragon square shields retain their quest requirements.

## Sprite assets and private test

The approved ground sprites and all 18 equipped frames per variant are packed
into the shared custom client cache. Editable canvases are under
`dev/myworld/assets/authoring/equipment/clue-armour-trim/`. Run
`python3 scripts/build-clue-armour-art.py --rebuild` after editing those masters,
or `--check` to verify the cache. Atlas cells run left to right, top to bottom.
Cell 0 is the 48×32 ground canvas. Cells 1–18 hold equipped frames 00–17 at their
native sizes and offsets.

The local MyWorld configuration enables `want_clue_scroll_pilot` and
`custom_sprites`. The hosted configuration leaves the pilot disabled. Players need a client that supports the new item and
appearance IDs. The equipped Dragon square shield reward uses its approved red
Dragon artwork.