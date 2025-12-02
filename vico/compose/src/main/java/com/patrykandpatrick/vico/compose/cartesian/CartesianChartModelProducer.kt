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
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalInspectionMode
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartData
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartDataState
import com.patrykandpatrick.vico.compose.common.rememberWrappedValue
import com.patrykandpatrick.vico.core.cartesian.CartesianChart
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModel
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartRanges
import com.patrykandpatrick.vico.core.cartesian.data.MutableCartesianChartRanges
import com.patrykandpatrick.vico.core.cartesian.data.PreviewContext
import com.patrykandpatrick.vico.core.cartesian.data.toImmutable
import com.patrykandpatrick.vico.core.common.Animation
import com.patrykandpatrick.vico.core.common.NEW_PRODUCER_ERROR_MESSAGE
import com.patrykandpatrick.vico.core.common.ValueWrapper
import com.patrykandpatrick.vico.core.common.data.MutableExtraStore
import com.patrykandpatrick.vico.core.common.getValue
import com.patrykandpatrick.vico.core.common.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

internal val defaultCartesianDiffAnimationSpec: AnimationSpec<Float> =
  tween(durationMillis = Animation.DIFF_DURATION)


/**
 * Collects chart data state from the producer and manages animations.
 *
 * This function has been refactored to use AnimationManager for better separation of concerns.
 */
@Composable
internal fun CartesianChartModelProducer.collectAsState(
  chart: CartesianChart,
  animationSpec: AnimationSpec<Float>?,
  animateIn: Boolean,
  ranges: MutableCartesianChartRanges,
): State<CartesianChartData> {
  validateProducerUsage()

  val dataState = remember(chart.id) { CartesianChartDataState() }
  val extraStore = remember(chart.id) { MutableExtraStore() }
  val isInPreview = LocalInspectionMode.current
  val scope = rememberCoroutineScope { getCoroutineContext(isInPreview) }
  val chartState = rememberWrappedValue(chart)
  val animationManager = remember(chart.id) { AnimationManager(scope, isInPreview) }

  LaunchRegistration(chart.id, animateIn, isInPreview) {
    scope.launch {
      registerForUpdates(
        key = chartState.value.id,
        cancelAnimation = { animationManager.cancelAnimations() },
        startAnimation = { transformModel ->
          animationManager.startAnimation(
            animationSpec = animationSpec,
            chartId = chartState.value.id,
            hasExistingModel = dataState.value.model != null,
            animateIn = animateIn,
            transformModel = transformModel
          )
        },
        prepareForTransformation = { model, extraStore, ranges ->
          chartState.value.prepareForTransformation(model, extraStore, ranges)
        },
        transform = { extraStore, fraction ->
          chartState.value.transform(extraStore, fraction)
        },
        hostExtraStore = extraStore,
        updateRanges = { model ->
          updateChartRanges(ranges, model, chartState.value)
        },
        onUpdate = { model, ranges, extraStore ->
          dataState.set(model, ranges, extraStore)
        }
      )
    }

    return@LaunchRegistration {
      unregisterFromUpdates(chartState.value.id)
    }
  }

  return dataState
}

/**
 * Validates that the producer is being used correctly (no recreation).
 */
@Composable
private fun CartesianChartModelProducer.validateProducerUsage() {
  var previousHashCode by remember { ValueWrapper<Int?>(null) }
  val hashCode = hashCode()
  check(previousHashCode == null || hashCode == previousHashCode) { NEW_PRODUCER_ERROR_MESSAGE }
  previousHashCode = hashCode
}


/**
 * Updates chart ranges based on the model.
 */
private fun updateChartRanges(
  ranges: MutableCartesianChartRanges,
  model: CartesianChartModel?,
  chart: CartesianChart
): CartesianChartRanges {
  ranges.reset()
  return if (model != null) {
    chart.updateRanges(ranges, model)
    ranges.toImmutable()
  } else {
    CartesianChartRanges.Empty
  }
}

@Composable
private fun LaunchRegistration(
  chartID: UUID,
  animateIn: Boolean,
  isInPreview: Boolean,
  block: () -> () -> Unit,
) {
  if (isInPreview) {
    runBlocking(getCoroutineContext(isPreview = true)) { block() }
  } else {
    LaunchedEffect(chartID, animateIn) {
      withContext(getCoroutineContext(isPreview = false)) {
        val disposable = block()
        currentCoroutineContext().job.invokeOnCompletion { disposable() }
      }
    }
  }
}

private fun getCoroutineContext(isPreview: Boolean): CoroutineContext =
  if (isPreview) Dispatchers.Unconfined + PreviewContext else EmptyCoroutineContext
