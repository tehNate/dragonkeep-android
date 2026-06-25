package com.example.qwennpu.game

class TileMap(val width: Int, val height: Int, val tileSize: Int = 32) {
    val tiles = Array(height) { IntArray(width) }

    fun getTile(tx: Int, ty: Int): Int {
        if (tx < 0 || tx >= width || ty < 0 || ty >= height) return 0
        return tiles[ty][tx]
    }

    fun setTile(tx: Int, ty: Int, value: Int) {
        if (tx in 0 until width && ty in 0 until height) {
            tiles[ty][tx] = value
        }
    }

    fun isSolid(tx: Int, ty: Int): Boolean = getTile(tx, ty) != 0

    fun worldToTile(wx: Float): Int = (wx / tileSize).toInt()
    fun worldToTileY(wy: Float): Int = (wy / tileSize).toInt()

    fun worldWidthPx(): Int = width * tileSize
    fun worldHeightPx(): Int = height * tileSize
}
