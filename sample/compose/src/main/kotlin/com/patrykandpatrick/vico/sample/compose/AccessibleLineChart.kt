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

package com.patrykandpatrick.vico.sample.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChartDrawState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.Scroll
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.math.roundToInt

private data class DataPoint(val label: String, val value: Float)

private val chartData =
  listOf(
    DataPoint("Jan 2024", 4f),
    DataPoint("Feb 2024", 6f),
    DataPoint("Mar 2024", 9f),
    DataPoint("Apr 2024", 12f),
    DataPoint("May 2024", 15f),
    DataPoint("Jun 2024", 18f),
    DataPoint("Jul 2024", 20f),
    DataPoint("Aug 2024", 17f),
    DataPoint("Sep 2024", 14f),
    DataPoint("Oct 2024", 11f),
    DataPoint("Nov 2024", 8f),
    DataPoint("Dec 2024", 5f),
    DataPoint("Jan 2025", 7f),
    DataPoint("Feb 2025", 10f),
    DataPoint("Mar 2025", 13f),
    DataPoint("Apr 2025", 16f),
    DataPoint("May 2025", 21f),
    DataPoint("Jun 2025", 25f),
    DataPoint("Jul 2025", 22f),
    DataPoint("Aug 2025", 19f),
  )

@Composable
private fun JetpackComposeAccessibleLineChart(
  modelProducer: CartesianChartModelProducer,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberVicoScrollState()
  val drawState = rememberCartesianChartDrawState()
  val density = LocalDensity.current
  val coroutineScope = rememberCoroutineScope()

  Box(modifier) {
    CartesianChartHost(
      chart =
        rememberCartesianChart(
          rememberLineCartesianLayer(),
          startAxis = VerticalAxis.rememberStart(),
          bottomAxis = HorizontalAxis.rememberBottom(),
        ),
      modelProducer = modelProducer,
      modifier = Modifier.height(300.dp),
      scrollState = scrollState,
      drawState = drawState,
    )

    // Per-point accessibility overlay — no pointer-input modifiers so all touch events
    // pass through to the CartesianChartHost Canvas beneath.
    if (drawState.isReady) {
      val scroll = scrollState.value // subscribes to scroll; recomposes on every scroll tick
      val nodeSizePx = with(density) { 48.dp.toPx() }
      val halfPx = nodeSizePx / 2f

      Box(
        Modifier.matchParentSize().semantics {
          isTraversalGroup = true
          contentDescription = "Monthly Sales line chart, ${chartData.size} data points"
          collectionInfo = CollectionInfo(rowCount = 1, columnCount = chartData.size)
          horizontalScrollAxisRange =
            ScrollAxisRange(value = { scrollState.value }, maxValue = { scrollState.maxValue })
          scrollBy { x, _ ->
            coroutineScope.launch { scrollState.scroll(Scroll.Relative.pixels(x)) }
            true
          }
        }
      ) {
        Layout(
          content = {
            chartData.forEachIndexed { index, point ->
              Spacer(
                Modifier.semantics {
                  traversalIndex = index.toFloat()
                  contentDescription = "${point.label}: ${point.value.toInt()} units"
                  collectionItemInfo =
                    CollectionItemInfo(
                      rowIndex = 0,
                      rowSpan = 1,
                      columnIndex = index,
                      columnSpan = 1,
                    )
                }
              )
            }
          }
        ) { measurables, constraints ->
          val sizePx = nodeSizePx.roundToInt()
          val placeables = measurables.map { it.measure(Constraints.fixed(sizePx, sizePx)) }
          layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { index, placeable ->
              val px = drawState.pointX(index.toDouble(), scroll)
              val py = drawState.pointY(chartData[index].value.toDouble())
              placeable.place((px - halfPx).roundToInt(), (py - halfPx).roundToInt())
            }
          }
        }
      }
    }
  }
}

@Composable
fun JetpackComposeAccessibleLineChart(modifier: Modifier = Modifier) {
  val modelProducer = remember { CartesianChartModelProducer() }
  LaunchedEffect(Unit) {
    modelProducer.runTransaction {
      // Learn more: https://patrykandpatrick.com/vmml6t.
      lineSeries { series(chartData.indices.toList(), chartData.map { it.value }) }
    }
  }
  JetpackComposeAccessibleLineChart(modelProducer, modifier)
}

@Composable
@Preview
private fun Preview() {
  val modelProducer = remember { CartesianChartModelProducer() }
  // Use `runBlocking` only for previews, which don't support asynchronous execution.
  runBlocking {
    modelProducer.runTransaction {
      // Learn more: https://patrykandpatrick.com/vmml6t.
    lineSeries { series(chartData.indices.toList(), chartData.map { it.value }) }
    }
  }
  PreviewBox { JetpackComposeAccessibleLineChart(modelProducer) }
}
