package com.tresfute.kmp.core.solver

import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Policy network interface mapping a 638-feature three-player observation and 214-action legal mask
 * into logits, masked probabilities, or a deterministic argmax action.
 */
public interface PolicyNetwork {
    public val inputSize: Int
    public val actionCount: Int

    public fun forwardLogits(observation: FloatArray, scratch: PolicyScratch = createScratch()): FloatArray

    public fun createScratch(): PolicyScratch

    public fun selectBestAction(
        observation: FloatArray,
        actionMask: BooleanArray,
        scratch: PolicyScratch = createScratch(),
    ): Int {
        val logits = forwardLogits(observation, scratch)
        var bestIndex = -1
        var bestScore = Float.NEGATIVE_INFINITY
        for (i in 0 until actionCount) {
            if (actionMask[i]) {
                val value = logits[i]
                if (bestIndex < 0 || value > bestScore) {
                    bestIndex = i
                    bestScore = value
                }
            }
        }
        require(bestIndex >= 0) { "Action mask contains no legal actions." }
        return bestIndex
    }

    public fun maskedProbabilities(
        observation: FloatArray,
        actionMask: BooleanArray,
        scratch: PolicyScratch = createScratch(),
    ): FloatArray {
        val logits = forwardLogits(observation, scratch)
        val probs = FloatArray(actionCount)
        var maxLogit = Float.NEGATIVE_INFINITY
        for (i in 0 until actionCount) {
            if (actionMask[i] && logits[i] > maxLogit) {
                maxLogit = logits[i]
            }
        }
        if (maxLogit == Float.NEGATIVE_INFINITY) return probs

        var sum = 0.0
        for (i in 0 until actionCount) {
            if (actionMask[i]) {
                val e = exp((logits[i] - maxLogit).toDouble())
                probs[i] = e.toFloat()
                sum += e
            }
        }
        if (sum > 0.0) {
            val inv = (1.0 / sum).toFloat()
            for (i in 0 until actionCount) {
                if (actionMask[i]) probs[i] *= inv
            }
        }
        return probs
    }
}

/**
 * Reusable activation buffers to eliminate per-decision allocations during Monte Carlo rollouts.
 */
public class PolicyScratch(
    hiddenDim: Int,
    actionCount: Int,
) {
    internal val hiddenA: FloatArray = FloatArray(hiddenDim)
    internal val hiddenB: FloatArray = FloatArray(hiddenDim)
    internal val logits: FloatArray = FloatArray(actionCount)
}

/**
 * Pure-Kotlin inference engine for the trained two-layer LayerNorm + SiLU MLP policy.
 */
public class DensePolicyNetwork internal constructor(
    override val inputSize: Int,
    public val hiddenSize: Int,
    public val depth: Int,
    override val actionCount: Int,
    public val useLayerNorm: Boolean,
    private val layerWeights: List<FloatArray>,
    private val layerBiases: List<FloatArray>,
    private val normWeights: List<FloatArray>,
    private val normBiases: List<FloatArray>,
    private val actionWeight: FloatArray,
    private val actionBias: FloatArray,
) : PolicyNetwork {

    override fun createScratch(): PolicyScratch = PolicyScratch(hiddenSize, actionCount)

    override fun forwardLogits(observation: FloatArray, scratch: PolicyScratch): FloatArray {
        require(observation.size == inputSize) {
            "Expected observation of length $inputSize, got ${observation.size}."
        }
        var current = observation
        var currentSize = inputSize
        for (layer in 0 until depth) {
            val out = if (layer % 2 == 0) scratch.hiddenA else scratch.hiddenB
            linear(current, currentSize, layerWeights[layer], layerBiases[layer], out, hiddenSize)
            if (useLayerNorm) {
                layerNormInPlace(out, normWeights[layer], normBiases[layer])
            }
            siluInPlace(out)
            current = out
            currentSize = hiddenSize
        }
        linear(current, currentSize, actionWeight, actionBias, scratch.logits, actionCount)
        return scratch.logits
    }

    private fun linear(
        input: FloatArray,
        inDim: Int,
        weight: FloatArray,
        bias: FloatArray,
        output: FloatArray,
        outDim: Int,
    ) {
        for (row in 0 until outDim) {
            val rowOffset = row * inDim
            var acc = bias[row]
            var col = 0
            while (col < inDim) {
                acc += weight[rowOffset + col] * input[col]
                col++
            }
            output[row] = acc
        }
    }

    private fun layerNormInPlace(values: FloatArray, gamma: FloatArray, beta: FloatArray) {
        val n = values.size
        var sum = 0.0
        for (i in 0 until n) sum += values[i]
        val mean = sum / n
        var varianceSum = 0.0
        for (i in 0 until n) {
            val diff = values[i] - mean
            varianceSum += diff * diff
        }
        val invStd = 1.0 / sqrt(varianceSum / n + LAYER_NORM_EPS)
        for (i in 0 until n) {
            values[i] = (((values[i] - mean) * invStd) * gamma[i] + beta[i]).toFloat()
        }
    }

    private fun siluInPlace(values: FloatArray) {
        for (i in values.indices) {
            val x = values[i]
            values[i] = (x / (1.0 + exp(-x.toDouble()))).toFloat()
        }
    }

    public companion object {
        private const val MAGIC: String = "TFNP"
        private const val FORMAT_VERSION: Int = 1
        private const val HEADER_BYTES: Int = 28
        private const val LAYER_NORM_EPS: Double = 1e-5

        /**
         * Decodes a little-endian `TFNP` binary weight blob exported from the trained checkpoint.
         */
        public fun fromBinary(bytes: ByteArray): DensePolicyNetwork {
            require(bytes.size >= HEADER_BYTES) { "Policy binary is truncated (${bytes.size} bytes)." }
            val magic = bytes.copyOfRange(0, 4).decodeToString()
            require(magic == MAGIC) { "Invalid policy binary magic header: $magic" }

            val reader = LittleEndianReader(bytes, offset = 4)
            val version = reader.readInt()
            require(version == FORMAT_VERSION) { "Unsupported policy binary version: $version" }

            val inputDim = reader.readInt()
            val hiddenDim = reader.readInt()
            val depth = reader.readInt()
            val actionCount = reader.readInt()
            val layerNormFlag = reader.readInt()
            val useLayerNorm = layerNormFlag != 0

            require(inputDim > 0 && hiddenDim > 0 && depth > 0 && actionCount > 0) {
                "Invalid policy network dimensions."
            }

            val layerWeights = ArrayList<FloatArray>(depth)
            val layerBiases = ArrayList<FloatArray>(depth)
            val normWeights = ArrayList<FloatArray>(depth)
            val normBiases = ArrayList<FloatArray>(depth)

            var prevDim = inputDim
            for (layer in 0 until depth) {
                layerWeights += reader.readFloatArray(hiddenDim * prevDim)
                layerBiases += reader.readFloatArray(hiddenDim)
                if (useLayerNorm) {
                    normWeights += reader.readFloatArray(hiddenDim)
                    normBiases += reader.readFloatArray(hiddenDim)
                }
                prevDim = hiddenDim
            }
            val actionWeight = reader.readFloatArray(actionCount * prevDim)
            val actionBias = reader.readFloatArray(actionCount)
            require(reader.remaining == 0) { "Unexpected trailing bytes in policy binary: ${reader.remaining}" }

            return DensePolicyNetwork(
                inputSize = inputDim,
                hiddenSize = hiddenDim,
                depth = depth,
                actionCount = actionCount,
                useLayerNorm = useLayerNorm,
                layerWeights = layerWeights,
                layerBiases = layerBiases,
                normWeights = normWeights,
                normBiases = normBiases,
                actionWeight = actionWeight,
                actionBias = actionBias,
            )
        }
    }

    private class LittleEndianReader(
        private val bytes: ByteArray,
        private var offset: Int,
    ) {
        val remaining: Int
            get() = bytes.size - offset

        fun readInt(): Int {
            require(remaining >= 4) { "Unexpected end of policy binary." }
            val b0 = bytes[offset].toInt() and 0xff
            val b1 = bytes[offset + 1].toInt() and 0xff
            val b2 = bytes[offset + 2].toInt() and 0xff
            val b3 = bytes[offset + 3].toInt() and 0xff
            offset += 4
            return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        }

        fun readFloatArray(length: Int): FloatArray {
            require(remaining >= length * 4) { "Unexpected end of policy binary while reading $length floats." }
            val out = FloatArray(length)
            for (i in 0 until length) {
                out[i] = Float.fromBits(readInt())
            }
            return out
        }
    }
}
