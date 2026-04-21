package com.codex.iskraworlds.ui

import android.media.AudioManager
import android.media.ToneGenerator
import com.codex.iskraworlds.engine.BoardEvent
import com.codex.iskraworlds.engine.PlayState
import com.codex.iskraworlds.engine.TurnResolution

class GameFeedback {
    private val toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 40)

    fun play(resolution: TurnResolution, playState: PlayState) {
        val triggeredSpecial = resolution.events.any { it is BoardEvent.SpecialTriggered }
        val usedShuffle = resolution.events.any { it is BoardEvent.ShuffleChargeUsed }
        when {
            playState == PlayState.WON -> {
                toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 180)
                toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP2, 260)
            }

            usedShuffle -> toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 120)
            triggeredSpecial -> toneGenerator.startTone(ToneGenerator.TONE_CDMA_ALERT_AUTOREDIAL_LITE, 140)
            resolution.accepted -> toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
        }
    }

    fun release() {
        toneGenerator.release()
    }
}
