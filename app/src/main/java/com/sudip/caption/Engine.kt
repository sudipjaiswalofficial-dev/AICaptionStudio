package com.sudip.caption

import android.content.Context
import android.media.*
import android.net.Uri
import java.io.File
import java.nio.ByteOrder

object Whisper {
    init { System.loadLibrary("caption") }
    external fun run(model: String, audio: FloatArray, lang: String): ByteArray?
}

data class Cap(val start: Long, val end: Long, val text: String)

fun transcribe(c: Context, uri: Uri, lang: String): List<Cap> {
    val model = File(c.filesDir, "model.bin")
    if (!model.exists()) {
        val tmp = File(c.filesDir, "model.tmp")
        c.assets.open("model.bin").use { i -> tmp.outputStream().use { i.copyTo(it) } }
        check(tmp.renameTo(model))
    }
    val bytes = Whisper.run(model.path, decode(c, uri), lang) ?: error("Transcription failed")
    return String(bytes, Charsets.UTF_8).lines().mapNotNull {
        val p = it.split('\t', limit = 3)
        if (p.size == 3) Cap(p[0].toLong(), p[1].toLong(), p[2].trim()) else null
    }
}

// audio track -> 16 kHz mono float
private fun decode(c: Context, uri: Uri): FloatArray {
    val ex = MediaExtractor()
    ex.setDataSource(c, uri, null)
    val track = (0 until ex.trackCount).firstOrNull {
        ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/")
    } ?: error("Video me audio nahi hai")
    ex.selectTrack(track)
    val f = ex.getTrackFormat(track)
    var rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
    var ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
    val codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!)
    codec.configure(f, null, null, 0)
    codec.start()
    var out = FloatArray(16000 * 60)
    var size = 0
    var pos = 0.0
    var inputDone = false
    val info = MediaCodec.BufferInfo()
    while (true) {
        if (!inputDone) {
            val i = codec.dequeueInputBuffer(10000)
            if (i >= 0) {
                val n = ex.readSampleData(codec.getInputBuffer(i)!!, 0)
                if (n < 0) {
                    codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    inputDone = true
                } else {
                    codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0)
                    ex.advance()
                }
            }
        }
        val o = codec.dequeueOutputBuffer(info, 10000)
        if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            rate = codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            ch = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        } else if (o >= 0) {
            val buf = codec.getOutputBuffer(o)!!
            buf.position(info.offset)
            buf.limit(info.offset + info.size)
            val s = buf.order(ByteOrder.nativeOrder()).asShortBuffer()
            val frames = s.remaining() / ch
            while (pos < frames) {
                var sum = 0f
                for (k in 0 until ch) sum += s.get(pos.toInt() * ch + k)
                if (size == out.size) out = out.copyOf(size + size / 2)
                out[size++] = sum / ch / 32768f
                pos += rate / 16000.0
            }
            pos -= frames
            codec.releaseOutputBuffer(o, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
        }
    }
    codec.release()
    ex.release()
    return out.copyOf(size)
}
