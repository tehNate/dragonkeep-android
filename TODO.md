# TODO.md — Dragonkeep

## Status Legend
- [ ] Not started
- [~] In progress
- [x] Done

---

## Phase 1: Fix Build Errors
- [x] Fix duplicate Intent import in MainActivity.kt (line 5)
- [x] Fix Int/Float type mismatches in GameRenderer.kt (lines 36, 38, 40, 41)

## Phase 2: Documentation
- [x] Write PROJECT.md (comprehensive save state with all systems)
- [x] Write TODO.md
- [x] Write story.md (complete game guide: narrative + technical reference)

## Phase 3: Core Data Model
- [x] Player.kt — Direction enum (UP, DOWN, LEFT, RIGHT)
- [x] Player.kt — CharacterClass enum (WARRIOR, ARCHER, WIZARD) with stats
- [x] Player.kt — DragonAbility enum (5 abilities) with castle mapping
- [x] Player.kt — jumpCount/maxJumps for double jump support
- [x] Player.kt — unlockedAbilities, freedDragons, defeatedWardens sets
- [x] Player.kt — applyClassStats(), addXp(), xpForNextLevel()
- [x] NPC.kt — LocationType enum (OVERWORLD, PLATFORMER, BOTH)
- [x] NPC.kt — Castle enum (EMBERHOLD, TIDECRYPT, STORMSPIRE, ROOTMAZE, VOIDKEEP)
- [x] NPC.kt — isDragon, isWarden flags
- [x] NPC.kt — speechStyle field for lingo instructions
- [x] NPC.kt — 18 NPC factory methods with Ashenmoor lore prompts
- [x] NPC.kt — wardenForCastle(), dragonForCastle() helpers

## Phase 4: Overworld System
- [x] OverworldWorld.kt — Ashenmoor 100×80 tile map
- [x] Terrain types: grass, water, deep_water, mountain, path, tree, wall, portal, town, fire_barrier, shadow_wall
- [x] 5 named castle portals with positions
- [x] Village hub with walls and town floor
- [x] Paths connecting village to all castles
- [x] Water bodies, forests, mountain borders
- [x] Fire barriers near Emberhold (bypass with Flame Dash)
- [x] Shadow walls near Voidkeep (bypass with Shadow Phase)
- [x] NPC placement: village NPCs + Ember on mountain peak
- [x] isSolidForPlayer() — dragon ability terrain bypass
- [x] getCastleNameAt() for portal labels
- [x] Portal detection with Castle enum mapping

## Phase 5: Overworld Rendering
- [x] OverworldRenderer.kt — camera-culled tile rendering
- [x] Animated water waves, fire flicker, shadow pulse, deep water
- [x] Portal tiles show 4-char castle abbreviation
- [x] Player sprite uses class color
- [x] Direction indicator dot on player
- [x] NPC colored circles with name labels
- [x] Warden NPC color (red)
- [x] Dragon NPC color (gold)
- [x] Nearby NPC prompt: "[TAP] Talk to X"
- [x] Portal prompt: "[TAP] Enter CastleName"
- [x] HUD: class label, level, HP bar, gold, XP progress, dragons freed count
- [x] Minimap with all terrain types including fire/shadow

## Phase 6: Game Mode Switching
- [x] GameMode enum (OVERWORLD, PLATFORMER)
- [x] GameSurfaceView.kt — game loop + mode switching
- [x] Fade transition between modes
- [x] Castle tracking through transitions (pendingCastle)
- [x] Portal enter triggers PLATFORMER transition
- [x] Exit reached triggers OVERWORLD transition

## Phase 7: Platformer System
- [x] GameWorld.kt — physics, collision, gravity
- [x] GameWorld.kt — castle field, wardenDefeated, dragonFreed tracking
- [x] GameWorld.kt — defeatWarden(), freeDragon() methods
- [x] GameWorld.kt — fire/shadow tile damage over time
- [x] GameWorld.kt — jumpCount reset on grounded
- [x] GameRenderer.kt — fire flicker, water wave, shadow pulse effects
- [x] GameRenderer.kt — exit portal pulsing with "EXIT" label
- [x] GameRenderer.kt — warden glow aura, dragon shimmer aura
- [x] GameRenderer.kt — HUD with castle name and warden status
- [x] Double jump with Thunder Jump ability

## Phase 8: Platformer Generator
- [x] PlatformerGenerator.kt — generic templates (8 types)
- [x] Fire templates for Emberhold (4 types)
- [x] Water templates for Tidecrypt (4 types)
- [x] Lightning templates for Stormspire (3 types)
- [x] Nature templates for Rootmaze (4 types)
- [x] Shadow templates for Voidkeep (4 types)
- [x] Castle parameter selects template set
- [x] Hooded Figure placed in all dungeons
- [x] Castle-specific NPC placed mid-dungeon
- [x] Warden boss placed near exit
- [x] Dragon companion placed near exit
- [x] Player stats carried over from overworld

## Phase 9: Boss & Dragon System
- [x] Talking to Warden marks as defeated
- [x] Defeating Warden + exiting dungeon frees dragon
- [x] Dragon ability added to player on free
- [x] Progress synced from platformer to overworld
- [x] Toast notifications for warden defeat and dragon free
- [x] PlayerSaveManager.savePlayer() called after dragon unlock

## Phase 10: Character Select Screen
- [x] CharacterSelectActivity.kt — grid layout of all NPCs
- [x] Locked/unlocked states
- [x] Dragon-specific unlock hints ("defeat Emberhold")
- [x] Warden-specific unlock hints ("clear Emberhold")
- [x] NPC colors for all types including warden
- [x] Chat overlay with NPC dialogue
- [x] Memory save on chat close

## Phase 11: Persistence
- [x] PlayerSaveManager.kt — SharedPreferences save/load
- [x] Player state: x, y, health, gold, level, xp
- [x] Character class persistence
- [x] Freed dragons persistence (JSON array)
- [x] Defeated wardens persistence (JSON array)
- [x] Unlocked abilities persistence (JSON array)
- [x] Unlocked characters persistence (JSON array)
- [x] Overworld position save on mode transition
- [x] Full player save on pause/destroy

## Phase 12: Character Memory System
- [x] CharacterMemory.kt — data classes (CharacterMemory, MemoryEntry, PlayerFacts)
- [x] CharacterMemoryManager.kt — per-NPC JSON files in character_memory/
- [x] File I/O: load(), save() with JSONObject serialization
- [x] Memory decay: Today=1.0, Yesterday=0.7, 2 days=0.4, 3-6=0.15, 7+=prune
- [x] Caps: 12 memories, 10 game facts, 8 likes
- [x] addMemory(), addGameFact(), addPlayerLike()
- [x] buildMemoryPrompt() — formats memories for LLM injection
- [x] summarizeConversation() — LLM generates 2-3 bullet points
- [x] Fallback keyword extraction when LLM unavailable
- [x] LlmGameBridge loads memory before each dialogue
- [x] Memory injected into system prompt section
- [x] DialogueSystem returns conversation pairs on endDialogue()
- [x] GameActivity triggers memory save on dialogue end
- [x] CharacterSelectActivity triggers memory save on chat close

## Phase 13: NPC Speech Styles
- [x] Bazaar (merchant): "eh", "my friend", exaggerates, drops g's
- [x] Captain Ironfist (guard): "sir", military cadence, no contractions
- [x] Old Willow (villager): "dear", "you know", trails off, rambles
- [x] Forge (blacksmith): "aye", "lad/lass", metal/heat metaphors
- [x] Ember (watcher dragon): "young one", slow, ancient wisdom
- [x] Hooded Figure: cryptic, "perhaps", riddles
- [x] Lumina (fairy): "oh!", sing-song, bubbly
- [x] Morgana (witch): "darling", cackles, theatrical
- [x] Cinderhelm: fragmented, half-noble half-monster, CAPS
- [x] Tidemaw: gurgling poetry, water metaphors
- [x] Stormcrest: frantic dashes, "ZAP!", erratic
- [x] Rootmaw: slow, organic, botanical decay
- [x] Voidshade: calm, rational, terrifyingly reasonable
- [x] Ignis: "BURN!", exclamation marks, eager
- [x] Saphros: "the current tells me", measured, elegant
- [x] Voltrix: "ZAP!", hyperactive, competitive
- [x] Thornveil: "dear child", botanical metaphors, soft
- [x] Nocturne: whispers, ellipses, melancholy

## Phase 14: LLM Enable/Disable Toggle
- [x] PlayerSaveManager.isLlmEnabled() / setLlmEnabled()
- [x] Switch toggle on main screen status bar (default ON)
- [x] Persists across restarts
- [x] MainActivity: skip startup when disabled, hide model/download/chat UI
- [x] LlmGameBridge: return greeting when disabled, isLlmEnabled() check
- [x] GameActivity: hide input/send when disabled, skip LLM init
- [x] CharacterSelectActivity: hide input/send when disabled, skip LLM init
- [x] EventGenerator: 8 fallback events when LLM disabled
- [x] Fallback events duplicated in LlmGameBridge for generateEvent()

## Phase 15: LLM Integration
- [x] LlmGameBridge.kt — ChatML prompt construction
- [x] speechStyle injection into system prompt
- [x] Memory injection into system prompt
- [x] Conversation history in prompt (up to 6 pairs)
- [x] Event generation with Ashenmoor lore
- [x] Dragon progress in event prompt
- [x] Structured event parsing (TITLE: | DESC: | EFFECT:)

## Phase 16: Hardware Detection
- [x] HardwareDetector.kt — RAM detection (total/available)
- [x] CPU topology (big/little cores, max frequency)
- [x] NNAPI device query (NPU, GPU, DSP)
- [x] Vulkan version detection (1.0-1.3)
- [x] CPU features (NEON, SVE, SVE2, ASIMD)
- [x] Model recommendation (0.8B for <1.8GB, 2B for 1.8GB+)

## Phase 17: Achievement System
- [x] Achievement.kt — data class (id, name, description, icon, unlocked, unlockedAt)
- [x] AchievementManager.kt — 22 achievements across 6 categories
- [x] Progress achievements: first_dragon, all_dragons, first_warden, all_wardens, all_abilities
- [x] Exploration achievements: all_npcs, all_castles, first_castle
- [x] Combat achievements: no_damage_boss, level_5, level_10, level_20
- [x] Quest achievements: first_quest, ten_quests, all_quest_types
- [x] Class achievements: warrior_clear, archer_clear, wizard_clear
- [x] Secret achievements: talk_ember_first, low_hp_survive, rich, first_kill, speed_kill
- [x] Persistence via SharedPreferences (JSON array of unlocked achievements)
- [x] Achievement notification banner in GameActivity (gold background, 4s auto-dismiss)
- [x] Achievement checks wired into GameSurfaceView (dragon freed, warden defeated, castle entered, level up, NPC talked, combat events)

## Phase 18: Dynamic Quest System
- [x] Quest.kt — data class with QuestType enum (FETCH, DELIVER, EXPLORE, SLAY, ESCORT)
- [x] QuestStatus enum (OFFERED, ACTIVE, COMPLETED, TURNED_IN, FAILED)
- [x] QuestManager.kt — quest lifecycle management
- [x] LLM quest generation via LlmGameBridge.generateQuest()
- [x] Fallback quests for each NPC type (merchant, guard, villager, blacksmith)
- [x] Quest progress tracking via EventGenerator (keywords match random events)
- [x] Quest persistence via PlayerSaveManager (JSON serialization)
- [x] Quest offering: 40% chance when talking to eligible NPCs
- [x] Quest turn-in: return to NPC after completion for gold + XP rewards
- [x] Quest banner UI (green background, 5s auto-dismiss)
- [x] Quest metadata: completed count, completed types tracked for achievements
- [x] talkedNpcs and enteredCastles tracking on Player for achievement checks

## Phase 19: Turn-Based Combat System
- [x] CombatState.kt — CombatAction enum (ATTACK, MAGIC, ITEM, FLEE)
- [x] CombatResult enum (ONGOING, VICTORY, DEFEAT, FLED)
- [x] Enemy data class (name, hp, attack, defense, magic, rewards, isBoss)
- [x] CombatState data class (player/enemy HP, MP, turn tracking, combat log)
- [x] CombatManager.kt — turn-based combat logic
- [x] Player attack: damage = playerATK - enemyDEF/2 + variance
- [x] Magic attack: damage = playerMagic*1.5 - enemyDEF/3, costs 8 MP
- [x] Item: heal 30 HP
- [x] Flee: 65% success (25% vs bosses)
- [x] Enemy turn: automatic counter-attack, 20% boss special attack chance
- [x] Victory: XP + gold rewards, level-up check
- [x] Defeat: lose 20% gold, respawn at half HP
- [x] MP system added to Player.kt (class-based: Wizard 50+level*5, Archer 30+level*3, Warrior 20+level*2)
- [x] Combat stats added to NPC.kt (baseAttack, baseDefense, baseHp)
- [x] GameMode.COMBAT added to GameSurfaceView
- [x] Combat overlay in activity_game.xml (enemy name/HP, combat log, player HP/MP, action buttons)
- [x] Combat UI in GameActivity (showCombat, updateCombatUI, showCombatResult)
- [x] LLM combat descriptions via LlmGameBridge.generateCombatDescription()
- [x] Fallback combat descriptions for each action type
- [x] Warden encounter triggers combat instead of instant defeat
- [x] Achievement checks integrated (first_kill, speed_kill, no_damage_boss, low_hp_survive)

## Phase 17: Main Screen
- [x] Chat UI with AI assistant
- [x] Class selector spinner (Warrior/Archer/Wizard)
- [x] AI toggle switch
- [x] Model size toggle (0.8B/2B)
- [x] Play Game button
- [x] Characters button
- [x] Hardware detail expandable panel
- [x] Download panel with progress bar

---

## Remaining / Future Work

### Polish
- [ ] Sound effects placeholder
- [ ] Screen orientation lock (landscape)
- [ ] Handle back button via OnBackPressedDispatcher (deprecated API)
- [ ] Dragon ability icons in HUD
- [ ] Castle progress indicator ("2/5 castles cleared")
- [ ] Minimap castle labels

### Gameplay
- [ ] Inventory system
- [ ] Multiple overworld maps / world map
- [ ] Sprite sheet animations
- [ ] Background music
- [ ] Save slots
- [ ] Dragon evolution / leveling
- [ ] Multiplayer castle raids
- [ ] Combat against regular dungeon enemies (not just Wardens)
- [ ] More quest types (escort, timed quests)
- [ ] Achievement gallery in CharacterSelectActivity

### Distribution
- [ ] Bundle model file with APK (assets or pre-install)
- [ ] Release signing key setup
- [ ] ProGuard/R8 rules for release
- [ ] App store metadata

---

## Build History

| Date | APK | Changes |
|------|-----|---------|
| 2026-06-05 | game.apk (32MB) | Initial full build: all systems, 18 NPCs, 5 castles, memory, toggle |
| 2026-06-05 | game.apk | Added achievement system (22 achievements), dynamic quest system (LLM-generated), turn-based combat (DQ-style) |
