# Mystic ranks

Run `bash dev/myworld/assets/authoring/equipment/mystic-ranks/build.sh`
from the repository root. The headless check compares the 90 equipment
images to the original recipes, checks the four client definitions against
the server and renders the Classic humanoid layers. Open
`output/art/mystic-ranks/index.html` to compare idle, walking and casting
poses. The cast preview shows the sleeve and hand motion only.

The approved Sokutai source is the temple caster recipe at `d5520677e`,
with the humanoid fitting harness at `dcf914499`. The script reads both
from local Git history. Pass `--install` only to regenerate the five
runtime layers. Each uses 15 locomotion frames and three standard strike
frames. The three jade dyes share the same art. Keep the weapon hand
empty until fans are ready. Headmistress Chiyo wears gold and leaves
her silver hair uncovered. She stays idle in the cast preview because she
is a noncombat character.

Run `python3 tests/myworld/test-canonical-npc-combat.py` after the server
build for spell choices, effects, presentation and attack cadence.
