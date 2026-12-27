package com.linuxwff.jianmo.editor

object ImageTools {
    const val COMPRESS_THRESHOLD = 2L * 1024 * 1024
    const val MAX_DIMENSION = 1920

    fun shouldCompress(bytes: Long): Boolean = bytes > COMPRESS_THRESHOLD

    fun targetSize(width: Int, height: Int, maxDim: Int = MAX_DIMENSION): Pair<Int, Int> {
        if (width <= 0 || height <= 0 || maxDim <= 0) return 0 to 0
        val maxSide = maxOf(width, height)
        if (maxSide <= maxDim) return width to height
        val w = ((width.toLong() * maxDim) / maxSide).toInt().coerceAtLeast(1)
        val h = ((height.toLong() * maxDim) / maxSide).toInt().coerceAtLeast(1)
        return w to h
    }
}
