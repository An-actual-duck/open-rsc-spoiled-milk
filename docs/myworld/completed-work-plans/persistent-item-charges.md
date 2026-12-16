# Persistent item charges and safe transfers

**Private implementation complete · Owner accepted 12 December 2026 · feat/persistent-item-charges**

The owner confirmed the private woodcutting countdown worked as intended on
the build checkpointed at 922fdef30. The character had a Tin Hatchet and two
Dragonstone Rings of Skill Banking with 38 and 2 charges. Inventory and worn
item names now show remaining charges in parentheses in the classic upper-left
action text. Each log sent to the bank spends one charge on the equipped ring.
The automated test also verified that the spare stayed at 38 as the other
ring ran out and banking stopped.

Public activation remains separate. The live server still uses legacy rules.
The unchecked items below are release checks, not pending owner playtests.

## Player promise

A friend can take your Dragonstone Law Necklace with 38 of 1,000 charges,
recharge it at the altar and trade it back with 1,000. If you own another
necklace with 742 charges it still has 742, including after a restart. Either
player can have used that type of necklace before. No catalog IDs, sprites or
recipes are needed for individual charge counts.

**Creating an item initializes its properties. Moving an existing item preserves
them.** A transfer cannot refill, drain, duplicate, swap or discard stored uses.
This takes priority over enabling another jewelry family or transfer route.

## What must change

Source audit against Core main at 31cb8ecc1. Paths below are relative to
`server/src/com/openrsc/server/` unless otherwise indicated.

| Area | Current behavior and required change |
| --- | --- |
| `content/EnchantingItemEffects.java` and `model/container/Equipment.java` | Law rings and necklaces and Nature alchemy bangles consult a player cache keyed by catalog ID. Stop reading and writing it after migration. Automatic banking and alchemy must debit the equipped copy only after success. |
| `server/plugins/com/openrsc/server/plugins/custom/myworld/skills/enchanting/LawJewelry.java` | Law teleport bangles already use durability directly. Preserve the exact selected bangle across destination selection. Telebanking reconstructs the target, so both the ring and the banked item's state need testing. |
| `model/container/Item.java` and `ItemStatus.java` | Catalog equality includes noted state but cannot identify a specific copy. Item IDs can change on transfer. Centralize the persistent copy operation. Keep runtime attributes separate. |
| `model/container/Bank.java`, `Inventory.java` | Stacks can adopt the last incoming durability. Preserve all state through merge, split, overflow, noting and withdrawal. Replace old tests that require last-value behavior for charged items. |
| `net/rsc/handlers/PlayerTradeHandler.java` | Offers describe catalog, count and notes. Settlement constructs fresh items. Bind the offer to the selected inventory instances and transfer their actual state. |
| `model/entity/GroundItem.java`, `model/entity/player/Player.java` | Pickup constructs a new item. Carry state through voluntary drops, death, visibility changes and bulk pickup, including underground and upper levels. |
| `content/market/MarketTransactions.java`, `MarketJdbcStore.java` | Delivery can reconstruct from catalog and amount. Escrow, proceeds, claims and cancellations need durable item state throughout. |
| `database/GameDatabase.java`, `database/impl/mysql/`, `database/impl/sqlite/` | Inventory, bank and equipment use different save paths. Cover normal saves, staged economic writes, row updates, database creation, upgrades and reloads on both backends. |

## Ownership and representation

- The server owns remaining charges. Keep a dedicated integer for a single
  charged copy, independent of durability. Derive capacity from the existing
  definitions. Law bangles hold 3. Law banking jewelry and Nature alchemy
  bangles hold 100, 200, 300, 500 or 1,000 by tier.
- Distinguish an ordinary item, a legacy record awaiting conversion, and a
  rechargeable item at zero. An empty item stays empty on every load.
  Missing state after migration is an integrity error. Never default it to full.
- Use the catalog for definitions and grouped presentation. Use the live item
  instance and its owner for selection. Bind long-running actions to the
  selected instance, revalidate it before committing, and reject stale requests.
  A destination may allocate its own database ID. Never use that as a reason
  to run fresh-item initialization on an existing copy.
- Persist individual state within grouped bank and noted stacks. The proposed
  storage is counts per identical state within a parent stack. For example,
  8 full, 1 at 742, 1 at 467, 1 at 38 and 1 empty occupy one bank slot and
  carry 9,247 charges. A split removes exactly the selected copies.
  Group only when every persistent property matches. Keep distinct identities
  for future individually customized items. Avoid one database row per charge.
- Enforce positive group counts, sum of counts equal to parent amount, and
  remaining charges between zero and capacity. Use checked arithmetic for
  quantity and wide totals. Pin placeholders own no items or charges.
- Store the parent and its state groups in the same transaction. Include a
  versioned migration marker and constraints against duplicate ownership.
  A parent replacement, deletion or ID reassignment must update the associated
  state too. Do not store ownership in a player preference or temporary attribute.
- Leave cooldowns, temporary buffs, Soul burst buildup and Death Ring combat
  progress on the player pending separate design review. Preserve existing
  durability and coating behavior. Inventory persistence alone does not
  authorize moving combat progress or changing a weapon's effects.

## Transfer contract

1. Resolve the exact owned item, requested quantity and state on the server.
   The client sends a selection. It cannot supply the charge balance. For
   duplicate unnoted items, require an unambiguous source slot and instance.
2. Stage removal and addition on detached copies. Check capacity after both
   sides of an exchange, stack limits, note eligibility, restrictions, pins,
   and stale or repeated requests. Verify the source still matches the offer.
3. Commit once and publish both sides together. For two accounts persist both
   sides atomically or use a recoverable transfer journal before acknowledging.
   A rejected operation leaves owners, position, quantities and charges unchanged.
   Invalidate both acceptances if an offer or its state changes.
4. Spending charges, consuming runes and applying an effect must succeed
   together. Failed teleports, full banks, interrupted actions, insufficient
   runes and cancelled choices must leave the original balance intact.
5. Use the same transfer operation for every owner change. Review every path
   that constructs a new item from an existing catalog ID, including shops,
   scripted exchanges, reclaim systems, presets and administrative restores.
   New loot and fresh crafts are intentional creation paths. Record any intended
   destruction separately, including normal ground expiry. Preserve current
   ground lifetime rules and test restart behavior against those rules.

## Player-facing behavior

- Inventory and equipment show exact remaining and maximum charges on hover.
  Use a small green indicator above 50%, yellow above 10% through 50%, red
  above zero through 10%, and grey at zero. Always provide text as well.
- The bank keeps one visible slot per grouped item. Hover shows full, partial,
  empty and total charges. Offer lowest charged, fully charged, uncharged and
  exact selection via Manage charges. Default to the lowest positive partial,
  then full, then empty. Use that same order for presets unless an exact
  selection is requested. Never overwrite manual gaps, pins or tab membership.
- Notes retain their underlying copies. Unnoting restores the same distribution.
  Show a breakdown for mixed offers. A note conversion never performs a recharge.
- Both trade windows display the quantities at each charge level and the cap.
  A change after confirmation cancels acceptance. Require protocol support
  before either side can offer a rechargeable item. Older clients must not
  silently accept an ambiguous trade.
- Initially list only fully charged or completely empty items at auction.
  Keep the two conditions distinct in listings, filters, purchases, returns and
  claims. Reject partial and mixed listings before taking the item or fee.
  Allow partial charges in direct trades.
- Preserve current altar costs and usage restrictions. The audited Law recharge
  handler checks runes but has no explicit Enchanting level check. Trace access
  and recipe gates before proposing any new level requirement. A player who
  cannot recharge an item should still be able to receive a charged one.

## Complimentary recharge and rollout

**Every existing eligible copy receives one full recharge.** This includes
zero-charge copies and duplicates. Never divide a cached balance among copies.
No player needs to log in during the update to receive it.

1. Rehearse on an isolated database. Inventory every eligible catalog across
   inventory, equipment, bank, noted stacks, offline owners, listings, pending
   returns, claims and any other persistent custody. Count actual owned units.
   Exclude pin placeholders, preset templates, display previews and logs.
2. Take and verify a pre-update backup. Stop writes using the normal authorized
   maintenance procedure. Require schema support before activating new readers.
3. In a transaction, backfill the capacity for each eligible unit. Convert
   pending sales and claims exactly once and preserve prices, quantities,
   ownership, time remaining and fees. Compare counts per owner, location and
   catalog. Verify total charges equal the sum of capacities across eligible units.
4. Retire only the matching Law banking and Nature alchemy keys after the data
   validates. Commit the completion marker with the backfill. If batching is
   required, use idempotent batch records and block login until completion.
   A reconnect, restored save or second migration run must never grant another
   refill. A failed migration rolls back before opening the server.
5. Show a one-time notice to affected players, tracked independently of the
   recharge. Dismissing the notice or failing to deliver it cannot alter items.

> **Item Charges Updated**
>
> Charges now stay with your equipment when you trade it. We've fully
> recharged your existing rechargeable equipment as a complimentary upgrade!

6. Verify a cold restart and a second migration run after spending one charge.
   Confirm the spent charge stays spent. Before reopening, rollback means
   restoring the verified matching database and application together. After
   reopening, reconcile intervening trades and saves before any rollback.
   Never run old writers on converted balances.

## Implementation and acceptance gates

- [x] Trace current state ownership and known reconstruction paths.
- [x] Centralize persistent state copying. Prove copies are independent and
  changing identity or quantity does not change unrelated properties.
- [x] Implement grouped split and merge, both database adapters, persistence,
  migration rehearsal and failure recovery.
- [x] Provide the two-character altar and bank preview, test a browser to desktop
  recharge and return, and obtain owner acceptance of the skilling preview.

### Checks before production activation

- [ ] Route the containers, transfers and economic systems through the shared
  contract. Record every remaining constructor site and its disposition.
- [ ] Convert Law jewelry first, then Nature alchemy. Remove legacy charge
  writes and verify no remaining bypasses. Keep the two clients in sync.
- [ ] Pass the matrix below, including server packet decoding and response,
  persisted reload and visible client results. A source-text assertion or
  outbound packet alone does not prove the operation worked.
- [ ] Verify the auction interface through gameplay, including long listings.
  Automated auction coverage is recorded below.

### Conversion checkpoint

The opt-in test property `spoiledmilk.test.itemCharges` is only for disposable
fixtures and the marked private preview. No production startup migration or account access is enabled. The
migration needs an exclusive offline connection before the new readers run.
Do not open a converted save with a legacy writer.

Run from the worker root with a Java development kit available.

```sh
./scripts/build-server.sh
./scripts/build-client.sh
python3 tests/myworld/test-persistent-item-charges.py
python3 tests/myworld/test-charged-item-bank-preservation.py
dir=$(python3 scripts/workspace-layout.py path tests persistent-charges --mkdir)
mkdir -p "$dir/client"
javac -proc:none -cp Client_Base/Open_RSC_Client.jar -d "$dir/client" tests/myworld/ItemChargeClientFixture.java
java -Djava.awt.headless=true -cp "$dir/client:Client_Base/Open_RSC_Client.jar" orsc.ItemChargeClientFixture
```

- Immutable groups and the versioned codec cover 20 definitions and 2,000
  randomized split/merge checks. `1/1662/0=1/38=2` represents one empty copy
  and two at 38. Balance zero is explicit. Missing or corrupt groups fail closed.
- Disposable SQLite using the game schema covers inventory, bank, equipment,
  listings and pending claims. Rehearsed rollback, duplicate ownership refusal,
  legacy cache retirement and reopening after spending. Only eligible jewelry's
  old durability counter is reset to capacity so different old counters can
  stack. Other durability remains intact.
- Bank and inventory exercises include duplicate equip, partial notes, unnoting,
  equipped deposit, ground snapshots and per-copy spending. Market rehearsals
  include empty listings, mixed rejection, partial sale, retry, cancellation,
  ordinary saving and reload.
- A selected necklace went from A at 38 to B, who spent 97 Law runes at the
  recharge handler and returned it at 1,000. Reload preserved A's 999 and B's
  742. Injecting a failure after saving the first owner rolled back both.
  Both accounts share a JDBC transaction and one durable operation receipt.
- The custom trade packet handler accepted two-stage confirmation and rejected
  stale acceptance and legacy offers. The client decoder fixture checks the
  slot mapping, incremental charge updates, equipment, both trade screens,
  mixed notes and color thresholds. See the graphical rehearsal below.

- The bank offers lowest positive, full, empty and individual partial balances.
  Exercised exact 742 withdrawal, stale balance rejection, empty notes and
  loading a sparse preset twice with duplicate necklaces. Actual death kept
  three of five necklaces and transferred the other two to a looter on reload.
  The automatic Law and Nature fixtures exercise final uses and failed actions.
- Confirmation lists each balance separately. Retrying a click on a selected
  necklace cannot add a different one. Each side can offer up to 2,000 distinct
  balance groups across its stacks so the combined confirmation fits the client.
- Auction sellers can choose full or empty when carrying both. Partial and
  mixed-condition listings are refused. General shops pool stock by catalog
  and recreate a full item on purchase. They require all carried copies of
  that catalog to be full before accepting a sale, including notes.
- The migration adds a pending chat notice once per affected owner in the
  conversion transaction. Login consumes the notice via normal player cache
  saving. A crash before that save can repeat the message but cannot refill
  an item. The startup guard refuses incomplete or incompatible schemas.
- SQLite and isolated MariaDB 10.11 transfer runs passed 111 assertions each.
  Forced process exits before commit and after commit each passed six recovery
  assertions per database in a fresh JVM. The sender retained the copy before
  commit and the recipient owned it after commit. The unrelated equipped
  empty piece stayed empty. The legacy SQLite market suite passed 261 checks
  plus both restart cases. MariaDB exercised the MySQL adapter. Both engines converted populated
  legacy fixtures with equipment, inventory, bank, listings and claims. Ten
  units across four accounts received 10,000 charges and four pending notices.
  After clearing the notices and emptying a necklace, a second conversion saw
  9,000 charges with no new notices.

### Additional transfer paths reviewed

- Telekinetic Grab checks delivery before charging runes for an eligible
  pickup. The transfer fixture checks failed payment, full backpack, successful
  pickup, exact balance, retained rune debit and duplicate pickup rejection.
  The ordinary pickup uses the same detached inventory check.
- Manual alchemy intentionally destroys an item. Low and high alchemy both
  check that the targeted jewelry is still present before taking runes and
  remove it by instance ID. The high alchemy fixture selects the middle copy
  from 38, 742 and 999 charges and attempts a stale selection first.
- Law ring skilling output creates new resources from mining, fishing,
  harvesting and woodcutting. These are fresh rewards. Law telebanking of
  an existing inventory item must instead carry its stored state.
- The legacy trade settlement uses catalog reconstruction only when the
  test feature is off. The charged branch requires slot-bound offers.

### Graphical rehearsal and private preview

A real browser client and a separate Linux desktop client on a virtual
1920×1080 display traded on loopback. They used synthetic accounts and a copy
of the zero-account SQLite seed. Both confirmations showed 38/1,000, then
1,000/1,000 on return. The altar consumed 97 of 500 Law runes. The database
kept the other balances at 999, 0, 1,000 and 742. Right-clicking the second
copy offered 999, not the first 38. The quantity menu now binds the selected
slot and revision. Both display modes use the same confirmation rows.

The desktop bank grouped 0, 38, 999 and 1,000 into one slot with 2,037 uses.
Withdrawing 999 left 1,038. After a graceful private shutdown and cold restart
the carried panel showed 999 and the remaining three were still grouped.
The carried and worn panels now use charge markers and hover labels. The
transfer tests also reject full bags and disconnected recipients before any
receipt or saved ownership changes.

For a new stage use the browser-gameplay prepare.py tool with a fresh name,
then prepare-server.py with --charge-preview --browser-world-streaming
--desktop-world-streaming. Use the generated server-command.json and serve.py
on the selected loopback port. The private harness places a stationary banker
next to the Law altar. Only an empty seed receives the two bags. Restarts
verify the marker and never restock. Never run this against a live database.

Remaining release gates include complete scripted exchange
and administrative restore review, long mixed listings and confirmation
scrolling, and the outstanding matrix cases below. An owner preview is not
approval for migration.

### Test matrix

For every pure transfer compare the complete multiset of catalog, charge count,
durability and other persistent properties across owners before and after.
Check the exact selected copy, unchanged bystanders and unchanged quantity.
Repeat after database reload. The total alone cannot detect a swap.

| Test | Required evidence |
| --- | --- |
| Same catalog, different copies | Start with 0, 1, 38, 742, 999 and 1,000. Equip, unequip and use only one. Repeat with two copies at 38. |
| Cooperative round trip | A trades 38 to B who already owns 742. B recharges and returns 1,000. A's other copy and B's 742 remain unchanged. Verify rune debit exactly once. |
| Trade failures | Change charge count during confirmation, substitute a duplicate, cancel, disconnect, replay acceptance, fill either inventory and interrupt persistence between owners. |
| Banking | Deposit in both orders, withdraw 1, X and All, choose a balance, note and unnote, pin to zero and refill, change tabs, use All view, sort and return to Manual. |
| Presets and equipment | Missing items, full backpack, sparse inventory, load twice, charged jewelry already equipped and same-catalog duplicates. |
| World | Drop and pick up, another player picks up, two identical drops on one tile, death and kept items, underground and upper floors, bulk pickup and full inventory. |
| Automatic effects | Law ring banks another charged item, Law necklace banks loot, Nature alchemy triggers, final charge, insufficient runes, full bank and interrupted action. |
| Market | Full and empty listings, partial fill, mixed or partial rejection, cancellation, expiry, failed delivery, pending claim, retry and restart during settlement. |
| Persistence | SQLite and MySQL, clean install, migrated save, logout, reconnect, cold restart, failed save, interrupted migration and second run after spending. |
| Client | Browser and desktop, trade offer and confirmation, charge indicators at exact thresholds, grouped tooltips and stale or incompatible client requests. |
| Regression | Ordinary stacks, notes, unrelated durability, coatings, bank capacity, economic transactions, trade limits and player-owned combat buildup retain existing behavior. |

### Owner preview script

1. Inspect two identical necklaces, then trade the less charged one to the
   second character. Confirm both trade screens agree.
2. Recharge it on the second character and return it. Verify the untouched
   duplicate on each side.
3. Deposit the copies together, withdraw one by charge count, then repeat
   through notes, equipment and a preset.
4. Spend one charge, log out and back in, and verify the exact same balance.
   Repeat after the private server restarts.

Keep the release checks with the deployment review. No live migration,
balancing change or public shutdown is authorized by this record.

### Hosted SQLite cutover preparation (15 December 2026)

The hosted Ant target selects `spoiledmilk.itemCharges=true` for
`myworld-host`. Startup verifies the marker and schema. It never recharges
items automatically. Local disposable fixtures still support the test property.

1. Follow the Oracle shutdown and verified backup procedure. For the final
   conversion all writers must remain offline. Use the actual database file
   under the live data directory, leaving the deployment symlink intact.
2. Build the candidate server in a separate checkout. Run
   `python3 scripts/prepare-item-charges.py SOURCE NEW_FILE` there, using a fresh
   filename beside the original database on the same filesystem. The helper
   opens SOURCE read-only, creates a private SQLite backup, converts that copy,
   verifies startup, repeats the migration to prove idempotence and checks
   integrity. A failed command leaves the original intact. Never promote a
   partial copy or reuse it as input.
3. Review counts and free space. Preserve the old file and its associated SQLite
   sidecars together. Resolve any active WAL or journal before changing the
   database at the canonical path. Install only the verified copy, with the same
   owner and mode 0600. Keep the host closed to players until login, banking,
   charge consumption and restart checks pass.
4. For pre-opening rollback restore the previous database and release together.
   After players resume, a stale backup would discard progress. Stop and
   reconcile any new writes before considering rollback.

No live data was used for the development rehearsal.
