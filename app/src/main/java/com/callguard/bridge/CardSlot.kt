package com.callguard.bridge

/** The two card positions on screen: the caller card and the OTP card. Each has its own slot. */
enum class CardSlot { CALL, OTP }

/** The slots a new card of [kind] replaces. A call card replaces only the call card; an OTP card stays until Close. */
fun slotsReplacedBy(kind: CardSlot): List<CardSlot> = listOf(kind)
