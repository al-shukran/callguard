package com.callguard

import kotlin.random.Random

/**
 * Seeded malformed inputs for property tests. The seed is fixed, so a failing input repeats on every run.
 * [random] mixes symbols, digits, letters and any UTF-16 unit, lone surrogates included. [adversarial] holds long
 * or nested inputs, where regex backtracking or recursion would show up.
 */
object FuzzInputs {
    private const val SEED = 20261221L
    private const val COUNT = 3000
    private const val MAX_LENGTH = 48
    private const val PICKS = "0123456789+-() ~·:@₹.,/#%&'<>*|…aAzZéßİ٣０\$\"\\\n\t"

    fun random(): List<String> {
        val rnd = Random(SEED)
        return List(COUNT) {
            buildString {
                repeat(rnd.nextInt(MAX_LENGTH + 1)) {
                    append(if (rnd.nextBoolean()) PICKS[rnd.nextInt(PICKS.length)] else Char(rnd.nextInt(0x10000)))
                }
            }
        }
    }

    val adversarial: List<String> =
        listOf(
            "",
            " ",
            "\u0000",
            "a.".repeat(20_000),
            "a-".repeat(20_000),
            "1 ".repeat(20_000),
            "+".repeat(20_000),
            "9".repeat(20_000),
            "~" + " a".repeat(10_000),
            "a ".repeat(20_000) + "~",
            "http://" + "a.".repeat(10_000),
            "www." + "x".repeat(50_000),
            "a".repeat(100_000),
            "\uD800".repeat(10_000),
            "١٢٣".repeat(10_000),
            "+91 " + "9".repeat(20_000),
        )
}
