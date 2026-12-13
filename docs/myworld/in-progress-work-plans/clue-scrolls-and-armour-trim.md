# Clue scrolls and armour trim

## First implementation

- Player-credited creature kills get one independent 1-in-400 chance to drop a
  personal clue scroll, including kills with several ordinary loot recipients.
  Scripted deaths roll when the quest or minigame confirms the kill.
- For private testing, set `want_clue_scroll_pilot=true` in a MyWorld server
  configuration. Leave the pilot disabled on public worlds until armour
  voucher redemption and the pilot art are ready.
- The first trail uses the Lumbridge Castle signpost, Hans, and a spade at the
  castle fountain. Open the casket for an armour trim voucher. Each clue's
  current step travels with the item through banking and relogging. Every
  conversion uses the same inventory slot.

## Armour rollout

One voucher should apply one of three finishes to one piece of existing armour.
Use `(G)` for gold edging, `(T)` for a lighter version of its trim or base colour,
and `(B)` for black edging. Keep the original silhouette, position and canvas.
Dark armour needs enough value separation for black trim to read.

Pilot complete Rune, Black and Cow Hide sets. Create custom inventory/ground
PNGs and equipped sprite frames, including applicable alternate silhouettes.
Keep editable masters under `dev/myworld/assets/authoring/` and package approved
exports from `dev/myworld/assets/runtime/`.

Build the full coverage matrix from the loaded MyWorld set roster. Include
classic and custom metal sets, hide and carapace families, dragon sets and robes.
Every set piece gets all three finishes. Bind each variant to its base item's
effective stats, equip requirements, special effects, and set membership.
Mixed finished and original pieces should count towards the same set bonus.

Before enabling the pilot by default, verify one roll per kill across normal,
group, summon and scripted combat. Test the entire trail, full inventory,
banking and relogging, then test voucher redemption and the three worn finishes
on both native and browser clients.
