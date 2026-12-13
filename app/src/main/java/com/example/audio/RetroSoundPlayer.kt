package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.R

enum class SfxType {
  KEYCLICK,
  SUBMIT,
  DISCOVER,
  CONTRADICTION,
  DEFLECT_ANGER,
  DEFLECT_SHYNESS,
  DEFLECT_CONFUSION,
  DEFLECT_SHOCK,
  QUIZ_PASS,
  QUIZ_FAIL,
}

class RetroSoundPlayer(context: Context) {
  private val soundPool: SoundPool
  private val soundIds = mutableMapOf<SfxType, Int>()
  var enabled: Boolean = true

  init {
    val attrs = AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_GAME)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .build()
    soundPool = SoundPool.Builder()
      .setMaxStreams(4)
      .setAudioAttributes(attrs)
      .build()

    soundIds[SfxType.KEYCLICK] = soundPool.load(context, R.raw.sfx_keyclick, 1)
    soundIds[SfxType.SUBMIT] = soundPool.load(context, R.raw.sfx_submit, 1)
    soundIds[SfxType.DISCOVER] = soundPool.load(context, R.raw.sfx_discover, 1)
    soundIds[SfxType.CONTRADICTION] = soundPool.load(context, R.raw.sfx_contradiction, 1)
    soundIds[SfxType.DEFLECT_ANGER] = soundPool.load(context, R.raw.sfx_deflect_anger, 1)
    soundIds[SfxType.DEFLECT_SHYNESS] = soundPool.load(context, R.raw.sfx_deflect_shy, 1)
    soundIds[SfxType.DEFLECT_CONFUSION] = soundPool.load(context, R.raw.sfx_deflect_confuse, 1)
    soundIds[SfxType.DEFLECT_SHOCK] = soundPool.load(context, R.raw.sfx_deflect_shock, 1)
    soundIds[SfxType.QUIZ_PASS] = soundPool.load(context, R.raw.sfx_quiz_pass, 1)
    soundIds[SfxType.QUIZ_FAIL] = soundPool.load(context, R.raw.sfx_quiz_fail, 1)
  }

  fun play(type: SfxType, volume: Float = 0.7f) {
    if (!enabled) return
    val id = soundIds[type] ?: return
    soundPool.play(id, volume, volume, 1, 0, 1.0f)
  }

  fun release() {
    soundPool.release()
  }
}
