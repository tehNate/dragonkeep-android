# Dragonkeep — PROJECT.md (Save State)

## Last Updated: 2026-06-05

---

## What Is This?

**Dragonkeep** is an Android RPG set in the land of **Ashenmoor**. You play as a **Dragonwalker**, the last of an ancient order, tasked with freeing five imprisoned dragons from corrupted castles. The game plays like Dragon Quest on the overworld (top-down exploration, NPC dialogue) with Mario-style side-scrolling castle dungeons. Every NPC is powered by an on-device LLM (Qwen3.5) that remembers conversations across sessions.

---

## Architecture Overview

```
┌─────────────────────────────────────────────────────┐
│                    MAIN SCREEN                       │
│  ┌──────────┐  ┌──────────┐  ┌──────────┐          │
│  │ AI Toggle │  │ 0.8B/2B  │  │   Play   │  Chars   │
│  └──────────┘  └──────────┘  └──────────┘          │
│  ┌──────────────────────────────────────┐           │
│  │ Class Selector: Warrior/Archer/Wizard│           │
│  └──────────────────────────────────────┘           │
│  ┌──────────────────────────────────────┐           │
│  │          Chat with AI Assistant      │           │
│  └──────────────────────────────────────┘           │
└─────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────┐
│                  GAME ACTIVITY                       │
│  ┌─────────────────────────────────────────────┐    │
│  │            OVERWORLD MODE                    │    │
│  │  • 4-directional movement                   │    │
│  │  • Village hub with NPCs                    │    │
│  │  • 5 castle portals                         │    │
│  │  • Dragon ability terrain traversal         │    │
│  │  • Random LLM events every 45s              │    │
│  └─────────────────────────────────────────────┘    │
│  ┌─────────────────────────────────────────────┐    │
│  │           PLATFORMER MODE                    │    │
│  │  • Castle-themed templates                  │    │
│  │  • Warden boss at dungeon end               │    │
│  │  • Dragon companion freed after boss        │    │
│  │  • Double jump with Thunder Jump            │    │
│  └─────────────────────────────────────────────┘    │
│  ┌─────────────────────────────────────────────┐    │
│  │           COMBAT MODE (DQ-style)             │    │
│  │  • Turn-based: Attack/Magic/Item/Flee       │    │
│  │  • MP system, class-based stats             │    │
│  │  • LLM battle descriptions                  │    │
│  │  • Boss special attacks, rewards             │    │
│  └─────────────────────────────────────────────┘    │
│  ┌─────────────────────────────────────────────┐    │
│  │           QUEST SYSTEM                       │    │
│  │  • LLM-generated quests from village NPCs   │    │
│  │  • Types: Fetch, Deliver, Explore, Slay     │    │
│  │  • Progress via random events               │    │
│  │  • Turn-in for gold + XP rewards            │    │
│  └─────────────────────────────────────────────┘    │
│  ┌─────────────────────────────────────────────┐    │
│  │           ACHIEVEMENT SYSTEM                 │    │
│  │  • 22 achievements, 6 categories            │    │
│  │  • Secret achievements for milestones       │    │
│  │  • Notification banner on unlock            │    │
│  └─────────────────────────────────────────────┘    │
└─────────────────────────────────────────────────────┘
```

---

## Tech Stack

| Layer | Tech |
|-------|------|
| Language | Kotlin (app), C++ (JNI bridge) |
| LLM | Qwen3.5 0.8B GGUF Q4_K_M (~608MB) |
| Alt LLM | Qwen3.5 2B GGUF Q4_K_M (~1.3GB) for 2GB+ RAM devices |
| Inference | llama.cpp b9518 with Vulkan GPU offload |
| JNI | `llama_bridge.cpp` → `InferenceEngine.kt` |
| Rendering | Android Canvas (SurfaceView + game thread) |
| Build | Gradle 8.9, AGP 8.7.0, Kotlin 2.0.21, NDK 27 |
| Target | arm64-v8a, API 28+ |
| APK | `/root/APK/game.apk` (32MB debug, model downloaded separately) |

---

## Source Layout

```
app/src/main/java/com/example/qwennpu/
├── MainActivity.kt              — Main screen: class selector, AI toggle, chat UI
├── InferenceEngine.kt           — LLM singleton: JNI wrapper, model download, generate
├── HardwareDetector.kt          — CPU/RAM/NPU/Vulkan auto-detection
├── ChatAdapter.kt               — Chat RecyclerView adapter
├── ChatMessage.kt               — Chat message data class
├── DocumentParser.kt            — PDF/DOCX/TXT text extraction
└── game/
    ├── GameActivity.kt          — Game host: dialogue overlay, event banner, LLM toggle
    ├── GameSurfaceView.kt       — Game loop, mode switching, boss/dragon logic, double jump
    ├── OverworldWorld.kt        — Ashenmoor map: terrain, castles, portals, ability bypass
    ├── OverworldRenderer.kt     — Overworld rendering: terrain effects, portal labels, HUD
    ├── GameWorld.kt             — Platformer physics, collision, warden/dragon tracking
    ├── GameRenderer.kt          — Platformer rendering: fire/shadow/water tiles, boss glow
    ├── PlatformerGenerator.kt   — 6 template sets, castle-themed, boss/dragon placement
    ├── Player.kt                — Player entity, CharacterClass enum, DragonAbility enum
    ├── NPC.kt                   — 18 NPCs: Castle enum, speechStyle, factory methods
    ├── PlayerSaveManager.kt     — SharedPreferences: player state, abilities, LLM toggle
    ├── CharacterMemory.kt       — Memory data classes (CharacterMemory, MemoryEntry, PlayerFacts)
    ├── CharacterMemoryManager.kt— Per-NPC JSON memory: file I/O, decay, summarization
    ├── LlmGameBridge.kt         — LLM dialogue/events/quests/combat, memory injection, fallback events
    ├── DialogueSystem.kt        — Dialogue state machine, conversation pair tracking
    ├── EventGenerator.kt        — Timed random events, LLM and fallback modes, quest progress
    ├── CharacterSelectActivity.kt— NPC grid + chat, memory save on close
    ├── TileMap.kt               — Tile grid (width × height × tileSize)
    ├── Camera.kt                — Camera follow + clamp to world edges
    ├── GameEvent.kt             — Event data class (title, desc, type, effect)
    ├── Achievement.kt           — Achievement data class (id, name, icon, unlocked)
    ├── AchievementManager.kt    — 22 achievements, check logic, persistence
    ├── Quest.kt                 — Quest data class (type, status, progress, rewards)
    ├── QuestManager.kt          — Quest lifecycle, LLM generation, persistence
    ├── CombatState.kt           — Combat data classes (Enemy, CombatState, CombatAction)
    └── CombatManager.kt         — Turn-based combat logic, damage calc, rewards

app/src/main/cpp/
├── CMakeLists.txt               — Native build: llama.cpp + Vulkan
└── llama_bridge.cpp             — JNI bridge: nativeInit, nativeEvaluate, nativeRelease

llama.cpp-src/                   — Full llama.cpp source (b9518)
story.md                         — Complete game guide (narrative + technical reference)
```

---

## Game Systems

### 1. Character Classes

Selected on main screen via spinner. Default: WARRIOR. Persists across sessions.

| Class | HP | Speed | Jump | Color | Description |
|-------|-----|-------|------|-------|-------------|
| WARRIOR | 150 | 180 | -380 | Red | High HP, strong melee |
| ARCHER | 100 | 220 | -420 | Green | Fast, agile |
| WIZARD | 80 | 160 | -360 | Purple | Low HP, powerful magic |

HP scales: `baseHP + (level-1) * 10`. XP per level: `level * 100`.

### 2. Dragon Abilities

Unlocked by defeating castle wardens and freeing dragons.

| Ability | Dragon | Castle | Effect |
|---------|--------|--------|--------|
| FLAME_DASH | Ignis | Emberhold | Pass through fire barriers |
| WATER_WALK | Saphros | Tidecrypt | Cross shallow water tiles |
| THUNDER_JUMP | Voltrix | Stormspire | Double jump in platformer |
| VINE_GRAPPLE | Thornveil | Rootmaze | Swing across gaps |
| SHADOW_PHASE | Nocturne | Voidkeep | Pass through shadow walls |

### 3. Five Castles & Dragons

| Castle | Element | Dragon | Warden | Difficulty |
|--------|---------|--------|--------|------------|
| Emberhold | Fire | Ignis | Cinderhelm | 1 |
| Tidecrypt | Water | Saphros | Tidemaw | 2 |
| Stormspire | Lightning | Voltrix | Stormcrest | 3 |
| Rootmaze | Nature | Thornveil | Rootmaw | 2 |
| Voidkeep | Shadow | Nocturne | Voidshade | 5 |

### 4. Terrain Types

**Overworld:**
| Terrain | Solid | Notes |
|---------|-------|-------|
| GRASS | No | Base terrain |
| WATER | Yes | Passable with Water Walk |
| DEEP_WATER | Yes | Always solid |
| MOUNTAIN | Yes | Border terrain |
| PATH | No | Roads between areas |
| TREE | Yes | Forest decoration |
| WALL | Yes | Town walls |
| PORTAL | No | Castle entrances |
| TOWN_FLOOR | No | Village interior |
| FIRE_BARRIER | Yes | Passable with Flame Dash |
| SHADOW_WALL | Yes | Passable with Shadow Phase |

**Platformer tiles:** 0=air, 1=ground, 2=platform, 3=exit, 4=fire (damage), 5=water, 6=shadow (damage)

### 5. NPC Roster (18 NPCs)

**Overworld NPCs:**
| ID | Name | Type | Location | Speech Style |
|----|------|------|----------|-------------|
| merchant_1 | Bazaar | merchant | Village | "eh", "my friend", exaggerates |
| guard_1 | Captain Ironfist | guard | Village | Military cadence, "sir", short sentences |
| villager_1 | Old Willow | villager | Village | Rambling, "dear", trails off |
| blacksmith_1 | Forge | blacksmith | Forge | "aye", "lad/lass", metal metaphors |
| dragon_watcher | Ember | dragon | Mountain | Slow, "young one", ancient wisdom |

**Castle NPCs (inside dungeons):**
| ID | Name | Type | Speech Style |
|----|------|------|-------------|
| mysterious_1 | The Hooded Figure | mysterious | Cryptic riddles, "perhaps" |
| fairy_1 | Lumina | fairy | Sing-song, "oh!", bubbly |
| witch_1 | Morgana | witch | "darling", cackles, theatrical |

**Corrupted Wardens (boss NPCs):**
| ID | Name | Castle | Speech Style |
|----|------|--------|-------------|
| warden_fire | Cinderhelm | Emberhold | Fragmented, half-noble half-monster |
| warden_water | Tidemaw | Tidecrypt | Gurgling poetry, water metaphors |
| warden_lightning | Stormcrest | Stormspire | Frantic dashes, "ZAP!", erratic |
| warden_nature | Rootmaw | Rootmaze | Slow, organic, botanical decay |
| warden_shadow | Voidshade | Voidkeep | Calm, rational, terrifyingly reasonable |

**Dragon Companions (freed after boss):**
| ID | Name | Castle | Speech Style |
|----|------|--------|-------------|
| dragon_fire | Ignis | Emberhold | "BURN!", exclamation marks, eager |
| dragon_water | Saphros | Tidecrypt | Calm, "the current tells me", measured |
| dragon_lightning | Voltrix | Stormspire | "ZAP!", hyperactive, competitive |
| dragon_nature | Thornveil | Rootmaze | "dear child", botanical metaphors, soft |
| dragon_shadow | Nocturne | Voidkeep | Whispers, ellipses, melancholy |

### 6. Character Memory System

Each NPC has a persistent JSON memory file at:
```
context.filesDir/character_memory/{npc_id}.json
```

**Memory structure:**
```json
{
  "character_id": "witch_1",
  "last_conversation": 1717500000000,
  "memories": [
    {
      "timestamp": 1717500000000,
      "bullets": ["Talked about potions", "Player asked about the castle"],
      "game_facts": ["Player freed Ignis from Emberhold"]
    }
  ],
  "player_facts": {
    "name": null,
    "likes": ["dragons", "potions"],
    "recent_activities": ["freed Ignis", "explored Emberhold"]
  }
}
```

**Memory decay:**
| Age | Weight | In Prompt? |
|-----|--------|-----------|
| Today | 1.0 | Yes, "Today" |
| Yesterday | 0.7 | Yes, "Yesterday" |
| 2 days | 0.4 | Yes, "A couple days back" |
| 3-6 days | 0.15 | Yes, "Earlier this week" |
| 7+ days | 0.0 | Pruned |

**Caps:** 12 memories max, 10 game facts, 8 likes.

**Summarization:** After each dialogue ends, LLM generates 2-3 bullet points. Fallback: keyword extraction.

### 7. LLM Enable/Disable Toggle

Toggle switch on main screen. Default: ON. Persists in SharedPreferences.

**When OFF:**
- No LLM initialization, no model download
- Chat input hidden in all screens
- NPC dialogue shows greeting only
- Random events use 8 fallback canned events
- Game still fully playable (overworld, platforming, bosses, dragons)

**Fallback events:**
- "A Strange Sound" (none)
- "Lucky Find" (gold+5)
- "Minor Injury" (damage+3)
- "Herbal Remedy" (heal+10)
- "Dragon Mark" (none)
- "Merchant's Cart" (gold+8)
- "Hollow Whispers" (damage+5)
- "Ancient Shrine" (heal+15)

### 8. LLM Integration

**Dialogue flow:**
```
Player talks → LlmGameBridge.generateDialogue()
  → Load memory from CharacterMemoryManager
  → Build prompt: system + speechStyle + memories + history + user message
  → InferenceEngine.generate(prompt)
  → Callback to UI
  → On dialogue end: summarize conversation → save to memory file
```

**Event flow:**
```
EventGenerator.update() every 45s
  → If LLM disabled: pick random fallback event
  → If LLM enabled: LlmGameBridge.generateEvent()
    → Build Ashenmoor lore-aware prompt with dragon progress
    → Parse TITLE: | DESC: | EFFECT: format
  → Apply effect (gold/heal/damage)
  → Show event banner in UI
```

### 9. Hardware Auto-Detection

`HardwareDetector.kt` on startup:
- **RAM**: Total and available. Recommends 0.8B for <1.8GB free, 2B for 1.8GB+
- **CPU**: Big/little core count, max frequency, cluster IDs via /sys/devices/system/cpu
- **NNAPI**: Queries NeuralNetworks API for NPU, GPU, DSP devices
- **Vulkan**: Version detection (1.0-1.3) via PackageManager features
- **CPU features**: NEON, SVE, SVE2, ASIMD from /proc/cpuinfo

### 10. Save System

All state in SharedPreferences (`game_prefs`):

| Key | Type | Purpose |
|-----|------|---------|
| `player_x` | Float | Overworld X position |
| `player_y` | Float | Overworld Y position |
| `player_health` | Int | Current HP |
| `player_gold` | Int | Gold |
| `player_level` | Int | Level |
| `player_xp` | Int | Current XP |
| `player_class` | String | WARRIOR/ARCHER/WIZARD |
| `freed_dragons` | JSON Array | Castle names of freed dragons |
| `defeated_wardens` | JSON Array | Castle names of defeated wardens |
| `dragon_abilities` | JSON Array | Unlocked ability names |
| `unlocked_chars` | JSON Array | NPC IDs the player has met |
| `llm_enabled` | Boolean | LLM toggle state |

Per-character memory: `character_memory/{npc_id}.json` files.

---

## World Map

```
                    [Stormspire] (diff 3)
                         |
    [Emberhold]  --- [VILLAGE] --- [Tidecrypt] (diff 2)
    (diff 1)        /    |    \
              [Rootmaze] [Forge] [Ember's Peak]
              (diff 2)          (Watcher Dragon)
                    \    |    /
                  [Voidkeep] (diff 5)
```

Portal positions in OverworldWorld.kt:
- Emberhold: (15, 12)
- Tidecrypt: (80, 40)
- Stormspire: (50, 8)
- Rootmaze: (12, 55)
- Voidkeep: (50, 70)

---

## Platformer Template System

Each castle has themed templates (10 tiles wide, variable height):

**Generic:** flat, gap, platforms, stairs, enemies, coins, double_plat, step_up
**Fire (Emberhold):** fire_plat, lava_river, fire_stairs, fire_row
**Water (Tidecrypt):** water_gap, floating, waterfall, water_stairs
**Lightning (Stormspire):** storm_plat, wind_tunnel, lightning_stairs
**Nature (Rootmaze):** vine_gap, canopy, thorn_path, nature_stairs
**Shadow (Voidkeep):** void_gap, shadow_plat, dark_corridor, shadow_stairs

Generation algorithm:
1. FLAT_GROUND spawn pad (12 tiles)
2. Pick random template from castle-themed pool
3. Stitch to right of previous
4. Repeat for N segments (3 + difficulty, max 8)
5. EXIT template with portal (tile 3)
6. Place Hooded Figure NPC early
7. Place castle-specific NPC mid-dungeon
8. Place Warden boss near exit
9. Place Dragon companion near exit

---

## Rendering

**Overworld:**
- Camera-culled tile rendering
- Animated water waves, fire flicker, shadow pulse
- Portal tiles show 4-char castle abbreviation
- Player sprite uses class color
- Direction indicator dot on player
- NPC colored circles with name labels
- Warden NPCs glow red, dragon NPCs shimmer gold
- HUD: class, level, HP, gold, XP, dragons freed count
- Minimap (top-right corner)

**Platformer:**
- Fire tiles: flickering orange with glow
- Water tiles: animated blue waves
- Shadow tiles: pulsing purple
- Exit portal: pulsing purple with "EXIT" label
- Warden NPCs: red glow aura
- Dragon NPCs: golden shimmer aura
- HUD: class, level, HP, gold, XP, castle name, warden status

---

## Build & Deploy

```bash
cd /root/game_test
./gradlew assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk /root/APK/game.apk
```

Native build: llama.cpp with Vulkan, arm64-v8a only, NDK 27, C++20.

---

## Key Files for Modification

| Want to change... | Edit... |
|-------------------|---------|
| NPC personality/lingo | `NPC.kt` — `systemPrompt` and `speechStyle` fields |
| Character classes | `Player.kt` — `CharacterClass` enum |
| Dragon abilities | `Player.kt` — `DragonAbility` enum |
| Castle locations | `OverworldWorld.kt` — `castlePortals` list |
| Dungeon templates | `PlatformerGenerator.kt` — template functions |
| Overworld terrain | `OverworldWorld.kt` — `buildOverworld()` |
| Event generation | `LlmGameBridge.kt` — `buildEventPrompt()` |
| Fallback events | `LlmGameBridge.kt` / `EventGenerator.kt` — `fallbackEvent()` |
| Memory decay rules | `CharacterMemoryManager.kt` — `getMemoryWeight()` |
| LLM prompts | `LlmGameBridge.kt` — `buildDialoguePrompt()` |
| Rendering | `OverworldRenderer.kt` / `GameRenderer.kt` |
| HUD display | `OverworldRenderer.kt` / `GameRenderer.kt` — `drawHUD()` |
| Main screen UI | `activity_main.xml` + `MainActivity.kt` |
| Game UI | `activity_game.xml` + `GameActivity.kt` |
| Character select | `activity_character_select.xml` + `CharacterSelectActivity.kt` |
