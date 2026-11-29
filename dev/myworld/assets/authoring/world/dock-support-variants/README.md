# Dock support variants

The two approved props derive from Core's original `supportnw.ob3` (Support,
scenery 21). The editable masters and the source mesh comparison are preserved
in Model Studio at `projects/local/dock-support-variants-001`. The native
payloads published in Core match the owner's reviewed model archive in
`output/reviews/dock-support-variants/native/v1`. `native-proof.json` records
its reviewed archive and model digests.

| Scenery ID | Name | Native model | Top Y | Bottom Y |
| --- | --- | --- | ---: | ---: |
| 1356 | Support short | `sm_support_short` | -48 | 96 |
| 1357 | Support tall | `sm_support_tall` | -184 | 192 |

Both variants keep the stock X/Z positions, all 54 vertices and 35 faces,
materials, lighting, and indices. Short lowers the platform support's top
from -184 to -48. Tall extends its lower stem by 96 native units from the
joint at Y=32. Both use the original 1×1 blocking footprint, WalkTo/Examine
commands, and ordinary scenery projectile behavior.

Reproduce the exact native records from the original mesh in the Core archive.
The recipe also works with an earlier Core archive containing the same stock
Support. It writes only the two output records and verifies each against the
reviewed digest.

```sh
out="$(python3 scripts/workspace-layout.py path art dock-support-variants --mkdir)/native/reproduction"
python3 dev/myworld/assets/authoring/world/dock-support-variants/reproduce-support-native.py \
  Client_Base/Cache/video/models.orsc "$out"
```

The runtime records are in `Client_Base/Cache/video/models.orsc`. The 517 records
that preceded the two supports retain their exact serialized headers and bytes.
