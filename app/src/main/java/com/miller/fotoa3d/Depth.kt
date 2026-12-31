package com.miller.fotoa3d

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Calcula la profundidad de una imagen RGB de 518 x 518 con el procesador del teléfono. */
class Depth(private val ctx: Context) {
    private val n = 518
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession by lazy {
        val o = OrtSession.SessionOptions()
        o.setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
        env.createSession(ctx.assets.open("profundidad.onnx").use { it.readBytes() }, o)
    }

    fun run(rgb: ByteArray): ByteArray {
        require(rgb.size == n * n * 3)
        val mean = floatArrayOf(.485f, .456f, .406f)
        val std = floatArrayOf(.229f, .224f, .225f)
        val a = FloatArray(rgb.size)
        for (i in 0 until n * n) for (k in 0..2)
            a[k * n * n + i] = ((rgb[i * 3 + k].toInt() and 255) / 255f - mean[k]) / std[k]
        OnnxTensor.createTensor(env, FloatBuffer.wrap(a), longArrayOf(1, 3, n.toLong(), n.toLong())).use { t ->
            session.run(mapOf(session.inputNames.first() to t)).use { r ->
                val f = (r[0] as OnnxTensor).floatBuffer
                val out = ByteBuffer.allocate(n * n * 4).order(ByteOrder.LITTLE_ENDIAN)
                out.asFloatBuffer().put(f)
                return out.array()
            }
        }
    }
}
