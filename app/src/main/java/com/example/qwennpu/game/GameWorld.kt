package com.example.qwennpu.game

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

class GameWorld private constructor(
    val player: Player,
    val tileMap: TileMap,
    val camera: Camera,
    val prefs: SharedPreferences?,
    val unlockedCharacters: MutableSet<String>
) {
    val npcs = mutableListOf<NPC>()
    var castle: Castle = Castle.NONE
    var wardenDefeated = false
    var dragonFreed = false

    constructor(context: Context) : this(
        player = PlayerSaveManager.loadPlayer(context),
        tileMap = TileMap(120, 20, 32),
        camera = Camera(),
        prefs = context.getSharedPreferences("game_prefs", Context.MODE_PRIVATE),
        unlockedCharacters = mutableSetOf<String>()
    ) {
        player.applyClassStats()
        loadUnlocked()
        buildLevel()
    }

    companion object {
        fun emptyInstance(): GameWorld = GameWorld(
            player = Player(),
            tileMap = TileMap(120, 20, 32),
            camera = Camera(),
            prefs = null,
            unlockedCharacters = mutableSetOf()
        )
    }

    private fun buildLevel() {
        for (x in 0 until tileMap.width) {
            tileMap.setTile(x, 19, 1)
            tileMap.setTile(x, 18, 1)
        }
        for (x in 10..20) tileMap.setTile(x, 15, 2)
        for (x in 30..40) tileMap.setTile(x, 13, 2)
        for (x in 50..65) tileMap.setTile(x, 11, 2)
        for (x in 75..90) tileMap.setTile(x, 9, 2)
        for (x in 95..115) tileMap.setTile(x, 7, 2)

        for (y in 12 downTo 5) tileMap.setTile(90, y, 1)

        npcs.add(NPC.createMerchant(34f * 32, 11f * 32 - 40))
        npcs.add(NPC.createGuard(14f * 32, 13f * 32 - 40))
        npcs.add(NPC.createVillager(56f * 32, 9f * 32 - 40))
        npcs.add(NPC.createBlacksmith(80f * 32, 7f * 32 - 40))
        npcs.add(NPC.createMysterious(105f * 32, 5f * 32 - 40))
    }

    fun update(dt: Float) {
        player.vy += 980f * dt
        player.x += player.vx * dt
        player.y += player.vy * dt

        val tl = tileMap.worldToTile(player.left)
        val tr = tileMap.worldToTile(player.right)
        val tb = tileMap.worldToTile(player.bottom)
        val tt = tileMap.worldToTile(player.top)

        player.grounded = false

        if (player.vy > 0) {
            for (tx in tl..tr) {
                if (isPlatformerSolid(tx, tb)) {
                    player.y = (tb * tileMap.tileSize - player.height).toFloat()
                    player.vy = 0f
                    player.grounded = true
                    player.jumpCount = 0
                    break
                }
            }
        }

        if (player.vy < 0) {
            for (tx in tl..tr) {
                if (isPlatformerSolid(tx, tt)) {
                    player.y = ((tt + 1) * tileMap.tileSize).toFloat()
                    player.vy = 0f
                    break
                }
            }
        }

        if (player.vx < 0) {
            for (ty in tt..tb) {
                if (isPlatformerSolid(tl, ty)) {
                    player.x = ((tl + 1) * tileMap.tileSize).toFloat()
                    player.vx = 0f
                    break
                }
            }
        }

        if (player.vx > 0) {
            for (ty in tt..tb) {
                if (isPlatformerSolid(tr, ty)) {
                    player.x = (tr * tileMap.tileSize - player.width).toFloat()
                    player.vx = 0f
                    break
                }
            }
        }

        // Special tile effects
        handleSpecialTiles(dt)

        player.x = player.x.coerceIn(0f, (tileMap.worldWidthPx() - player.width))
        if (player.y > tileMap.worldHeightPx().toFloat()) {
            player.y = 100f
            player.vy = 0f
            player.health -= 10
        }

        camera.width = 800
        camera.height = 480
        camera.follow(player.centerX, player.centerY, tileMap.worldWidthPx(), tileMap.worldHeightPx())
    }

    private fun isPlatformerSolid(tx: Int, ty: Int): Boolean {
        val tile = tileMap.getTile(tx, ty)
        return tile != 0 // 0 = air, everything else is solid
    }

    private fun handleSpecialTiles(dt: Float) {
        val tx = tileMap.worldToTile(player.centerX)
        val ty = tileMap.worldToTile(player.centerY)
        val tile = tileMap.getTile(tx, ty)

        // Fire tiles (4) deal damage
        if (tile == 4) {
            player.health -= (20 * dt).toInt().coerceAtLeast(0)
        }

        // Shadow tiles (6) deal damage
        if (tile == 6) {
            player.health -= (15 * dt).toInt().coerceAtLeast(0)
        }
    }

    fun isExitReached(): Boolean {
        val tx = tileMap.worldToTile(player.centerX)
        val ty = tileMap.worldToTile(player.centerY)
        return tileMap.getTile(tx, ty) == 3
    }

    fun getNearbyNpc(): NPC? {
        val interactDist = 60f
        for (npc in npcs) {
            val dx = player.centerX - npc.centerX
            val dy = player.centerY - npc.centerY
            if (dx * dx + dy * dy < interactDist * interactDist) {
                return npc
            }
        }
        return null
    }

    fun getWarden(): NPC? = npcs.find { it.isWarden }

    fun getDragon(): NPC? = npcs.find { it.isDragon }

    fun defeatWarden() {
        wardenDefeated = true
        val warden = getWarden() ?: return
        player.defeatedWardens.add(castle)
        unlockCharacter(warden)
    }

    fun freeDragon() {
        if (wardenDefeated && !dragonFreed) {
            dragonFreed = true
            player.unlockDragon(castle)
            val dragon = getDragon()
            if (dragon != null) {
                unlockCharacter(dragon)
            }
        }
    }

    fun unlockCharacter(npc: NPC) {
        npc.met = true
        if (!unlockedCharacters.contains(npc.id)) {
            unlockedCharacters.add(npc.id)
            saveUnlocked()
        }
    }

    private fun saveUnlocked() {
        if (prefs == null) return
        val arr = JSONArray()
        for (id in unlockedCharacters) arr.put(id)
        prefs.edit().putString("unlocked_chars", arr.toString()).apply()
    }

    private fun loadUnlocked() {
        if (prefs == null) return
        val json = prefs.getString("unlocked_chars", "[]") ?: "[]"
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) unlockedCharacters.add(arr.getString(i))
    }

    fun isCharacterUnlocked(npcId: String): Boolean = unlockedCharacters.contains(npcId)
}
