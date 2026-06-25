package com.example.qwennpu.game

class Camera {
    var x: Float = 0f
    var y: Float = 0f
    var width: Int = 0
    var height: Int = 0

    fun follow(targetX: Float, targetY: Float, worldWidth: Int, worldHeight: Int) {
        x = targetX - width / 2
        y = targetY - height / 2
        x = x.coerceIn(0f, (worldWidth - width).coerceAtLeast(0).toFloat())
        y = y.coerceIn(0f, (worldHeight - height).coerceAtLeast(0).toFloat())
    }

    fun worldToScreenX(wx: Float): Float = wx - x
    fun worldToScreenY(wy: Float): Float = wy - y
}
