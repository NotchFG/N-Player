package com.notch.nplayer.playback

import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KaraokeManager @Inject constructor(
    val processor: KaraokeProcessor,
) {
    private val _mode = MutableStateFlow(0)
    val mode: StateFlow<Int> = _mode

    fun setMode(mode: Int) {
        val m = mode.coerceIn(0, 2)
        _mode.value = m
        processor.mode = m
    }

    private fun publish(name: String) {}

    private val _vocal = MutableStateFlow(1f)
    val vocalFlow: StateFlow<Float> = _vocal
    private val _drums = MutableStateFlow(1f)
    val drumsFlow: StateFlow<Float> = _drums
    private val _bass = MutableStateFlow(1f)
    val bassFlow: StateFlow<Float> = _bass
    private val _guitar = MutableStateFlow(1f)
    val guitarFlow: StateFlow<Float> = _guitar
    private val _others = MutableStateFlow(1f)
    val othersFlow: StateFlow<Float> = _others

    var vocalGain: Float
        get() = processor.vocalGain
        set(v) { val c = v.coerceIn(0f, 2f); processor.vocalGain = c; _vocal.value = c }
    var drumsGain: Float
        get() = processor.drumsGain
        set(v) { val c = v.coerceIn(0f, 2f); processor.drumsGain = c; _drums.value = c }
    var bassGain: Float
        get() = processor.bassGain
        set(v) { val c = v.coerceIn(0f, 2f); processor.bassGain = c; _bass.value = c }
    var guitarGain: Float
        get() = processor.guitarGain
        set(v) { val c = v.coerceIn(0f, 2f); processor.guitarGain = c; _guitar.value = c }
    var othersGain: Float
        get() = processor.othersGain
        set(v) { val c = v.coerceIn(0f, 2f); processor.othersGain = c; _others.value = c }

    private val _instrumental = MutableStateFlow(1f)
    val instrumentalFlow: StateFlow<Float> = _instrumental

    var instrumentalGain: Float
        get() = processor.instrumentalGain
        set(v) { val c = v.coerceIn(0f, 2f); processor.instrumentalGain = c; _instrumental.value = c }
}