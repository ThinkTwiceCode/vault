package com.vault.app.util

import java.security.SecureRandom

object PasswordGenerator {
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val DIGITS = "0123456789"
    private const val SYMBOLS = "!@#$%^&*()-_=+[]{}|;:,.<>?"

    private val random = SecureRandom()

    fun generate(
        length: Int = 16,
        includeLower: Boolean = true,
        includeUpper: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true
    ): String {
        val pools = buildList {
            if (includeLower) add(LOWER)
            if (includeUpper) add(UPPER)
            if (includeDigits) add(DIGITS)
            if (includeSymbols) add(SYMBOLS)
        }.ifEmpty { listOf(LOWER, UPPER, DIGITS) }

        val targetLength = length.coerceIn(6, 64)
        val combinedPool = pools.joinToString("")
        val result = CharArray(targetLength)

        // Guarantee at least one character from each selected pool
        var index = 0
        for (pool in pools) {
            if (index < targetLength) {
                result[index++] = pool[random.nextInt(pool.length)]
            }
        }
        while (index < targetLength) {
            result[index++] = combinedPool[random.nextInt(combinedPool.length)]
        }

        // Fisher-Yates shuffle using SecureRandom
        for (i in targetLength - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = result[i]
            result[i] = result[j]
            result[j] = tmp
        }

        return String(result)
    }
}
