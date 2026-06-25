package com.example.qwennpu.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF

class GameRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 14f
        color = Color.WHITE
    }

    // 0=air, 1=ground, 2=platform, 3=exit, 4=fire, 5=water, 6=shadow
    private val tileColors = intArrayOf(
        Color.TRANSPARENT,
        Color.rgb(80, 80, 80),
        Color.rgb(60, 100, 60),
        Color.rgb(180, 50, 220),  // exit portal
        Color.rgb(200, 60, 20),   // fire
        Color.rgb(40, 80, 180),   // water
        Color.rgb(60, 20, 80)     // shadow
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

    fun render(canvas: Canvas, world: GameWorld) {
        frameCount++
        canvas.drawColor(Color.rgb(20, 20, 40))

        val cam = world.camera
        val tm = world.tileMap

        val startTX = ((cam.x / tm.tileSize).toInt() - 1).coerceAtLeast(0)
        val endTX = (((cam.x + cam.width) / tm.tileSize).toInt() + 1).coerceAtMost(tm.width - 1)
        val startTY = ((cam.y / tm.tileSize).toInt() - 1).coerceAtLeast(0)
        val endTY = (((cam.y + cam.height) / tm.tileSize).toInt() + 1).coerceAtMost(tm.height - 1)

        for (ty in startTY..endTY) {
            for (tx in startTX..endTX) {
                val tile = tm.getTile(tx, ty)
                if (tile != 0) {
                    val sx = cam.worldToScreenX(tx * tm.tileSize.toFloat())
                    val sy = cam.worldToScreenY(ty * tm.tileSize.toFloat())

                    when (tile) {
                        4 -> { // Fire tile
                            val flicker = (Math.sin(frameCount * 0.15 + tx) * 0.3 + 0.7).toFloat()
                            paint.color = Color.argb((200 * flicker).toInt(), 255, 100, 20)
                            canvas.drawRect(sx, sy, sx + tm.tileSize, sy + tm.tileSize, paint)
                            paint.color = Color.argb((120 * flicker).toInt(), 255, 200, 50)
                            canvas.drawCircle(sx + tm.tileSize / 2f, sy + tm.tileSize / 2f, tm.tileSize * 0.25f, paint)
                        }
                        5 -> { // Water tile
                            val wave = (Math.sin(frameCount * 0.05 + tx * 0.5 + ty * 0.3) * 15).toInt()
                            paint.color = Color.rgb(50 + wave, 90 + wave, 200 + wave / 2)
                            canvas.drawRect(sx + 2, sy + 2, sx + tm.tileSize - 2, sy + tm.tileSize - 2, paint)
                        }
                        6 -> { // Shadow tile
                            val pulse = (Math.sin(frameCount * 0.06 + tx * 0.2 + ty * 0.4) * 0.3 + 0.5).toFloat()
                            paint.color = Color.argb((180 * pulse).toInt(), 80, 20, 120)
                            canvas.drawRect(sx, sy, sx + tm.tileSize, sy + tm.tileSize, paint)
                            paint.color = Color.argb((100 * pulse).toInt(), 160, 60, 200)
                            canvas.drawCircle(sx + tm.tileSize / 2f, sy + tm.tileSize / 2f, tm.tileSize * 0.2f, paint)
                        }
                        3 -> { // Exit portal
                            val pulse = (Math.sin(frameCount * 0.1) * 0.3 + 0.7).toFloat()
                            paint.color = Color.argb((150 * pulse).toInt(), 180, 50, 220)
                            canvas.drawRect(sx, sy, sx + tm.tileSize, sy + tm.tileSize, paint)
                            paint.color = Color.WHITE
                            paint.textSize = 10f
                            paint.textAlign = Paint.Align.CENTER
                            canvas.drawText("EXIT", sx + tm.tileSize / 2f, sy + tm.tileSize / 2f + 4f, paint)
                        }
                        else -> {
                            paint.color = tileColors.getOrElse(tile) { Color.GRAY }
                            canvas.drawRect(sx, sy, sx + tm.tileSize, sy + tm.tileSize, paint)
                        }
                    }
                }
            }
        }

        for (npc in world.npcs) {
            val sx = cam.worldToScreenX(npc.x)
            val sy = cam.worldToScreenY(npc.y)

            // Warden NPCs are larger and glow
            if (npc.isWarden) {
                val glow = (Math.sin(frameCount * 0.1) * 0.3 + 0.7).toFloat()
                paint.color = Color.argb((80 * glow).toInt(), 255, 50, 50)
                canvas.drawOval(RectF(sx - 6, sy - 6, sx + npc.width + 6, sy + npc.height + 6), paint)
            }

            // Dragon NPCs shimmer
            if (npc.isDragon) {
                val glow = (Math.sin(frameCount * 0.08) * 0.4 + 0.6).toFloat()
                paint.color = Color.argb((60 * glow).toInt(), 255, 200, 50)
                canvas.drawOval(RectF(sx - 8, sy - 8, sx + npc.width + 8, sy + npc.height + 8), paint)
            }

            paint.color = npcColors[npc.type] ?: Color.WHITE
            canvas.drawRoundRect(RectF(sx, sy, sx + npc.width, sy + npc.height), 4f, 4f, paint)

            // Head circle
            paint.color = Color.rgb(255, 220, 100)
            canvas.drawCircle(sx + npc.width / 2, sy - 6f, 5f, paint)

            // Name
            textPaint.textSize = 12f
            textPaint.color = if (npc.isWarden) Color.rgb(255, 80, 80) else if (npc.isDragon) Color.rgb(255, 220, 80) else Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(npc.name, sx + npc.width / 2, sy - 14f, textPaint)

            // Warden label
            if (npc.isWarden) {
                textPaint.textSize = 9f
                textPaint.color = Color.rgb(255, 150, 150)
                canvas.drawText("WARDEN", sx + npc.width / 2, sy - 24f, textPaint)
            }
        }

        // Player
        val px = cam.worldToScreenX(world.player.x)
        val py = cam.worldToScreenY(world.player.y)
        paint.color = world.player.characterClass.color
        canvas.drawRoundRect(RectF(px, py, px + world.player.width, py + world.player.height), 4f, 4f, paint)

        // Eye
        paint.color = Color.rgb(200, 220, 255)
        val eyeX = if (world.player.facingRight) px + 16f else px + 6f
        canvas.drawCircle(eyeX, py + 10f, 3f, paint)

        // Nearby NPC prompt
        val nearby = world.getNearbyNpc()
        if (nearby != null) {
            val nx = cam.worldToScreenX(nearby.centerX)
            val ny = cam.worldToScreenY(nearby.top) - 28f
            textPaint.textSize = 14f
            textPaint.color = Color.rgb(255, 255, 100)
            textPaint.textAlign = Paint.Align.CENTER
            val label = when {
                nearby.isWarden && !world.wardenDefeated -> "[TAP] Face ${nearby.name}"
                nearby.isDragon && world.wardenDefeated -> "[TAP] Free ${nearby.name}"
                else -> "[TAP] Talk to ${nearby.name}"
            }
            canvas.drawText(label, nx, ny, textPaint)
        }

        drawHUD(canvas, world)
    }

    private fun drawHUD(canvas: Canvas, world: GameWorld) {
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

        val castleLabel = if (world.castle != Castle.NONE) world.castle.displayName else "Dungeon"
        val statusText = if (world.wardenDefeated) "Warden defeated! Find exit." else castleLabel
        textPaint.color = if (world.wardenDefeated) Color.rgb(100, 255, 100) else Color.rgb(200, 200, 200)
        canvas.drawText(statusText, barX, barY + barH + 56f, textPaint)
    }
}
