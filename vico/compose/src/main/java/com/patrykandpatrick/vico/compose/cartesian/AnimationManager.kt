/*
 * Copyright 2025 by Patryk Goworowski and Patrick Michalik.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.patrykandpatrick.vico.compose.cartesian

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.RememberObserver
import com.patrykandpatrick.vico.core.common.Animation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Manages animation state and coordination for Cartesian charts.
 *
 * This class handles the complex animation lifecycle including main animation,
 * frame generation, and cleanup operations.
 */
internal class AnimationManager(
  private val scope: CoroutineScope,
  private val isInPreview: Boolean,
) : RememberObserver {

  private var mainAnimationJob: Job? = null
  private var animationFrameJob: Job? = null
  private var finalAnimationFrameJob: Job? = null
  private var isAnimationRunning: Boolean = false
  private var isAnimationFrameGenerationRunning = false

  /**
   * Starts an animation with the given specification and transform function.
   *
   * @param animationSpec the animation specification to use
   * @param chartId the ID of the chart being animated
   * @param hasExistingModel whether there's an existing model to animate from
   * @param animateIn whether to animate in from scratch
   * @param transformModel function to call for each animation frame
   */
  fun startAnimation(
    animationSpec: AnimationSpec<Float>?,
    chartId: UUID,
    hasExistingModel: Boolean,
    animateIn: Boolean,
    transformModel: suspend (key: Any, fraction: Float) -> Unit,
  ) {
    if (animationSpec != null && !isInPreview && (hasExistingModel || animateIn)) {
      startAnimatedTransition(animationSpec, chartId, transformModel)
    } else {
      startImmediateTransition(chartId, transformModel)
    }
  }

  /**
   * Cancels all running animations.
   */
  suspend fun cancelAnimations() {
    mainAnimationJob?.cancelAndJoin()
    animationFrameJob?.cancelAndJoin()
    finalAnimationFrameJob?.cancelAndJoin()
    isAnimationRunning = false
    isAnimationFrameGenerationRunning = false
  }

  /**
   * Starts an animated transition using the provided animation specification.
   */
  private fun startAnimatedTransition(
    animationSpec: AnimationSpec<Float>,
    chartId: UUID,
    transformModel: suspend (key: Any, fraction: Float) -> Unit,
  ) {
    isAnimationRunning = true
    mainAnimationJob = scope.launch {
      animate(
        initialValue = Animation.range.start,
        targetValue = Animation.range.endInclusive,
        animationSpec = animationSpec,
      ) { fraction, _ ->
        handleAnimationFrame(chartId, fraction, transformModel)
      }
    }
  }

  /**
   * Starts an immediate transition without animation.
   */
  private fun startImmediateTransition(
    chartId: UUID,
    transformModel: suspend (key: Any, fraction: Float) -> Unit,
  ) {
    finalAnimationFrameJob = scope.launch {
      transformModel(chartId, Animation.range.endInclusive)
    }
  }

  /**
   * Handles individual animation frames, managing frame generation concurrency.
   */
  private fun handleAnimationFrame(
    chartId: UUID,
    fraction: Float,
    transformModel: suspend (key: Any, fraction: Float) -> Unit,
  ) {
    when {
      !isAnimationRunning -> return
      !isAnimationFrameGenerationRunning -> {
        isAnimationFrameGenerationRunning = true
        animationFrameJob = scope.launch {
          transformModel(chartId, fraction)
          isAnimationFrameGenerationRunning = false
        }
      }

      fraction == 1f -> {
        finalAnimationFrameJob = scope.launch(Dispatchers.Default) {
          animationFrameJob?.cancelAndJoin()
          transformModel(chartId, fraction)
          isAnimationFrameGenerationRunning = false
        }
      }
    }
  }

  // RememberObserver implementation
  override fun onRemembered() {
    // No setup needed
  }

  override fun onForgotten() {
    cleanup()
  }

  override fun onAbandoned() {
    cleanup()
  }

  /**
   * Cleanup function to cancel all animations when the manager is no longer needed.
   */
  private fun cleanup() {
    mainAnimationJob?.cancel()
    animationFrameJob?.cancel()
    finalAnimationFrameJob?.cancel()
  }
}
