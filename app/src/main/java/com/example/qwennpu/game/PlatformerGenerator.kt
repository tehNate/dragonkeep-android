package com.example.qwennpu.game

import java.util.Random

data class PlatformerTemplate(
    val name: String,
    val width: Int,
    val height: Int,
    val tiles: IntArray,
    val spawnX: Int = -1,
    val spawnY: Int = -1
) {
    fun getTile(lx: Int, ly: Int): Int {
        if (lx < 0 || lx >= width || ly < 0 || ly >= height) return 0
        return tiles[ly * width + lx]
    }
}

class PlatformerGenerator {

    private val genericTemplates = listOf(
        makeFlatGround(),
        makeGap(),
        makePlatforms(),
        makeStairs(),
        makeEnemyRow(),
        makeCoinLine(),
        makeDoublePlatform(),
        makeStepUp()
    )

    private val fireTemplates = listOf(
        makeFlatGround(),
        makeGap(),
        makeFirePlatforms(),
        makeLavaRiver(),
        makeFireStairs(),
        makeFireRow()
    )

    private val waterTemplates = listOf(
        makeFlatGround(),
        makeWaterGap(),
        makeFloatingIslands(),
        makeWaterfall(),
        makeWaterStairs()
    )

    private val lightningTemplates = listOf(
        makeFlatGround(),
        makeGap(),
        makeStormPlatforms(),
        makeWindTunnel(),
        makeLightningStairs()
    )

    private val natureTemplates = listOf(
        makeFlatGround(),
        makeVineGap(),
        makeCanopyPlatforms(),
        makeThornPath(),
        makeNatureStairs()
    )

    private val shadowTemplates = listOf(
        makeFlatGround(),
        makeVoidGap(),
        makeShadowPlatforms(),
        makeDarkCorridor(),
        makeShadowStairs()
    )

    fun generate(difficulty: Int, seed: Long = System.currentTimeMillis(), currentPlayer: Player? = null, castle: Castle = Castle.NONE): GameWorld {
        val rng = Random(seed)
        val templates = templatesForCastle(castle)
        val segmentCount = (3 + difficulty).coerceIn(3, 8)
        val totalWidth = 12 + segmentCount * 10
        val mapHeight = 20

        val tiles = Array(mapHeight) { IntArray(totalWidth) }

        // Spawn pad
        for (x in 0 until 12) {
            tiles[mapHeight - 1][x] = 1
            tiles[mapHeight - 2][x] = 1
        }

        // Build segments
        var cursor = 12
        for (i in 0 until segmentCount) {
            val template = templates[rng.nextInt(templates.size)]
            val offsetX = cursor
            val groundY = mapHeight - 2

            for (ty in 0 until template.height) {
                for (tx in 0 until template.width) {
                    val worldX = offsetX + tx
                    val worldY = groundY - (template.height - 1 - ty)
                    if (worldX in 0 until totalWidth && worldY in 0 until mapHeight) {
                        val tile = template.getTile(tx, ty)
                        if (tile != 0) {
                            tiles[worldY][worldX] = tile
                        }
                    }
                }
            }
            cursor += template.width
        }

        // Exit portal
        val exitX = totalWidth - 3
        tiles[mapHeight - 3][exitX] = 3

        // Exit platform
        for (x in totalWidth - 5 until totalWidth) {
            tiles[mapHeight - 1][x] = 1
            tiles[mapHeight - 2][x] = 1
        }

        val world = GameWorld.emptyInstance()
        for (y in 0 until mapHeight) {
            for (x in 0 until totalWidth) {
                world.tileMap.setTile(x, y, tiles[y][x])
            }
        }

        // Add castle-specific NPCs
        val platformerNpcs = mutableListOf<NPC>()

        // Hooded figure always appears (lore)
        val hoodX = (15 + rng.nextInt(totalWidth / 3)) * world.tileMap.tileSize.toFloat()
        val hoodY = findGroundY(tiles, hoodX.toInt() / 32, mapHeight) * 32f - 40f
        if (hoodY > 0) {
            platformerNpcs.add(NPC.createMysterious(hoodX, hoodY))
        }

        // Castle-specific NPCs
        val castleNpc = when (castle) {
            Castle.ROOTMAZE -> NPC.createFairy(0f, 0f)
            Castle.VOIDKEEP -> NPC.createWitch(0f, 0f)
            Castle.EMBERHOLD, Castle.TIDECRYPT, Castle.STORMSPIRE -> {
                if (rng.nextBoolean()) NPC.createWitch(0f, 0f) else NPC.createFairy(0f, 0f)
            }
            Castle.NONE -> {
                if (rng.nextBoolean()) NPC.createWitch(0f, 0f) else NPC.createFairy(0f, 0f)
            }
        }
        val castleNpcX = (totalWidth / 2 + rng.nextInt(totalWidth / 3)) * world.tileMap.tileSize.toFloat()
        val castleNpcY = findGroundY(tiles, castleNpcX.toInt() / 32, mapHeight) * 32f - 40f
        if (castleNpcY > 0) {
            castleNpc.x = castleNpcX
            castleNpc.y = castleNpcY
            platformerNpcs.add(castleNpc)
        }

        // Place warden boss near the exit
        if (castle != Castle.NONE) {
            val warden = NPC.wardenForCastle(castle)
            if (warden != null) {
                val wardenX = (totalWidth - 8).toFloat() * world.tileMap.tileSize
                val wardenY = findGroundY(tiles, totalWidth - 8, mapHeight) * 32f - 40f
                warden.x = wardenX
                warden.y = wardenY
                platformerNpcs.add(warden)
            }

            // Place dragon companion near exit (will be freed after warden defeat)
            val dragon = NPC.dragonForCastle(castle)
            if (dragon != null) {
                val dragonX = (totalWidth - 4).toFloat() * world.tileMap.tileSize
                val dragonY = findGroundY(tiles, totalWidth - 4, mapHeight) * 32f - 40f
                dragon.x = dragonX
                dragon.y = dragonY
                platformerNpcs.add(dragon)
            }
        }

        world.npcs.clear()
        world.npcs.addAll(platformerNpcs)
        world.castle = castle

        // Player spawn
        world.player.x = 3f * 32
        world.player.y = (mapHeight - 3) * 32f - 40f
        world.player.vy = 0f
        world.player.vx = 0f

        // Carry over stats
        if (currentPlayer != null) {
            world.player.characterClass = currentPlayer.characterClass
            world.player.health = currentPlayer.health
            world.player.maxHealth = currentPlayer.maxHealth
            world.player.gold = currentPlayer.gold
            world.player.level = currentPlayer.level
            world.player.xp = currentPlayer.xp
            world.player.unlockedAbilities.clear()
            world.player.unlockedAbilities.addAll(currentPlayer.unlockedAbilities)
            world.player.freedDragons.clear()
            world.player.freedDragons.addAll(currentPlayer.freedDragons)
            world.player.defeatedWardens.clear()
            world.player.defeatedWardens.addAll(currentPlayer.defeatedWardens)
            world.player.applyClassStats()
        }

        return world
    }

    private fun templatesForCastle(castle: Castle): List<PlatformerTemplate> {
        return when (castle) {
            Castle.EMBERHOLD -> fireTemplates
            Castle.TIDECRYPT -> waterTemplates
            Castle.STORMSPIRE -> lightningTemplates
            Castle.ROOTMAZE -> natureTemplates
            Castle.VOIDKEEP -> shadowTemplates
            Castle.NONE -> genericTemplates
        }
    }

    private fun findGroundY(tiles: Array<IntArray>, tx: Int, mapHeight: Int): Int {
        for (y in 0 until mapHeight) {
            if (y < mapHeight - 1 && tiles[y + 1].getOrElse(tx) { 0 } != 0) return y
        }
        return mapHeight - 3
    }

    companion object {
        // ============================================================
        // GENERIC TEMPLATES
        // ============================================================

        private fun makeFlatGround(): PlatformerTemplate {
            val w = 10; val h = 3; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            return PlatformerTemplate("flat", w, h, tiles)
        }

        private fun makeGap(): PlatformerTemplate {
            val w = 10; val h = 3; val tiles = IntArray(w * h)
            for (x in 0 until w) { if (x !in 4..6) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 } }
            return PlatformerTemplate("gap", w, h, tiles)
        }

        private fun makePlatforms(): PlatformerTemplate {
            val w = 10; val h = 8; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 1..3) tiles[4 * w + x] = 2
            for (x in 5..8) tiles[2 * w + x] = 2
            return PlatformerTemplate("platforms", w, h, tiles)
        }

        private fun makeStairs(): PlatformerTemplate {
            val w = 10; val h = 6; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            tiles[4 * w + 1] = 2; tiles[3 * w + 3] = 2; tiles[2 * w + 5] = 2; tiles[1 * w + 7] = 2
            return PlatformerTemplate("stairs", w, h, tiles)
        }

        private fun makeEnemyRow(): PlatformerTemplate {
            val w = 10; val h = 3; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            return PlatformerTemplate("enemies", w, h, tiles)
        }

        private fun makeCoinLine(): PlatformerTemplate {
            val w = 10; val h = 5; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 1..8) tiles[1 * w + x] = 2
            return PlatformerTemplate("coins", w, h, tiles)
        }

        private fun makeDoublePlatform(): PlatformerTemplate {
            val w = 10; val h = 7; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 0..3) tiles[4 * w + x] = 2
            for (x in 6..9) tiles[3 * w + x] = 2
            return PlatformerTemplate("double_plat", w, h, tiles)
        }

        private fun makeStepUp(): PlatformerTemplate {
            val w = 10; val h = 5; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            tiles[3 * w + 2] = 2; tiles[3 * w + 3] = 2
            tiles[2 * w + 5] = 2; tiles[2 * w + 6] = 2
            tiles[1 * w + 8] = 2; tiles[1 * w + 9] = 2
            return PlatformerTemplate("step_up", w, h, tiles)
        }

        // ============================================================
        // FIRE TEMPLATES (Emberhold)
        // ============================================================

        private fun makeFirePlatforms(): PlatformerTemplate {
            val w = 10; val h = 8; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 1..3) tiles[4 * w + x] = 2
            for (x in 5..8) tiles[2 * w + x] = 2
            tiles[6 * w + 4] = 4 // fire tile
            tiles[6 * w + 5] = 4
            return PlatformerTemplate("fire_plat", w, h, tiles)
        }

        private fun makeLavaRiver(): PlatformerTemplate {
            val w = 10; val h = 4; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 3..6) { tiles[(h - 1) * w + x] = 4; tiles[(h - 2) * w + x] = 4 } // lava
            tiles[2 * w + 4] = 2 // bridge
            tiles[2 * w + 5] = 2
            return PlatformerTemplate("lava_river", w, h, tiles)
        }

        private fun makeFireStairs(): PlatformerTemplate {
            val w = 10; val h = 6; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            tiles[4 * w + 1] = 2; tiles[3 * w + 3] = 2; tiles[2 * w + 5] = 2; tiles[1 * w + 7] = 2
            tiles[5 * w + 4] = 4 // fire below
            tiles[5 * w + 5] = 4
            return PlatformerTemplate("fire_stairs", w, h, tiles)
        }

        private fun makeFireRow(): PlatformerTemplate {
            val w = 10; val h = 3; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 2..7 step 2) tiles[0 * w + x] = 4
            return PlatformerTemplate("fire_row", w, h, tiles)
        }

        // ============================================================
        // WATER TEMPLATES (Tidecrypt)
        // ============================================================

        private fun makeWaterGap(): PlatformerTemplate {
            val w = 10; val h = 4; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 3..6) { tiles[(h - 1) * w + x] = 5 } // water
            tiles[2 * w + 4] = 2; tiles[2 * w + 5] = 2
            return PlatformerTemplate("water_gap", w, h, tiles)
        }

        private fun makeFloatingIslands(): PlatformerTemplate {
            val w = 10; val h = 9; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 0..2) tiles[3 * w + x] = 2
            for (x in 4..6) tiles[5 * w + x] = 2
            for (x in 8..9) tiles[2 * w + x] = 2
            return PlatformerTemplate("floating", w, h, tiles)
        }

        private fun makeWaterfall(): PlatformerTemplate {
            val w = 10; val h = 7; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (y in 0 until h) tiles[y * w + 5] = 5 // waterfall column
            tiles[3 * w + 3] = 2; tiles[3 * w + 4] = 2
            tiles[1 * w + 6] = 2; tiles[1 * w + 7] = 2
            return PlatformerTemplate("waterfall", w, h, tiles)
        }

        private fun makeWaterStairs(): PlatformerTemplate {
            val w = 10; val h = 6; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            tiles[4 * w + 1] = 2; tiles[3 * w + 3] = 2; tiles[2 * w + 5] = 2; tiles[1 * w + 7] = 2
            tiles[5 * w + 6] = 5; tiles[5 * w + 7] = 5
            return PlatformerTemplate("water_stairs", w, h, tiles)
        }

        // ============================================================
        // LIGHTNING TEMPLATES (Stormspire)
        // ============================================================

        private fun makeStormPlatforms(): PlatformerTemplate {
            val w = 10; val h = 10; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 0..2) tiles[6 * w + x] = 2
            for (x in 4..6) tiles[3 * w + x] = 2
            for (x in 8..9) tiles[1 * w + x] = 2
            return PlatformerTemplate("storm_plat", w, h, tiles)
        }

        private fun makeWindTunnel(): PlatformerTemplate {
            val w = 10; val h = 5; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 0..9) tiles[0 * w + x] = 2 // ceiling
            for (x in 2..7) tiles[2 * w + x] = 2 // mid platforms
            return PlatformerTemplate("wind_tunnel", w, h, tiles)
        }

        private fun makeLightningStairs(): PlatformerTemplate {
            val w = 10; val h = 8; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            tiles[6 * w + 1] = 2; tiles[5 * w + 3] = 2; tiles[4 * w + 5] = 2
            tiles[3 * w + 7] = 2; tiles[2 * w + 9] = 2
            return PlatformerTemplate("lightning_stairs", w, h, tiles)
        }

        // ============================================================
        // NATURE TEMPLATES (Rootmaze)
        // ============================================================

        private fun makeVineGap(): PlatformerTemplate {
            val w = 10; val h = 6; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 3..6) { tiles[(h - 1) * w + x] = 0; tiles[(h - 2) * w + x] = 0 } // gap
            for (y in 1..3) tiles[y * w + 5] = 2 // vine column
            tiles[1 * w + 4] = 2; tiles[1 * w + 6] = 2
            return PlatformerTemplate("vine_gap", w, h, tiles)
        }

        private fun makeCanopyPlatforms(): PlatformerTemplate {
            val w = 10; val h = 9; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 0..4) tiles[2 * w + x] = 2 // canopy
            for (x in 1..3) tiles[5 * w + x] = 2
            for (x in 6..9) tiles[4 * w + x] = 2
            return PlatformerTemplate("canopy", w, h, tiles)
        }

        private fun makeThornPath(): PlatformerTemplate {
            val w = 10; val h = 4; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 1..8 step 2) tiles[0 * w + x] = 4 // thorns above
            return PlatformerTemplate("thorn_path", w, h, tiles)
        }

        private fun makeNatureStairs(): PlatformerTemplate {
            val w = 10; val h = 6; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            tiles[4 * w + 1] = 2; tiles[3 * w + 3] = 2; tiles[2 * w + 5] = 2; tiles[1 * w + 7] = 2
            for (x in 0..9 step 3) tiles[0 * w + x] = 2
            return PlatformerTemplate("nature_stairs", w, h, tiles)
        }

        // ============================================================
        // SHADOW TEMPLATES (Voidkeep)
        // ============================================================

        private fun makeVoidGap(): PlatformerTemplate {
            val w = 10; val h = 4; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 3..6) { tiles[(h - 1) * w + x] = 0; tiles[(h - 2) * w + x] = 0 }
            tiles[2 * w + 4] = 2; tiles[2 * w + 5] = 2
            return PlatformerTemplate("void_gap", w, h, tiles)
        }

        private fun makeShadowPlatforms(): PlatformerTemplate {
            val w = 10; val h = 8; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 1..3) tiles[4 * w + x] = 2
            for (x in 5..8) tiles[2 * w + x] = 2
            tiles[6 * w + 4] = 6 // shadow tile
            tiles[6 * w + 5] = 6
            return PlatformerTemplate("shadow_plat", w, h, tiles)
        }

        private fun makeDarkCorridor(): PlatformerTemplate {
            val w = 10; val h = 5; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            for (x in 0 until w) tiles[0 * w + x] = 2 // ceiling
            for (x in 2..7 step 2) tiles[2 * w + x] = 6 // shadow pillars
            return PlatformerTemplate("dark_corridor", w, h, tiles)
        }

        private fun makeShadowStairs(): PlatformerTemplate {
            val w = 10; val h = 7; val tiles = IntArray(w * h)
            for (x in 0 until w) { tiles[(h - 1) * w + x] = 1; tiles[(h - 2) * w + x] = 1 }
            tiles[5 * w + 1] = 2; tiles[4 * w + 3] = 2; tiles[3 * w + 5] = 2
            tiles[2 * w + 7] = 2; tiles[1 * w + 9] = 2
            tiles[6 * w + 4] = 6; tiles[6 * w + 5] = 6
            return PlatformerTemplate("shadow_stairs", w, h, tiles)
        }
    }
}
