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

import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

private const val DIVISION_GUARD = 1e-6f

/**
 * Holds pixel-coordinate information captured after each draw pass of a [CartesianChartHost]. Pass
 * an instance to [CartesianChartHost] and use [pointX] / [pointY] to convert data values to canvas
 * pixel coordinates, e.g. for placing per-point accessibility overlays.
 */
public class CartesianChartDrawState {
  private var boundsLeft by mutableFloatStateOf(0f)
  private var boundsTop by mutableFloatStateOf(0f)
  private var boundsRight by mutableFloatStateOf(0f)
  private var boundsBottom by mutableFloatStateOf(0f)
  private var xSpacing by mutableFloatStateOf(0f)
  private var startPadding by mutableFloatStateOf(0f)
  private var minX by mutableFloatStateOf(0f)
  private var xStep by mutableFloatStateOf(1f)
  private var minY by mutableFloatStateOf(0f)
  private var yLength by mutableFloatStateOf(1f)

  /** `true` once the first draw pass has completed and coordinates are available. */
  public val isReady: Boolean
    get() = boundsRight > boundsLeft

  internal fun update(
    layerBounds: RectF,
    xSpacing: Float,
    startPadding: Float,
    minX: Double,
    xStep: Double,
    minY: Double,
    yLength: Double,
  ) {
    boundsLeft = layerBounds.left
    boundsTop = layerBounds.top
    boundsRight = layerBounds.right
    boundsBottom = layerBounds.bottom
    this.xSpacing = xSpacing
    this.startPadding = startPadding
    this.minX = minX.toFloat()
    this.xStep = xStep.toFloat().coerceAtLeast(DIVISION_GUARD)
    this.minY = minY.toFloat()
    this.yLength = yLength.toFloat().coerceAtLeast(DIVISION_GUARD)
  }

  /**
   * Returns the canvas x-coordinate (pixels) for a given data [dataX] value and current [scroll]
   * (in pixels, from [VicoScrollState.value]).
   */
  public fun pointX(dataX: Double, scroll: Float): Float =
    boundsLeft + startPadding - scroll +
      xSpacing * ((dataX - minX) / xStep).toFloat()

  /**
   * Returns the canvas y-coordinate (pixels) for a given data [dataY] value.
   */
  public fun pointY(dataY: Double): Float =
    boundsBottom - ((dataY - minY) / yLength).toFloat() * (boundsBottom - boundsTop)
}

/** Creates and remembers a [CartesianChartDrawState] instance. */
@Composable
public fun rememberCartesianChartDrawState(): CartesianChartDrawState =
  remember { CartesianChartDrawState() }
