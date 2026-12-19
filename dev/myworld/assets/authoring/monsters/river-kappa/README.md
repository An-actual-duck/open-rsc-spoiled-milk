# River Kappa

Approved on December 19, 2026. The complete River Kappa animation set
includes five standing and walking directions, the claw attack and the
water palm cast through impact. The traveling grab is a separate spell
effect reserved for later work.

The smooth-shell Kappa supplies the stance, walks, claw and palm motion.
The River Kappa replaces the four skin tones with #13355B, #175690,
#2885C9 and #62C6F0. Preserve the turquoise water dish, red eye, pale
belly, bill, shell plates, nails and clothing. The water rune follows the
droplet silhouette used by the ice casts.

## Animation

Keep the x 68 body pivot and the original transparent margins. In the
1017 × 387 sheet the five 137 × 129 movement columns face front,
front-right, right, rear-right and back. Rows are idle and the two step
extremes. Use rows 1 → 0 → 2 → 0 for walking. The client mirrors the
three rightward views. In the loose frames 00–14 each group of three
uses the middle frame as idle.

The two 166 × 129 attack columns play from top to bottom at 120 ms per
frame. Claw occupies x 685 (15–17) and water cast x 851 (18–20).
The review page holds the side stance for 720 ms between attacks.

1. The caster crouches and draws its palm back. A water rune forms.
2. The caster steps in, bringing its open hand just short of the intact rune.
3. The palm strikes through the rune at full extension. The water outlines
   each raised claw and curls around the heel of the hand.

Frame 20 is the impact pose. The cast ends there. The separate spell should
continue from that silhouette as a traveling water hand that grabs the
target, deals magic damage and pulls them back. The ZIP includes
`water-palm-reference.png`, the isolated water layer at frame 20 on the
same 166 × 129 canvas. The follow-up animation and gameplay are pending.

Open attacks.html for the cast and claw or index.html for all five walks.
The ZIP includes Aseprite masters, the packed sheet and 21 loose PNGs.

## Classic movement study

The five `*-walk-classic.aseprite` files use the ten-color palette of
`front-classic.aseprite`. The front walk reuses that exact image on the
middle beat. Each other view also uses its middle beat for standing.
Keep the 137 × 129 canvas, x 68 pivot and original 0 → 1 → 2 → 1 walk.
The preview uses 160 ms per beat. The client advances by movement.

The separate movement bundle contains numbered frames 00–14 and a
685 × 387 sheet. Its columns run from front to back via the right side.
Rows contain standing, first contact and opposite contact in that order.
The River Kappa shares the smooth Kappa's drawing with three blue skin
tones. Only the shell layers differ between the two green variants.

The earlier standing, walking and combat masters remain available.
The Classic set is an authoring candidate with no runtime registration.

## Classic combat

`claw-classic.aseprite` and `water-cast-classic.aseprite` use the
Classic movement palette for the body. Their effect layers retain the
original colors and artwork. Each 166 × 129 attack uses the x 68 pivot
and three 120 ms frames played once in order. Return to the middle
frame of `right-walk-classic.aseprite` for the preview guard.

The combined Classic bundle places the claw at x 685 and the special
at x 851 on each 1017 × 387 sheet. The numbered exports use frames
15–17 and 18–20 respectively. Open `index.html` for the combat comparison
or `walks.html` for the five movement directions.
