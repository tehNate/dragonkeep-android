package com.example.qwennpu.game

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

enum class Terrain(val solid: Boolean, val label: String) {
    GRASS(false, "grass"),
    WATER(true, "water"),
    MOUNTAIN(true, "mountain"),
    PATH(false, "path"),
    TREE(true, "tree"),
    WALL(true, "wall"),
    PORTAL(false, "portal"),
    TOWN_FLOOR(false, "town"),
    FIRE_BARRIER(true, "fire"),
    SHADOW_WALL(true, "shadow"),
    DEEP_WATER(true, "deep_water")
}

data class CastlePortal(
    val castle: Castle,
    val x: Int,
    val y: Int,
    val difficulty: Int
)

class OverworldWorld(private val context: Context) {
    val tileMap = TileMap(100, 80, 32)
    val player: Player = PlayerSaveManager.loadPlayer(context)
    val camera = Camera()
    val npcs = mutableListOf<NPC>()
    val prefs: SharedPreferences = context.getSharedPreferences("game_prefs", Context.MODE_PRIVATE)
    val unlockedCharacters = mutableSetOf<String>()

    var pendingPortal: PortalInfo? = null
    var activeCastle: Castle = Castle.NONE

    data class PortalInfo(val name: String, val difficulty: Int, val castle: Castle = Castle.NONE)

    private val castlePortals = listOf(
        CastlePortal(Castle.EMBERHOLD, 15, 12, 1),
        CastlePortal(Castle.TIDECRYPT, 80, 40, 2),
        CastlePortal(Castle.STORMSPIRE, 50, 8, 3),
        CastlePortal(Castle.ROOTMAZE, 12, 55, 2),
        CastlePortal(Castle.VOIDKEEP, 50, 70, 5)
    )

    init {
        player.applyClassStats()
        loadUnlocked()
        buildOverworld()
    }

    private fun buildOverworld() {
        val tm = tileMap

        // Base grass
        for (y in 0 until tm.height) {
            for (x in 0 until tm.width) {
                tm.setTile(x, y, Terrain.GRASS.ordinal)
            }
        }

        // Mountain borders
        for (x in 0 until tm.width) {
            for (y in 0 until 3) tm.setTile(x, y, Terrain.MOUNTAIN.ordinal)
            for (y in tm.height - 3 until tm.height) tm.setTile(x, y, Terrain.MOUNTAIN.ordinal)
        }
        for (y in 0 until tm.height) {
            for (x in 0 until 3) tm.setTile(x, y, Terrain.MOUNTAIN.ordinal)
            for (x in tm.width - 3 until tm.width) tm.setTile(x, y, Terrain.MOUNTAIN.ordinal)
        }

        // Water bodies
        for (x in 60..75) {
            for (y in 30..38) tm.setTile(x, y, Terrain.WATER.ordinal)
        }
        for (x in 78..85) {
            for (y in 42..50) tm.setTile(x, y, Terrain.DEEP_WATER.ordinal)
        }
        for (x in 30..40) {
            for (y in 20..26) tm.setTile(x, y, Terrain.WATER.ordinal)
        }

        // Paths (connecting village to castles)
        // Main east-west road
        for (x in 15..85) {
            tm.setTile(x, 40, Terrain.PATH.ordinal)
            tm.setTile(x, 41, Terrain.PATH.ordinal)
        }
        // North road to Stormspire
        for (y in 8..40) {
            tm.setTile(50, y, Terrain.PATH.ordinal)
            tm.setTile(51, y, Terrain.PATH.ordinal)
        }
        // West road to Emberhold
        for (x in 15..50) {
            tm.setTile(x, 12, Terrain.PATH.ordinal)
            tm.setTile(x, 13, Terrain.PATH.ordinal)
        }
        // East road to Tidecrypt
        for (x in 50..85) {
            tm.setTile(x, 40, Terrain.PATH.ordinal)
        }
        // South road to Rootmaze
        for (y in 40..55) {
            tm.setTile(12, y, Terrain.PATH.ordinal)
            tm.setTile(13, y, Terrain.PATH.ordinal)
        }
        // Deep south to Voidkeep
        for (y in 40..70) {
            tm.setTile(50, y, Terrain.PATH.ordinal)
            tm.setTile(51, y, Terrain.PATH.ordinal)
        }

        // Village (hub at center)
        for (x in 44..56) {
            for (y in 35..45) {
                if (tm.getTile(x, y) == Terrain.GRASS.ordinal) {
                    tm.setTile(x, y, Terrain.TOWN_FLOOR.ordinal)
                }
            }
        }
        for (x in 44..56) {
            tm.setTile(x, 35, Terrain.WALL.ordinal)
            tm.setTile(x, 45, Terrain.WALL.ordinal)
        }
        for (y in 35..45) {
            tm.setTile(44, y, Terrain.WALL.ordinal)
            tm.setTile(56, y, Terrain.WALL.ordinal)
        }
        tm.setTile(50, 45, Terrain.TOWN_FLOOR.ordinal)
        tm.setTile(51, 45, Terrain.TOWN_FLOOR.ordinal)

        // Fire barriers near Emberhold (need Flame Dash)
        for (x in 13..17) {
            tm.setTile(x, 11, Terrain.FIRE_BARRIER.ordinal)
            tm.setTile(x, 14, Terrain.FIRE_BARRIER.ordinal)
        }

        // Shadow walls near Voidkeep (need Shadow Phase)
        for (y in 68..72) {
            tm.setTile(49, y, Terrain.SHADOW_WALL.ordinal)
            tm.setTile(52, y, Terrain.SHADOW_WALL.ordinal)
        }

        // Forests
        scatterTrees(5, 20, 20, 35)
        scatterTrees(60, 50, 90, 65)
        scatterTrees(80, 20, 95, 35)
        scatterTrees(25, 55, 45, 70)

        // Castle portals
        for (cp in castlePortals) {
            tm.setTile(cp.x, cp.y, Terrain.PORTAL.ordinal)
        }

        // === OVERWORLD NPCs ===
        // Village NPCs
        npcs.add(NPC.createMerchant(47f * 32, 38f * 32))
        npcs.add(NPC.createGuard(50f * 32, 42f * 32))
        npcs.add(NPC.createVillager(53f * 32, 39f * 32))
        npcs.add(NPC.createBlacksmith(74f * 32, 14f * 32))

        // Watcher dragon on mountain peak
        npcs.add(NPC.createWatcherDragon(92f * 32, 6f * 32))

        // Mark previously met NPCs
        for (id in unlockedCharacters) {
            npcs.find { it.id == id }?.met = true
        }
    }

    private fun scatterTrees(x1: Int, y1: Int, x2: Int, y2: Int) {
        val rng = java.util.Random(42)
        for (i in 0 until 30) {
            val tx = x1 + rng.nextInt(x2 - x1 + 1)
            val ty = y1 + rng.nextInt(y2 - y1 + 1)
            if (tileMap.getTile(tx, ty) == Terrain.GRASS.ordinal) {
                tileMap.setTile(tx, ty, Terrain.TREE.ordinal)
            }
        }
    }

    fun update(dt: Float) {
        player.x += player.vx * dt
        player.y += player.vy * dt

        val tl = tileMap.worldToTile(player.left)
        val tr = tileMap.worldToTile(player.right - 1)
        val tt = tileMap.worldToTile(player.top)
        val tb = tileMap.worldToTile(player.bottom - 1)

        if (player.vx < 0) {
            for (ty in tt..tb) {
                val terrain = Terrain.entries.getOrElse(tileMap.getTile(tl, ty)) { Terrain.GRASS }
                if (isSolidForPlayer(terrain)) {
                    player.x = ((tl + 1) * tileMap.tileSize).toFloat()
                    player.vx = 0f
                    break
                }
            }
        }
        if (player.vx > 0) {
            for (ty in tt..tb) {
                val terrain = Terrain.entries.getOrElse(tileMap.getTile(tr, ty)) { Terrain.GRASS }
                if (isSolidForPlayer(terrain)) {
                    player.x = (tr * tileMap.tileSize - player.width).toFloat()
                    player.vx = 0f
                    break
                }
            }
        }
        if (player.vy < 0) {
            for (tx in tl..tr) {
                val terrain = Terrain.entries.getOrElse(tileMap.getTile(tx, tt)) { Terrain.GRASS }
                if (isSolidForPlayer(terrain)) {
                    player.y = ((tt + 1) * tileMap.tileSize).toFloat()
                    player.vy = 0f
                    break
                }
            }
        }
        if (player.vy > 0) {
            for (tx in tl..tr) {
                val terrain = Terrain.entries.getOrElse(tileMap.getTile(tx, tb)) { Terrain.GRASS }
                if (isSolidForPlayer(terrain)) {
                    player.y = (tb * tileMap.tileSize - player.height).toFloat()
                    player.vy = 0f
                    break
                }
            }
        }

        player.x = player.x.coerceIn(0f, (tileMap.worldWidthPx() - player.width))
        player.y = player.y.coerceIn(0f, (tileMap.worldHeightPx() - player.height))

        camera.width = 800
        camera.height = 480
        camera.follow(player.centerX, player.centerY, tileMap.worldWidthPx(), tileMap.worldHeightPx())

        checkPortal()
    }

    private fun isSolidForPlayer(terrain: Terrain): Boolean {
        if (!terrain.solid) return false
        // Dragon abilities bypass certain terrain
        when (terrain) {
            Terrain.WATER -> {
                if (player.hasAbility(DragonAbility.WATER_WALK)) return false
            }
            Terrain.FIRE_BARRIER -> {
                if (player.hasAbility(DragonAbility.FLAME_DASH)) return false
            }
            Terrain.SHADOW_WALL -> {
                if (player.hasAbility(DragonAbility.SHADOW_PHASE)) return false
            }
            else -> {}
        }
        return true
    }

    private fun checkPortal() {
        val tx = tileMap.worldToTile(player.centerX)
        val ty = tileMap.worldToTile(player.centerY)
        val terrain = Terrain.entries.getOrElse(tileMap.getTile(tx, ty)) { Terrain.GRASS }
        if (terrain == Terrain.PORTAL) {
            val cp = castlePortals.find { it.x == tx && it.y == ty }
            if (cp != null) {
                pendingPortal = PortalInfo(cp.castle.displayName, cp.difficulty, cp.castle)
            } else {
                val names = listOf("Dark Cave", "Ancient Ruins", "Forest Dungeon", "Crystal Grotto")
                val idx = (tx * 7 + ty * 13) % names.size
                val diff = (player.level / 2).coerceIn(1, 5)
                pendingPortal = PortalInfo(names[idx], diff)
            }
        }
    }

    fun getNearbyNpc(): NPC? {
        val dist = 60f
        for (npc in npcs) {
            val dx = player.centerX - npc.centerX
            val dy = player.centerY - npc.centerY
            if (dx * dx + dy * dy < dist * dist) return npc
        }
        return null
    }

    fun getTerrainAt(tx: Int, ty: Int): Terrain {
        return Terrain.entries.getOrElse(tileMap.getTile(tx, ty)) { Terrain.GRASS }
    }

    fun isOnPortal(): Boolean {
        val tx = tileMap.worldToTile(player.centerX)
        val ty = tileMap.worldToTile(player.centerY)
        return getTerrainAt(tx, ty) == Terrain.PORTAL
    }

    fun getCastleNameAt(tx: Int, ty: Int): String? {
        val cp = castlePortals.find { it.x == tx && it.y == ty }
        return cp?.castle?.displayName
    }

    fun unlockCharacter(npc: NPC) {
        npc.met = true
        if (!unlockedCharacters.contains(npc.id)) {
            unlockedCharacters.add(npc.id)
            saveUnlocked()
        }
    }

    private fun saveUnlocked() {
        val arr = JSONArray()
        for (id in unlockedCharacters) arr.put(id)
        prefs.edit().putString("unlocked_chars", arr.toString()).apply()
    }

    private fun loadUnlocked() {
        val json = prefs.getString("unlocked_chars", "[]") ?: "[]"
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) unlockedCharacters.add(arr.getString(i))
    }

    fun isCharacterUnlocked(npcId: String): Boolean = unlockedCharacters.contains(npcId)
}
