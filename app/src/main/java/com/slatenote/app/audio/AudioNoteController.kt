package com.slatenote.app.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/**
 * Manages offline AAC/M4A voice note recording and playback synced with notebooks/pages.
 */
class AudioNoteController(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingStartMs: Long = 0L

    private var player: MediaPlayer? = null
    private var playingClipId: String? = null

    val isRecording: Boolean get() = recorder != null

    fun startRecording(destFile: File) {
        stopPlayback()
        stopRecordingInternal(discard = true)
        destFile.parentFile?.mkdirs()

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioEncodingBitRate(96_000)
        mr.setAudioSamplingRate(44_100)
        mr.setOutputFile(destFile.absolutePath)
        mr.prepare()
        mr.start()

        recorder = mr
        recordingFile = destFile
        recordingStartMs = System.currentTimeMillis()
    }

    fun stopRecording(): Long {
        val elapsed = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(500L)
        stopRecordingInternal(discard = false)
        return elapsed
    }

    private fun stopRecordingInternal(discard: Boolean) {
        val mr = recorder ?: return
        recorder = null
        runCatching { mr.stop() }
        runCatching { mr.release() }
        if (discard) {
            recordingFile?.delete()
        }
        recordingFile = null
    }

    fun togglePlayback(clipId: String, file: File, onFinished: () -> Unit): Boolean {
        if (!file.exists()) return false
        if (playingClipId == clipId && player?.isPlaying == true) {
            stopPlayback()
            return false
        }
        stopPlayback()
        val mp = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnCompletionListener {
                stopPlayback()
                onFinished()
            }
            prepare()
            start()
        }
        player = mp
        playingClipId = clipId
        return true
    }

    fun stopPlayback() {
        val mp = player ?: return
        player = null
        playingClipId = null
        runCatching {
            if (mp.isPlaying) mp.stop()
            mp.release()
        }
    }

    fun currentPlayingId(): String? = playingClipId

    fun release() {
        stopRecordingInternal(discard = true)
        stopPlayback()
    }
}
