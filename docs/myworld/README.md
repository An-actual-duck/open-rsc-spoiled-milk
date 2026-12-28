# MyWorld Docs

This folder is the navigation surface for Spoiled Milk planning, implemented
work records, rough drafts, and stable references. The public project overview
and player-facing feature summary live in the repository root
[`README.md`](../../README.md).

## Folder Rules

- [`proposed-work-plans/`](proposed-work-plans/): owner-reviewed plans that
  may become official work, but are not active yet.
- [`in-progress-work-plans/`](in-progress-work-plans/): active plans, current
  roadmaps, and work that still drives implementation decisions.
- [`completed-work-plans/`](completed-work-plans/): implemented plans and
  closed migration records that are still useful as source-of-truth history.
- [`parked-work-plans/`](parked-work-plans/): valid plans that are not being
  pursued right now.
- [`rejected-work-plans/`](rejected-work-plans/): plans intentionally not
  pursued, kept when the reasoning is useful.
- [`rough-drafts/`](rough-drafts/): deferred ideas, early designs, and notes
  that should not be treated as committed implementation direction yet.
- [`info/`](info/): stable references, command lists, audits, IDs, and
  implementation facts that are not themselves active work plans.
- [`screenshots/`](screenshots/): documentation and README image assets.
- [`templates/`](templates/): reusable plan templates.

Keep this README as the top-level index. New markdown files should normally go
into one of the category folders, not directly into `docs/myworld/`.

## Start Here

- [Contributor guides](../contributor-guides/README.md): owner and contributor
  workflow, branch rules, pull requests, submissions, and AI-assisted work.
- [AI workspaces](../workspaces/README.md): separate worktree setup for
  multiple AI/contributor sessions.
- [Hosting docs](../hosting/README.md): current private-server hosting notes.
- [RSC Remastered product roadmap](in-progress-work-plans/remaster-suite-roadmap.md):
  master roadmap for the definitive vanilla remaster, Universal Launcher,
  isolated imported profiles, layered World Builder, drag-and-drop modder
  content, and internally modular technical foundations.
- [Renderer and shader roadmap](in-progress-work-plans/renderer-and-shader-roadmap.md):
  current AI-facing source of truth for renderer-v2, remaster lighting, shadows,
  shader work, and major optimization direction.
- [Renderer performance investigation](in-progress-work-plans/renderer-performance-investigation-plan.md):
  living baselines, controlled workloads, instrumentation gaps, hotspot
  hypotheses, and profile-tweak-compare results.
- [Client performance and portability](in-progress-work-plans/client-performance-portability-plan.md):
  measured allocation and dispatch improvements, remaining optimization targets,
  and hardware evidence with the approved visuals preserved.
- [Underground lighting](in-progress-work-plans/underground-light-normalization.txt):
  v0.3.16 steady lighting below level0, signed-frame authority, surface parity
  and private/native/release validation.
- [High-quality picket shadows](in-progress-work-plans/picket-shadow-wave.txt):
  v0.3.15 ground-aligned High sampling, exact Low parity, visual approval and
  retained sparse-railing limitations.
- [Client startup ordering](in-progress-work-plans/client-startup-stall-investigation.md):
  captured native loader deadlock, socket preparation fix and startup controls.
- [Movement and action responsiveness](in-progress-work-plans/movement-action-responsiveness-plan.md):
  integrated first-step and idle-command improvements, matched native input evidence,
  and remaining action lifecycle work.
- [Seamless world streaming](in-progress-work-plans/seamless-world-streaming-plan.md):
  active plan for continuous server-authoritative walking, independent cell
  streaming, and fresh native and browser acceptance.
- [Roadmap](in-progress-work-plans/roadmap.md): high-level alpha milestone and
  version progression.
- [Next release checklist](in-progress-work-plans/next-major-release-goals.md):
  current scope and remaining art, latest-map migration and combined acceptance;
  Cleric's current stage is complete, and the three additional bosses are deferred.
- [Work items](in-progress-work-plans/work-items.md): active work list and
  implemented-state summary.
- [Change history](info/change-history.md): consolidated record of major
  completed project changes.
- [Testing quick reference](info/testing-quick-reference.md): compact field
  testing commands, IDs, and targeted fixture notes.
- [Documentation audit — 2026-08-21](info/documentation-audit-2026-08-21.md):
  shipped baseline, corrected plan classifications, known documentation debt,
  and recommended next work order.

## In Progress Work Plans

- [Tutorial Island onboarding](in-progress-work-plans/tutorial-island-onboarding.md)
  records the saved island layout, short lessons, NPC roles and starter rewards.

- [NPC offense owner decisions](in-progress-work-plans/npc-offense-owner-decisions.md):
  accepted styles, Ice Queen power exception, quest/minigame exclusions and hidden matching-god magic reduction.

- [NPC family authoring decisions](in-progress-work-plans/npc-family-authoring-decisions.md):
  agreed families, progression guidance, explicit-stat authority and zero-inclusive defense rolls.

- [NPC defense pilot proposal](in-progress-work-plans/npc-defense-pilot-proposal.md):
  fourteen current/proposed statlines, family progression, four explicit defense
  changes for review, preserved controls and deferred special cases.
- [Zero defense and enemy attack power contract](in-progress-work-plans/npc-zero-defense-and-attack-contract.md):
  player armor-zero trace, power-source gaps and special mitigation, planned
  inert NPC Holy Power, and legacy preservation boundaries for later implementation.
- [Current NPC stat inventory](in-progress-work-plans/npc-stat-inventory.md):
  all loaded definitions, effective baseline values and provenance, reproducible
  exports and a review queue for legacy-stat dependencies and special cases.
- [Unified combat statline and NPC authoring guide](in-progress-work-plans/npc-explicit-stat-authoring-guide.md):
  shared player/NPC end state, current stat sources, Balrog investigation,
  explicit-value authoring and the recommended phased migration path.
- [bug-fixes-and-small-updates.md](in-progress-work-plans/bug-fixes-and-small-updates.md):
  ongoing maintenance queue for focused small fixes and quick updates.
- [fixes-and-changes-plan.md](in-progress-work-plans/fixes-and-changes-plan.md):
  coordinated player-experience backlog for camera defaults, roof visibility,
  renderer shading controls, spellbook layouts, and Lumbridge banking.
- [animation-asset-migration-plan.md](in-progress-work-plans/animation-asset-migration-plan.md):
  spritesheet-first migration to reusable moving projectile, static projectile,
  and on-entity animation categories.
- [chat-and-dialogue-channel-plan.md](in-progress-work-plans/chat-and-dialogue-channel-plan.md):
  chat tab/channel cleanup and dialogue privacy/concurrency path.
- [code-cleanup-and-modularization-plan.md](in-progress-work-plans/code-cleanup-and-modularization-plan.md):
  codebase cleanup roadmap for oversized files, stale options, and renderer
  ownership boundaries.
- [code-navigation.md](info/code-navigation.md): maintained source/build/
  ownership map, dynamic-reference caveats, practical `rg` examples, and the
  optional local Ctags helper.
- [AI operability routing audit](info/ai-operability-routing-audit-2026-08-13.md):
  task-owner and source-test matrices, dynamic-surface inventory, duplicate-name
  hazards, and AI-safe change-routing guidance.
- [cleric-spellbook-concept.md](in-progress-work-plans/cleric-spellbook-concept.md):
  accepted current seventeen-spell stage, Grace/Blight and Holy Power contracts;
  further Zamorak hostile spells and Tier 4 are later work.
- [ante-risk-reward-plan.md](in-progress-work-plans/ante-risk-reward-plan.md):
  parked PvM risk/reward concept awaiting the owner's reconsideration; not a
  current release requirement or authorized implementation assignment.
- [Dragon bosses, scale arrows and matching bows](in-progress-work-plans/dragon-boss-progression.md)
  covers black poison, blue frost and the eventual green-to-red fire handoff.
- [dragon-gear-crafting-plan.md](in-progress-work-plans/dragon-gear-crafting-plan.md):
  dragon gear crafting route, lava forge repair, black dragon scales, dragon
  metal drops, and purified rune forge relocation.
- [god-relic-reward-plan.md](in-progress-work-plans/god-relic-reward-plan.md):
  prayer/devotion god relic rewards, relic pools, and Mage Arena separation.
- [herblaw-brawn-harvestable-ingredients-plan.md](in-progress-work-plans/herblaw-brawn-harvestable-ingredients-plan.md):
  implemented Brawn harvestable ingredient pass awaiting manual field testing.
- [herblaw-side-ingredient-expansion-plan.md](in-progress-work-plans/herblaw-side-ingredient-expansion-plan.md):
  tiered Herblaw secondary ingredients for fish oils, creature eyes, and
  harvested Brawn ingredients.
- [how-to-acquire-dragon-armor.md](in-progress-work-plans/how-to-acquire-dragon-armor.md):
  audit of live and planned acquisition routes for each dragon armor piece.
- [legacy-limits-audit.md](in-progress-work-plans/legacy-limits-audit.md):
  byte/short-era cap audit and modernization recommendations.
- [mining-guild-and-smithing-expansion-plan.md](in-progress-work-plans/mining-guild-and-smithing-expansion-plan.md):
  Mining Guild expansion with an `80` Mining sulfur gate, purified rune, and
  dragon-rune Smithing progression.
- [monster-slayer-guild-plan.md](in-progress-work-plans/monster-slayer-guild-plan.md):
  shipped Monster Slayer ranks, tasks, point shops, satchels, and guild contacts
  plus deferred unique rewards and post-release tuning work.
- [movement-pathing-release-plan.md](in-progress-work-plans/movement-pathing-release-plan.md):
  movement smoothness, NPC roaming, and pathfinding follow-up plan.
- [ogg-audio-support-plan.md](in-progress-work-plans/ogg-audio-support-plan.md):
  staged OGG Vorbis support plan with WAV fallback safety.
- [prayer-devotion-equipment-plan.md](in-progress-work-plans/prayer-devotion-equipment-plan.md):
  prayer-devotion equipment direction, blessing rules, and god-tool retirement.
- [project-structure-refactor-plan.md](in-progress-work-plans/project-structure-refactor-plan.md):
  safe worktree workflow and target folder/package ownership map for the
  repository restructure.
- [remaster-suite-roadmap.md](in-progress-work-plans/remaster-suite-roadmap.md):
  start-to-finish RSC Remastered product roadmap for the definitive vanilla
  profile, Universal Launcher/imports, modder content workflow, layered-world
  transition, internal capability boundaries, and optional Spoiled Milk
  Content.
- [remaster-lighting-and-shadow-plan.md](in-progress-work-plans/remaster-lighting-and-shadow-plan.md):
  detailed implementation ledger for clean-slate Remaster lighting and shadows.
- [remastered-sprite-overrides-plan.md](in-progress-work-plans/remastered-sprite-overrides-plan.md):
  optional remastered PNG sprite overrides with a player toggle, stable
  identities, metadata preservation, and per-sprite original fallback.
- [renderer-and-shader-roadmap.md](in-progress-work-plans/renderer-and-shader-roadmap.md):
  combined current renderer/shader status and next big-swing roadmap.
- [renderer-performance-investigation-plan.md](in-progress-work-plans/renderer-performance-investigation-plan.md):
  active objective performance baseline, profiling, and optimization ledger.
- [renderer-v2-plan.md](in-progress-work-plans/renderer-v2-plan.md):
  detailed renderer-v2 implementation ledger and historical checklist.
- [resource-seed-plan.md](in-progress-work-plans/resource-seed-plan.md):
  rare resource seed framework and remaining seed-system direction.
- [roadmap.md](in-progress-work-plans/roadmap.md):
  alpha milestone roadmap and release progression.
- [server-r2-plan.md](in-progress-work-plans/server-r2-plan.md):
  content-neutral server productization, extension/profile boundaries,
  recoverable persistence, compatibility, packaging, and acceptance gates.
- [skybox-depth-and-horizon-rnd.md](in-progress-work-plans/skybox-depth-and-horizon-rnd.md):
  accepted world-anchored sky and below-terrain depth work with retained visual
  comparison switches and future terrain-skirt notes.
- [summoning-plan.md](in-progress-work-plans/summoning-plan.md):
  current Summoning implementation source of truth and tuning notes.
- [terrain-expansion-plan.md](in-progress-work-plans/terrain-expansion-plan.md):
  staged terrain expansion process and map-editor workflow.
- [tier-11-magic-gear-plan.md](in-progress-work-plans/tier-11-magic-gear-plan.md):
  tier-11 god staff and combination staff direction.
- [work-items.md](in-progress-work-plans/work-items.md):
  current implementation queue and completed-state rollup.
- [world-layer-capacity-exploration-plan.md](in-progress-work-plans/world-layer-capacity-exploration-plan.md):
  signed layered-coordinate architecture, map-format divergence, geographic
  alignment, expandable signed levels, native loader direction, Preservation
  baseline conversion, capacity audit, and migration constraints.

## Proposed Work Plans

- [Japanese-inspired region](proposed-work-plans/japanese-inspired-region.md)
  covers the capital, scenery, regional resources, Fishing and Cooking.
  Proposed combat additions include [Herblaw bombs](proposed-work-plans/japanese-inspired-region.md#herblaw-bombs)
  and [ninja scrolls](proposed-work-plans/japanese-inspired-region.md#ninja-scrolls)
  made through [Blessing at Kami shrines](proposed-work-plans/japanese-inspired-region.md#kami-shrines-and-blessing).
  See the [selected ingredients](proposed-work-plans/japanese-inspired-region.md#regional-ingredients)
  and the [NPC index](proposed-work-plans/japanese-inspired-region.md#npc-index)
  for the three factions, combat levels 81–100 and folklore encounters.

- [Cooking overhaul and personal pantries](proposed-work-plans/cooking-pantry.md)
  covers bulk cooking at ranges, campfire restrictions, meal benefits and a possible XP bonus.

- [NPC offensive Power assignments](proposed-work-plans/npc-offensive-powers/README.md):
  complete explicit powers, current/proposed damage ceilings, selection weights and preserved exceptions.

- [Exact NPC attack loadouts and tags](proposed-work-plans/npc-attack-loadouts/README.md):
  298 primary/style assignments, elemental/divine metadata and protected encounter boundaries.

- [NPC offense and style audit](proposed-work-plans/npc-offense-style-audit/README.md):
  current magic/ranged users, specialist behavior gaps, candidate changes and full 298-NPC audit.

- [NPC defense assignments](proposed-work-plans/npc-defense-roster/README.md):
  complete 298-NPC family/band draft with current values, assigned values and exceptions.

## Completed Work Plans

- [Persistent item charges and safe transfers](completed-work-plans/persistent-item-charges.md)
  records the accepted private implementation, test results and remaining production checks.

- [altar-enchantment-and-conversion-plan.md](completed-work-plans/altar-enchantment-and-conversion-plan.md):
  implemented rune-altar enchanting, item-tier gates, and god knight conversion.
- [aoe-scythe-weapon-plan.md](completed-work-plans/aoe-scythe-weapon-plan.md):
  implemented melee scythe line and NPC-only adjacent cleave behavior.
- [entrana-safety-deposit-box-plan.md](completed-work-plans/entrana-safety-deposit-box-plan.md):
  implemented Entrana restriction helper and Safety Deposit Box flow.
- [fishing-rework-plan.md](completed-work-plans/fishing-rework-plan.md):
  implemented rod-tier and location-pool Fishing rework record.
- [geode-and-gathering-spirit-plan.md](completed-work-plans/geode-and-gathering-spirit-plan.md):
  implemented geode and key-half tree work with deferred spirit notes.
- [migration-regression-audit.md](completed-work-plans/migration-regression-audit.md):
  completed migration recovery record and guardrail notes.
- [pvm-population-and-cluster-plan.md](completed-work-plans/pvm-population-and-cluster-plan.md):
  implemented pre-release PvM population passes and remaining expansion notes.
- [cleric-spellbook-implementation-plan.md](completed-work-plans/cleric-spellbook-implementation-plan.md):
  completed twelve-spell Cleric and Blessing launch implementation released in
  `v0.2.64`.
- [devotion-destruction-blessing-audit.md](completed-work-plans/devotion-destruction-blessing-audit.md):
  implemented Devotion, blessing, destruction, and Bonecrusher corrections
  released in `v0.2.55`.
- [production-ui-remember-input-plan.md](completed-work-plans/production-ui-remember-input-plan.md):
  implemented Remember last input and Keep open production preferences.
- [rune-crafting-xp-redesign-analysis.md](completed-work-plans/rune-crafting-xp-redesign-analysis.md):
  implemented diminishing-return Enchanting rune XP model.
- [hostile-npc-projectile-reach-audit.md](completed-work-plans/hostile-npc-projectile-reach-audit.md):
  implemented projectile cover policy, including player-permeable and
  hostile-blocking fences.
- [soul-altar-layered-map-gap-investigation.md](completed-work-plans/soul-altar-layered-map-gap-investigation.md):
  completed layered Soul Altar visual-coordinate correction.
- [classic-scape-combat-refactor-audit-2026-08-05.md](completed-work-plans/classic-scape-combat-refactor-audit-2026-08-05.md):
  completed source audit that led to the closed A01-A11 combat modernization
  program.
- [code-health-audit-2026-07-12.md](completed-work-plans/code-health-audit-2026-07-12.md):
  completed code-health audit and B01-B11 follow-up record.
- [renderer-material-family-foundation-plan.md](completed-work-plans/renderer-material-family-foundation-plan.md)
  and [renderer-retention-characterization-plan.md](completed-work-plans/renderer-retention-characterization-plan.md):
  accepted renderer sub-milestones retained as implementation history.
- [archive/](completed-work-plans/archive/):
  older historical plans, completed tasklists, migration notes, audits, and the
  former Core World Editor/World Builder plans. Active editor work belongs to
  the independent RSC World Editor repositories.

## Rough Drafts

- [Rebirth Visual Overhaul](rough-drafts/rebirth-visual-overhaul.md):
  speculative prestige/soul-transfer concept with a modern visual sister world;
  retained for future discussion, not an official roadmap item.

- [bank-tag-filter-plan.md](rough-drafts/bank-tag-filter-plan.md):
  deferred bank tag/filter quality-of-life idea.
- [carapace-expansion-notes.md](rough-drafts/carapace-expansion-notes.md):
  early poison offense, poison mitigation, and bug-enemy expansion direction
  for the carapace armor family.
- [enchanted-robe-effects-plan.md](rough-drafts/enchanted-robe-effects-plan.md):
  exploratory altar-bound robe effect notes and tier scaling ideas.
- [herblaw-potion-rework-plan.md](rough-drafts/herblaw-potion-rework-plan.md):
  square-one Herblaw and potion redesign draft.
- [slayer-guild-rough-draft-plan.md](rough-drafts/slayer-guild-rough-draft-plan.md):
  superseded historical Monster Slayer Guild rough draft.

## Info

- [ai-operability-routing-audit-2026-08-13.md](info/ai-operability-routing-audit-2026-08-13.md):
  AI navigation and change-safety audit with task routing and verification
  matrices.
- [classic-scape-model-to-sprite-tool-audit.md](info/classic-scape-model-to-sprite-tool-audit.md):
  full-history audit of Classic-Scape's alleged 3D-model-to-RSC-sprite tool,
  its actual Sprite Studio and frame-capture utilities, and adoption needs.
- [change-history.md](info/change-history.md): consolidated major-change record.
- [code-size-and-indexing-audit-2026-08-13.md](info/code-size-and-indexing-audit-2026-08-13.md):
  completed sizing/navigation audit and current extract-only-when-needed
  guidance.
- [client-sprite-reference.md](info/client-sprite-reference.md): custom sprite
  reference, authentic item icon offsets, and equipment palette export notes.
- [combat-equipment-spec.md](info/combat-equipment-spec.md): combat stat,
  armor budget, poison, and debuff stacking rules.
- [compatibility-only-content.md](info/compatibility-only-content.md): dormant
  item families, quest exceptions, and retired systems kept for compatibility.
- [dev-admin-commands.md](info/dev-admin-commands.md): development account roles
  and practical command reference.
- [dual-element-spells.md](info/dual-element-spells.md): current dual-element
  spell implementation and effect identities.
- [documentation-audit-2026-08-21.md](info/documentation-audit-2026-08-21.md):
  documentation-to-runtime reconciliation and active-work priorities.
- [enemy-ids.md](info/enemy-ids.md): builder-facing attackable NPC ID reference.
- [fishing-spot-map.md](info/fishing-spot-map.md): live fishing spot coordinate
  source list.
- [god-knight-equipment-audit.md](info/god-knight-equipment-audit.md): god
  knight equipment source and tuning record.
- [Recoil and Thorns](info/recoil-and-thorns.md) covers damage returned on direct hits and the Cleric balance choice.
- [jewelry-and-retired-robe-effects.md](info/jewelry-and-retired-robe-effects.md):
  current jewelry effects and robe effects retired from cloth armor.
- [new-ideas-and-issues.md](info/new-ideas-and-issues.md): intake list for
  ideas and regressions before they become scoped work.
- [object-ids.md](info/object-ids.md): builder-facing scenery/object ID reference.
- [pvm-npc-cluster-audit.md](info/pvm-npc-cluster-audit.md): hostile-NPC
  proximity audit and Wilderness population view.
- [server-build-source-of-truth.md](info/server-build-source-of-truth.md):
  authoritative Ant server build, dependency, artifact, and Gradle-drift reference.
- [testing-quick-reference.md](info/testing-quick-reference.md): compact test
  and field-validation reference.
- [worship-skill-compatibility.md](info/worship-skill-compatibility.md):
  player-facing Worship terminology and the Prayer-named identifiers retained
  for save, database, protocol, and integration compatibility.

## Current Repository Shape

Active MyWorld workflow:

- `Makefile`: root MyWorld task aliases.
- `scripts/`: current build, check, run, reset, test, and benchmark wrappers.
- `tools/generators/`: authored generated-data sources and generator code.
- `tools/benchmarks/`: current benchmark helpers.
- `tools/vendor/apache-ant-1.10.5/`: repo-bundled Ant launcher used by the
  current script wrappers.
- `tests/myworld/`: current MyWorld validation suite.
- `docs/hosting/`: private-server hosting documentation.
- `docs/workspaces/`: AI/contributor worktree setup and workspace scopes.
- `docs/releases/`: player packaging, hosted-alpha, and publication checklists.
- `server/myworld.conf`: active local server config.
- `server/connections.conf`: required shared connection config.
- `server/inc/sqlite/myworld_seed.db`: canonical local SQLite seed.
- `server/inc/sqlite/myworld_dev.db`: local dev database state.
- `server/plugins/com/openrsc/server/plugins/custom/myworld/`: preferred
  namespace for MyWorld-owned runtime content.

Compatibility areas:

- `dev/myworld/`: compatibility wrappers for older local commands. Its
  `assets/` subtree remains the active visual asset source loaded by the
  client. New tools, tests, and planning docs should not be added there.
- Broad inherited server/client packages can still be changed when needed, but
  new MyWorld-specific handlers should prefer `custom/myworld`.

Archived reference:

- `legacy/`: single root archive for unmaintained inherited clients, old
  Windows portable tooling, old CI/database helpers, IDE metadata, and stray
  root artifacts.
- `docs/myworld/completed-work-plans/archive/`: old MyWorld planning docs and
  detailed audits.
- `legacy/docs/inherited-openrsc/`: inherited OpenRSC/Cabbage docs, launchers,
  configs, SQLite seeds, and Make recipes.

## Validation

Use these before and after structural cleanup:

```bash
make check
python3 ./tests/myworld/test-standalone-layout.py
make build-server
```

Run the full suite when local ports are clear:

```bash
make test
```
