// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.expanded.composables

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.campfire.audioplayer.AudioPlayer
import app.campfire.common.compose.extensions.readoutFormat
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.LocalPlatformSymbols
import app.campfire.common.compose.icons.rounded.KeyboardDoubleArrowRight
import app.campfire.core.extensions.fluentIf
import ir.mahozad.multiplatform.wavyslider.WaveDirection
import ir.mahozad.multiplatform.wavyslider.material3.Track
import ir.mahozad.multiplatform.wavyslider.material3.WavySlider
import kotlin.time.Duration

val DefaultThumbSize = DpSize(4.dp, 44.dp)
val SmallThumbSize = DpSize(4.dp, 32.dp)
private val SlimThumbWidth = 4.dp

private val SeekableStates = setOf(
  AudioPlayer.State.Playing,
  AudioPlayer.State.Paused,
  AudioPlayer.State.Buffering,
)

@Composable
internal fun PlaybackSeekBar(
  state: AudioPlayer.State,
  currentTime: Duration,
  currentDuration: Duration,
  playbackSpeed: Float,
  onSeek: (Float) -> Unit,
  modifier: Modifier = Modifier,
  waveEnabled: Boolean = true,
  thumbSize: DpSize = DefaultThumbSize,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
  Column(
    modifier = modifier,
  ) {
    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val isInteracting = isPressed || isDragged

    fun calculateProgress(): Float = if (currentDuration.inWholeMilliseconds == 0L) {
      0f
    } else {
      (currentTime / currentDuration).toFloat()
    }

    var sliderValue by remember { mutableStateOf(calculateProgress()) }
    val softSliderValue by animateFloatAsState(sliderValue)
    LaunchedEffect(isInteracting, state, currentTime, currentDuration) {
      if (!isInteracting) {
        sliderValue = calculateProgress()
      }
    }

    // iOS gets a slimmer one, as Apple's players have
    val isSlim = LocalPlatformSymbols.current != null
    val isWaving = state == AudioPlayer.State.Playing && waveEnabled
    val waveHeight = if (isWaving) 16.dp else 0.dp
    val waveVelocity = if (isWaving) 40.dp else 0.dp
    val waveThickness = if (isWaving) 12.dp else 16.dp

    val colors = SliderDefaults.colors(
      inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainer,
    )
    val enabled = state in SeekableStates
    if (isSlim) {
      SlimWavySlider(
        enabled = enabled,
        value = softSliderValue,
        onValueChange = { sliderValue = it },
        onValueChangeFinished = { onSeek(sliderValue) },
        interactionSource = interactionSource,
        isInteracting = isInteracting,
        isWaving = isWaving && !isInteracting,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp),
      )
    } else {
      WavySlider(
        enabled = enabled,
        value = softSliderValue,
        onValueChange = { sliderValue = it },
        onValueChangeFinished = {
          onSeek(sliderValue)
        },
        interactionSource = interactionSource,
        colors = colors,
        waveLength = 50.dp,
        waveHeight = waveHeight,
        waveVelocity = waveVelocity to WaveDirection.TAIL,
        waveThickness = waveThickness,
        thumb = {
          SliderDefaults.Thumb(
            interactionSource = interactionSource,
            colors = colors,
            enabled = enabled,
            thumbSize = thumbSize,
          )
        },
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp),
      )
    }

    Row(
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 32.dp),
    ) {
      val currentTimeLabel = if (isInteracting) {
        currentDuration.times(sliderValue.toDouble()).readoutFormat()
      } else {
        currentTime.readoutFormat()
      }

      Text(
        text = currentTimeLabel,
        style = MaterialTheme.typography.labelSmall,
      )

      Spacer(Modifier.weight(1f))

      val isAccelerated = playbackSpeed != 1f
      AnimatedVisibility(
        visible = isAccelerated,
      ) {
        Icon(
          CampfireIcons.Rounded.KeyboardDoubleArrowRight,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.secondary,
        )
      }

      val currentRemainingDuration = (currentDuration - currentTime).div(playbackSpeed.toDouble())
      Text(
        text = currentRemainingDuration.readoutFormat(),
        style = MaterialTheme.typography.labelSmall.fluentIf(isAccelerated) {
          copy(
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.secondary,
            fontSize = 12.sp,
          )
        },
      )
    }
  }
}

/** Thin, with a slight thumb, both thickening under the finger. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlimWavySlider(
  enabled: Boolean,
  value: Float,
  onValueChange: (Float) -> Unit,
  onValueChangeFinished: () -> Unit,
  interactionSource: MutableInteractionSource,
  isInteracting: Boolean,
  isWaving: Boolean,
  modifier: Modifier = Modifier,
) {
  val thickness by animateDpAsState(
    when {
      isInteracting -> 16.dp
      isWaving -> 6.dp
      else -> 8.dp
    },
  )
  val thumbHeight by animateDpAsState(if (isInteracting) 32.dp else 20.dp)
  val colors = SliderDefaults.colors(
    inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
  )
  val thumbColor = if (enabled) colors.thumbColor else colors.disabledThumbColor
  WavySlider(
    value = value,
    onValueChange = onValueChange,
    onValueChangeFinished = onValueChangeFinished,
    enabled = enabled,
    interactionSource = interactionSource,
    thumb = {
      // As much to hold as any slider, around the little there is to see
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(SlimThumbWidth, 44.dp),
      ) {
        Box(
          Modifier
            .size(SlimThumbWidth, thumbHeight)
            .background(thumbColor, CircleShape),
        )
      }
    },
    track = { sliderState ->
      SliderDefaults.Track(
        sliderState = sliderState,
        colors = colors,
        enabled = enabled,
        thumbTrackGapSize = 4.dp,
        drawStopIndicator = null,
        waveLength = 36.dp,
        waveHeight = if (isWaving) 10.dp else 0.dp,
        waveVelocity = (if (isWaving) 40.dp else 0.dp) to WaveDirection.TAIL,
        waveThickness = thickness,
        trackThickness = thickness,
      )
    },
    modifier = modifier,
  )
}
