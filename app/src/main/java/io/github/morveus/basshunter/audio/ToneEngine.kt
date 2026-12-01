package io.github.morveus.basshunter.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.util.Log
import io.github.morveus.basshunter.logic.Layout
import io.github.morveus.basshunter.logic.Synth

/**
 * Ce que la sortie audio a réellement donné.
 *
 * [direct] : true quand Android confirme une lecture directe (le PCM multicanal
 * part tel quel en HDMI, sans mixage stéréo), false quand il ne la propose pas
 * (le signal serait mixé, LFE perdu), null quand on ne peut pas le savoir (avant Android 10).
 */
data class OutputStatus(
    val layout: Layout,
    val direct: Boolean?,
    val routedTo: String?,
    val hdmiMaxChannels: Int?,
    val error: String? = null,
) {
    val lfeOk: Boolean get() = error == null && layout != Layout.STEREO && direct != false
}

/**
 * Générateur sinus sur AudioTrack. La piste reste ouverte (en silence) tant que
 * l'appli est au premier plan : démarrer ou couper le son est alors instantané,
 * et le récepteur ne resynchronise pas son entrée HDMI à chaque fois.
 */
class ToneEngine(private val context: Context) {
    private var track: AudioTrack? = null
    private var thread: Thread? = null
    @Volatile private var running = false
    var synth: Synth? = null
        private set

    fun start(): OutputStatus {
        stop()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val hdmiMax = hdmiMaxChannels()
        val candidates = listOf(
            Layout.SEVEN_ONE to AudioFormat.CHANNEL_OUT_7POINT1_SURROUND,
            Layout.FIVE_ONE to AudioFormat.CHANNEL_OUT_5POINT1,
        )
        var chosen: Pair<Layout, Int>? = null
        var direct: Boolean? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            for (c in candidates) {
                if (AudioTrack.isDirectPlaybackSupported(format(c.second), attrs)) {
                    chosen = c; direct = true; break
                }
            }
            if (chosen == null) { chosen = Layout.STEREO to AudioFormat.CHANNEL_OUT_STEREO; direct = false }
        } else {
            chosen = candidates.first()
        }
        val (layout, mask) = chosen
        return try {
            val min = AudioTrack.getMinBufferSize(SAMPLE_RATE, mask, AudioFormat.ENCODING_PCM_16BIT)
            val bytes = maxOf(min, CHUNK_FRAMES * layout.channels * 2 * 4)
            val t = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format(mask))
                .setBufferSizeInBytes(bytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            val s = Synth(SAMPLE_RATE, layout.channels)
            synth = s
            track = t
            running = true
            t.play()
            thread = Thread({ loop(t, s) }, "basshunter-audio").also { it.start() }
            val routed = t.routedDevice?.let { describe(it) }
            Log.i(TAG, "sortie ${layout.label} directe=$direct vers $routed (HDMI max $hdmiMax canaux)")
            OutputStatus(layout, direct, routed, hdmiMax)
        } catch (e: Exception) {
            Log.e(TAG, "AudioTrack refusée", e)
            synth = null
            OutputStatus(layout, direct, null, hdmiMax, error = e.message ?: e.javaClass.simpleName)
        }
    }

    /** Relit l'appareil de sortie (le routage HDMI peut arriver après play()). */
    fun routedTo(): String? = track?.routedDevice?.let { describe(it) }

    fun stop() {
        val s = synth
        if (s != null && running) {
            s.playing = false
            try { Thread.sleep(120) } catch (_: InterruptedException) {} // fondu de sortie
        }
        running = false
        thread?.join(500)
        thread = null
        track?.let { runCatching { it.pause(); it.flush(); it.release() } }
        track = null
        synth = null
    }

    private fun loop(t: AudioTrack, s: Synth) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val buf = ShortArray(CHUNK_FRAMES * s.channels)
        while (running) {
            s.render(buf, CHUNK_FRAMES)
            var off = 0
            while (off < buf.size && running) {
                val n = t.write(buf, off, buf.size - off)
                if (n < 0) { Log.w(TAG, "write $n"); running = false; break }
                off += n
            }
        }
    }

    private fun format(mask: Int) = AudioFormat.Builder()
        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setSampleRate(SAMPLE_RATE)
        .setChannelMask(mask)
        .build()

    private fun hdmiMaxChannels(): Int? {
        val am = context.getSystemService(AudioManager::class.java) ?: return null
        val hdmi = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
            it.type == AudioDeviceInfo.TYPE_HDMI || it.type == AudioDeviceInfo.TYPE_HDMI_ARC
        }
        if (hdmi.isEmpty()) return null
        return hdmi.flatMap { it.channelCounts.toList() }.maxOrNull() ?: 0
    }

    private fun describe(d: AudioDeviceInfo): String {
        val type = when (d.type) {
            AudioDeviceInfo.TYPE_HDMI -> "HDMI"
            AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI ARC"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "haut-parleur intégré"
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB"
            else -> "type ${d.type}"
        }
        val name = d.productName?.toString()?.takeIf { it.isNotBlank() }
        return if (name != null) "$type ($name)" else type
    }

    companion object {
        const val SAMPLE_RATE = 48_000
        const val CHUNK_FRAMES = 480 // 10 ms
        private const val TAG = "Basshunter"
    }
}
