package com.notch.nplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.notch.nplayer.playback.EqualizerManager
import com.notch.nplayer.playback.EqualizerUiState
import com.notch.nplayer.playback.EqPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class EqualizerViewModel @Inject constructor(
    private val manager: EqualizerManager,
) : ViewModel() {

    val state: StateFlow<EqualizerUiState> = manager.uiState

    fun setEnabled(enabled: Boolean) = manager.setEnabled(enabled)

    fun setBandLevel(index: Int, levelDb: Float) = manager.setBandLevel(index, levelDb)

    fun applyPreset(preset: EqPreset) = manager.applyPreset(preset)

    fun setBassStrength(strength: Int) = manager.setBassStrength(strength)

    fun setVirtualizerStrength(strength: Int) = manager.setVirtualizerStrength(strength)

    fun reset() = manager.reset()
}
