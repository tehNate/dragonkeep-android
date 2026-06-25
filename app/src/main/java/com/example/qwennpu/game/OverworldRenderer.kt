package com.example.qwennpu.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

class OverworldRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 14f
        color = Color.WHITE
    }

    private val terrainColors = mapOf(
        Terrain.GRASS to Color.rgb(60, 140, 60),
        Terrain.WATER to Color.rgb(40, 80, 180),
        Terrain.MOUNTAIN to Color.rgb(120, 100, 80),
        Terrain.PATH to Color.rgb(180, 160, 120),
        Terrain.TREE to Color.rgb(30, 90, 30),
        Terrain.WALL to Color.rgb(100, 100, 100),
        Terrain.PORTAL to Color.rgb(180, 50, 220),
        Terrain.TOWN_FLOOR to Color.rgb(160, 140, 110),
        Terrain.FIRE_BARRIER to Color.rgb(200, 60, 20),
        Terrain.SHADOW_WALL to Color.rgb(60, 20, 80),
        Terrain.DEEP_WATER to Color.rgb(20, 40, 120)
    )

    private val npcColors = mapOf(
        "merchant" to Color.rgb(255, 200, 50),
        "guard" to Color.rgb(200, 50, 50),
        "villager" to Color.rgb(50, 200, 100),
        "mysterious" to Color.rgb(150, 50, 200),
        "blacksmith" to Color.rgb(200, 130, 50),
        "fairy" to Color.rgb(100, 220, 255),
        "dragon" to Color.rgb(255, 100, 30),
        "witch" to Color.rgb(130, 30, 160),
        "warden" to Color.rgb(180, 30, 30)
    )

    private var frameCount = 0

    fun render(canvas: Canvas, world: OverworldWorld) {
        frameCount++
        canvas.drawColor(Color.rgb(30, 60, 30))

        val cam = world.camera
        val tm = world.tileMap

        val startTX = ((cam.x / tm.tileSize).toInt() - 1).coerceAtLeast(0)
        val endTX = (((cam.x + cam.width) / tm.tileSize).toInt() + 1).coerceAtMost(tm.width - 1)
        val startTY = ((cam.y / tm.tileSize).toInt() - 1).coerceAtLeast(0)
        val endTY = (((cam.y + cam.height) / tm.tileSize).toInt() + 1).coerceAtMost(tm.height - 1)

        for (ty in startTY..endTY) {
            for (tx in startTX..endTX) {
                val terrain = world.getTerrainAt(tx, ty)
                val sx = cam.worldToScreenX(tx * tm.tileSize.toFloat())
                val sy = cam.worldToScreenY(ty * tm.tileSize.toFloat())

                paint.color = terrainColors[terrain] ?: Color.GRAY
                canvas.drawRect(sx, sy, sx + tm.tileSize, sy + tm.tileSize, paint)

                if (terrain == Terrain.TREE) {
                    paint.color = Color.rgb(80, 50, 20)
                    val cx = sx + tm.tileSize / 2f
                    canvas.drawRect(cx - 3f, sy + tm.tileSize * 0.6f, cx + 3f, sy + tm.tileSize.toFloat(), paint)
                    paint.color = Color.rgb(20, 100, 20)
                    canvas.drawCircle(cx, sy + tm.tileSize * 0.35f, tm.tileSize * 0.4f, paint)
                }

                if (terrain == Terrain.PORTAL) {
                    val pulse = (Math.sin(frameCount * 0.08) * 0.3 + 0.7).toFloat()
                    paint.color = Color.argb((100 * pulse).toInt(), 255, 50, 255)
                    canvas.drawRect(sx, sy, sx + tm.tileSize, sy + tm.tileSize, paint)
                    paint.color = Color.WHITE
                    paint.textSize = 9f
                    paint.textAlign = Paint.Align.CENTER
                    val castleName = world.getCastleNameAt(tx, ty)
                    val label = castleName?.take(4) ?: "IN"
                    canvas.drawText(label, sx + tm.tileSize / 2f, sy + tm.tileSize / 2f + 3f, paint)
                }

                if (terrain == Terrain.WALL) {
                    paint.color = Color.rgb(70, 70, 70)
                    canvas.drawRect(sx, sy, sx + tm.tileSize, sy + 4f, paint)
                    canvas.drawRect(sx, sy, sx + 4f, sy + tm.tileSize, paint)
                }

                if (terrain == Terrain.WATER) {
                    val wave = (Math.sin((frameCount * 0.05 + tx * 0.5 + ty * 0.3)) * 15).toInt()
                    paint.color = Color.rgb(50 + wave, 90 + wave, 200 + wave / 2)
                    canvas.drawRect(sx + 2, sy + 2, sx + tm.tileSize - 2, sy + tm.tileSize - 2, paint)
                }

                if (terrain == Terrain.DEEP_WATER) {
                    val wave = (Math.sin((frameCount * 0.04 + tx * 0.3 + ty * 0.2)) * 10).toInt()
                    paint.color = Color.rgb(20 + wave, 40 + wave, 130 + wave)
                    canvas.drawRect(sx + 1, sy + 1, sx + tm.tileSize - 1, sy + tm.tileSize - 1, paint)
                }

                if (terrain == Terrain.FIRE_BARRIER) {
                    val flicker = (Math.sin(frameCount * 0.15 + tx) * 0.3 + 0.7).toFloat()
                    paint.color = Color.argb((200 * flicker).toInt(), 255, 120, 20)
                    canvas.drawRect(sx, sy, sx + tm.tileSize, sy + tm.tileSize, paint)
                    paint.color = Color.argb((150 * flicker).toInt(), 255, 200, 50)
                    canvas.drawCircle(sx + tm.tileSize / 2f, sy + tm.tileSize / 2f, tm.tileSize * 0.3f, paint)
                }

                if (terrain == Terrain.SHADOW_WALL) {
                    val pulse = (Math.sin(frameCount * 0.06 + tx * 0.2 + ty * 0.4) * 0.3 + 0.5).toFloat()
                    paint.color = Color.argb((180 * pulse).toInt(), 80, 20, 120)
                    canvas.drawRect(sx, sy, sx + tm.tileSize, sy + tm.tileSize, paint)
                    paint.color = Color.argb((100 * pulse).toInt(), 160, 60, 200)
                    canvas.drawCircle(sx + tm.tileSize / 2f, sy + tm.tileSize / 2f, tm.tileSize * 0.25f, paint)
                }
            }
        }

        for (npc in world.npcs) {
            val sx = cam.worldToScreenX(npc.x)
            val sy = cam.worldToScreenY(npc.y)

            paint.color = npcColors[npc.type] ?: Color.WHITE
            canvas.drawOval(RectF(sx, sy, sx + npc.width, sy + npc.height), paint)

            paint.color = Color.rgb(255, 220, 150)
            canvas.drawCircle(sx + npc.width / 2, sy - 4f, 6f, paint)

            textPaint.textSize = 11f
            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(npc.name, sx + npc.width / 2, sy - 12f, textPaint)
        }

        val px = cam.worldToScreenX(world.player.x)
        val py = cam.worldToScreenY(world.player.y)
        paint.color = world.player.characterClass.color
        canvas.drawRoundRect(RectF(px, py, px + world.player.width, py + world.player.height), 4f, 4f, paint)

        paint.color = Color.WHITE
        val dir = world.player.direction
        val (ex, ey) = when (dir) {
            Direction.UP -> Pair(px + world.player.width / 2, py + 4f)
            Direction.DOWN -> Pair(px + world.player.width / 2, py + world.player.height - 4f)
            Direction.LEFT -> Pair(px + 4f, py + world.player.height / 2)
            Direction.RIGHT -> Pair(px + world.player.width - 4f, py + world.player.height / 2)
        }
        canvas.drawCircle(ex, ey, 3f, paint)

        val nearby = world.getNearbyNpc()
        if (nearby != null) {
            val nx = cam.worldToScreenX(nearby.centerX)
            val ny = cam.worldToScreenY(nearby.top) - 26f
            textPaint.textSize = 13f
            textPaint.color = Color.rgb(255, 255, 100)
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("[TAP] Talk to ${nearby.name}", nx, ny, textPaint)
        }

        if (world.isOnPortal()) {
            val pcx = cam.worldToScreenX(world.player.centerX)
            val pcy = cam.worldToScreenY(world.player.top) - 26f
            textPaint.textSize = 13f
            textPaint.color = Color.rgb(255, 100, 255)
            textPaint.textAlign = Paint.Align.CENTER
            val portal = world.pendingPortal
            val portalName = portal?.name ?: "dungeon"
            canvas.drawText("[TAP] Enter $portalName", pcx, pcy, textPaint)
        }

        drawHUD(canvas, world)
    }

    private fun drawHUD(canvas: Canvas, world: OverworldWorld) {
        val barW = 120f
        val barH = 10f
        val barX = 10f
        val barY = 10f

        paint.color = Color.argb(160, 0, 0, 0)
        canvas.drawRect(barX - 4, barY - 4, barX + barW + 100, barY + 80, paint)

        paint.color = Color.DKGRAY
        canvas.drawRect(barX, barY, barX + barW, barY + barH, paint)
        val hpRatio = world.player.health.toFloat() / world.player.maxHealth
        paint.color = Color.rgb(220, 50, 50)
        canvas.drawRect(barX, barY, barX + barW * hpRatio, barY + barH, paint)

        textPaint.textSize = 12f
        textPaint.color = Color.WHITE
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("${world.player.characterClass.label} Lv${world.player.level}", barX, barY + barH + 14f, textPaint)
        canvas.drawText("HP: ${world.player.health}/${world.player.maxHealth}", barX, barY + barH + 28f, textPaint)
        canvas.drawText("Gold: ${world.player.gold}  XP: ${world.player.xp}/${world.player.xpForNextLevel()}", barX, barY + barH + 42f, textPaint)
        canvas.drawText("Dragons: ${world.player.dragonsFreedCount()}/5  NPCs: ${world.unlockedCharacters.size}", barX, barY + barH + 56f, textPaint)

        drawMinimap(canvas, world)
    }

    private fun drawMinimap(canvas: Canvas, world: OverworldWorld) {
        val mmScale = 2
        val mmW = world.tileMap.width * mmScale
        val mmH = world.tileMap.height * mmScale
        val mmX = canvas.width - mmW - 10f
        val mmY = 10f

        paint.color = Color.argb(140, 0, 0, 0)
        canvas.drawRect(mmX - 2, mmY - 2, mmX + mmW + 2, mmY + mmH + 2, paint)

        for (ty in 0 until world.tileMap.height step 2) {
            for (tx in 0 until world.tileMap.width step 2) {
                val terrain = world.getTerrainAt(tx, ty)
                paint.color = when (terrain) {
                    Terrain.WATER -> Color.rgb(40, 80, 180)
                    Terrain.DEEP_WATER -> Color.rgb(20, 40, 130)
                    Terrain.MOUNTAIN -> Color.rgb(120, 100, 80)
                    Terrain.TREE -> Color.rgb(30, 90, 30)
                    Terrain.WALL -> Color.rgb(100, 100, 100)
                    Terrain.PATH -> Color.rgb(180, 160, 120)
                    Terrain.PORTAL -> Color.rgb(255, 50, 255)
                    Terrain.TOWN_FLOOR -> Color.rgb(160, 140, 110)
                    Terrain.FIRE_BARRIER -> Color.rgb(255, 80, 20)
                    Terrain.SHADOW_WALL -> Color.rgb(80, 20, 120)
                    else -> Color.rgb(60, 120, 60)
                }
                canvas.drawRect(mmX + tx * mmScale, mmY + ty * mmScale,
                    mmX + tx * mmScale + mmScale * 2, mmY + ty * mmScale + mmScale * 2, paint)
            }
        }

        paint.color = world.player.characterClass.color
        val pmx = mmX + (world.player.x / world.tileMap.tileSize) * mmScale
        val pmy = mmY + (world.player.y / world.tileMap.tileSize) * mmScale
        canvas.drawRect(pmx - 2, pmy - 2, pmx + 4, pmy + 4, paint)
    }
}
