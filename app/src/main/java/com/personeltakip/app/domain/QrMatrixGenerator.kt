package com.personeltakip.app.domain

import android.graphics.Bitmap
import android.graphics.Color
import java.nio.charset.StandardCharsets

/**
 * Harici kütüphane gerektirmeden yüksek kontrastlı, deterministik karekod / 2D veri matrisi üretir.
 * Hem yaka kartı baskılarında hem personel kart önizlemesinde kullanılır.
 */
object QrMatrixGenerator {

    fun generateMatrix(content: String, gridSize: Int = 25): Array<BooleanArray> {
        val size = gridSize.coerceIn(21, 37)
        val matrix = Array(size) { BooleanArray(size) }
        val reserved = Array(size) { BooleanArray(size) }

        fun placeFinder(top: Int, left: Int) {
            for (r in -1..7) {
                for (c in -1..7) {
                    val rr = top + r
                    val cc = left + c
                    if (rr !in 0 until size || cc !in 0 until size) continue
                    reserved[rr][cc] = true
                    val isBorder = r in 0..6 && c in 0..6 && (r == 0 || r == 6 || c == 0 || c == 6)
                    val isCore = r in 2..4 && c in 2..4
                    matrix[rr][cc] = isBorder || isCore
                }
            }
        }

        placeFinder(0, 0)
        placeFinder(0, size - 7)
        placeFinder(size - 7, 0)

        for (i in 8 until size - 8) {
            reserved[6][i] = true
            reserved[i][6] = true
            matrix[6][i] = (i % 2 == 0)
            matrix[i][6] = (i % 2 == 0)
        }

        val bytes = content.trim().toByteArray(StandardCharsets.UTF_8)
        val bitStream = ArrayList<Boolean>(bytes.size * 8 + 16)
        val len = bytes.size.coerceAtMost(255)
        for (b in 7 downTo 0) bitStream.add(((len shr b) and 1) == 1)
        for (byte in bytes) {
            val v = byte.toInt() and 0xFF
            for (b in 7 downTo 0) bitStream.add(((v shr b) and 1) == 1)
        }
        if (bitStream.isEmpty()) bitStream.add(true)

        var bitIdx = 0
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (reserved[r][c]) continue
                val rawBit = bitStream[bitIdx % bitStream.size]
                val mask = ((r + c) % 2 == 0)
                matrix[r][c] = rawBit xor mask
                bitIdx++
            }
        }
        return matrix
    }

    fun renderBitmap(content: String, pixelSize: Int = 240): Bitmap {
        val grid = generateMatrix(content, 25)
        val n = grid.size
        val quiet = 2
        val total = n + quiet * 2
        val cellPx = (pixelSize / total).coerceAtLeast(2)
        val finalSize = cellPx * total
        val bmp = Bitmap.createBitmap(finalSize, finalSize, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)

        for (r in 0 until n) {
            for (c in 0 until n) {
                if (grid[r][c]) {
                    val startX = (c + quiet) * cellPx
                    val startY = (r + quiet) * cellPx
                    for (dy in 0 until cellPx) {
                        for (dx in 0 until cellPx) {
                            bmp.setPixel(startX + dx, startY + dy, Color.BLACK)
                        }
                    }
                }
            }
        }
        return bmp
    }
}
