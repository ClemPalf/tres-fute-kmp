package com.tresfute.kmp.core.engine

/**
 * Unsigned 32-bit xorshift PRNG matching the reference TypeScript engine bit-for-bit.
 */
public object XorShift32 {
    private const val FALLBACK_SEED: UInt = 0x9e3779b9u
    private const val UINT32_MODULUS: Double = 4294967296.0

    public fun normalizeSeed(seed: Long): Long = (seed and 0xffffffffL)

    public fun initialRng(seed: Long): Long {
        val normalized = normalizeSeed(seed)
        return if (normalized == 0L) FALLBACK_SEED.toLong() else normalized
    }

    /**
     * Advances [state] by one xorshift32 step and returns the next unsigned state as a [Long]
     * in `0..0xffffffff`.
     */
    public fun nextState(state: Long): Long {
        var x = state.toUInt()
        x = x xor (x shl 13)
        x = x xor (x shr 17)
        x = x xor (x shl 5)
        return x.toLong() and 0xffffffffL
    }

    /**
     * Converts a uint32 RNG state to a uniform double in `[0.0, 1.0)`.
     */
    public fun toUnitDouble(state: Long): Double = (state and 0xffffffffL).toDouble() / UINT32_MODULUS
}
