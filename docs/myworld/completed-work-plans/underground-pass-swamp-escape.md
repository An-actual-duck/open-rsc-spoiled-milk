# Underground Pass swamp rescue and obstacle review

The December 11, 2026 rescue started at **(688, 638)**. The staff summon record
gives the tile at 10:52:43 p.m. Eastern. Earlier server events show the player
entering the pass and using **step over** on swamp 754 at (689, 591). Replaying
that action on the selected map places the player at **(690, 629, −1)**, in the
rock maze. The live log did not record a subsequent rock callback, so the
player's exact final click is unknown.

The server accepts a diagonal click on the first climbable rock at (689, 628).
From the swamp landing the old callback could report a successful climb while
leaving the player in place. The corrected callback uses an adjacent side the
player can reach and checks the landing for a diagonal approach. The swamp now
points players west toward the mud pile. The regression walks from the rescue
tile, crosses five rocks and climbs the pile at **(672, 630, −1)** to return to
the main pass at **(685, 588, −1)**.

## Other routes reviewed

| Area | Result |
| --- | --- |
| Catwalks and lower cave | Bridge 891 now lands beyond its three-tile footprint at (777, 585, −1). All 20 bridges and gaps passed in both directions. Tests also exercised their falls to level 0, the forced stage-four fall, both return climbs, and nine ledge placements before, during and after quest progression. |
| Rock and rope mechanisms | The clear-rock safe approach and the rope grill's wrong-side check now recognize the player's underground location. The rope requirement and side restriction still apply. |
| West orb passage | The six-trap chain uses the actual underground rocks for its spike animation and restoration. The installed-map test triggers the entire chain and checks the reset and retreat landing. |
| Quest gates and Iban's chamber | The gates of Iban and Zamorak and the temple door now walk through on the authored underground row. The encounter checks the player's floor, places blasts in the room and stops after a floor change. The logout boundary distinguishes the underground chamber from the same surface coordinates. |

## Verification

The Oracle checkout and the fixture selected the same map manifest,
`a889c989a994b46096c04f5859f49b5a3f495ec850e8382e50339e5bbad79c38`.
The original plugin classes reproduced the stalled first climb, the blocked
bridge landing and the gate's movement exception. The maintained
`test_underground_pass_layers` Ant target accepts `swamp`, `transitions` and
`chamber` as `pass.test.scenario` with the installed fixture. Fixture preparation
and the existing bridge, ropes, cage, planks and exit checks are documented in
[the earlier layer audit](underground-pass-layer-audit.txt).

Verification covered server collision, scenery interaction and quest callbacks
offline. A full client-rendered quest playthrough and confirmation from the
affected player remain open.
