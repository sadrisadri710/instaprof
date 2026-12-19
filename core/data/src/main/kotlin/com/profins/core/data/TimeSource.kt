package com.profins.core.data

import javax.inject.Inject

fun interface TimeSource {
    fun nowEpochSeconds(): Long
}

class SystemTimeSource @Inject constructor() : TimeSource {
    override fun nowEpochSeconds(): Long = System.currentTimeMillis() / 1000
}
