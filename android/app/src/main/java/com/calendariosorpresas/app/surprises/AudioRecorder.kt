package com.calendariosorpresas.app.surprises

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.time.Duration

/**
 * Records the microphone to an AAC file in the app's cache. Create it, start
 * and stop it on the main thread. Needs the RECORD_AUDIO permission.
 */
internal class AudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var output: File? = null
    private var maxReached = false

    val isRecording: Boolean get() = recorder != null

    /**
     * Starts recording. The recorder stops by itself at [max] and then calls
     * [onMaxReached]; call [stop] from there to get the file.
     */
    fun start(max: Duration, onMaxReached: () -> Unit) {
        check(recorder == null) { "Already recording" }
        val file = newRecordingFile(context)
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setAudioEncodingBitRate(96_000)
            mediaRecorder.setAudioSamplingRate(44_100)
            mediaRecorder.setMaxDuration(max.toMillis().toInt())
            mediaRecorder.setOutputFile(file.path)
            mediaRecorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    maxReached = true
                    onMaxReached()
                }
            }
            mediaRecorder.prepare()
            mediaRecorder.start()
        } catch (e: Exception) {
            mediaRecorder.release()
            file.delete()
            throw e
        }
        recorder = mediaRecorder
        output = file
        maxReached = false
    }

    /** Stops and returns the recording, or null when nothing usable was recorded. */
    fun stop(): File? {
        val mediaRecorder = recorder ?: return null
        recorder = null
        // stop() throws when nothing was recorded, and may throw after the
        // recorder already stopped itself at the maximum; that file is complete.
        val complete = try {
            mediaRecorder.stop()
            true
        } catch (e: RuntimeException) {
            maxReached
        }
        mediaRecorder.release()
        val file = output
        output = null
        if (!complete) file?.delete()
        return if (complete) file else null
    }

    /** Drops a recording in progress, for when the screen goes away. */
    fun discard() {
        stop()?.delete()
    }
}
