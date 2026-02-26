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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.point
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChartDrawState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.component.shapeComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.insets
import com.patrykandpatrick.vico.compose.common.rememberVerticalLegend
import com.patrykandpatrick.vico.compose.common.vicoTheme
import com.patrykandpatrick.vico.core.cartesian.Scroll
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.LegendItem
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
private fun JetpackComposeAccessibleAITestScoresChart(
  modelProducer: CartesianChartModelProducer,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberVicoScrollState(scrollEnabled = true)
  val drawState = rememberCartesianChartDrawState()
  val density = LocalDensity.current
  val coroutineScope = rememberCoroutineScope()
  val lineColors = listOf(Color(0xff916cda), Color(0xffd877d8), Color(0xfff094bb))
  val legendItemLabelComponent = rememberTextComponent(vicoTheme.textColor)

  Box(modifier) {
    CartesianChartHost(
      chart =
        rememberCartesianChart(
          rememberLineCartesianLayer(
            LineCartesianLayer.LineProvider.series(
              lineColors.map { color ->
                LineCartesianLayer.rememberLine(
                  fill = LineCartesianLayer.LineFill.single(fill(color)),
                  areaFill = null,
                  pointProvider =
                    LineCartesianLayer.PointProvider.single(
                      LineCartesianLayer.point(
                        rememberShapeComponent(fill(color), CorneredShape.Pill)
                      )
                    ),
                )
              }
            )
          ),
          startAxis = VerticalAxis.rememberStart(),
          bottomAxis = HorizontalAxis.rememberBottom(),
          marker = rememberMarker(),
          legend =
            rememberVerticalLegend(
              items = { extraStore ->
                extraStore[aiTestScoresLegendLabelKey].forEachIndexed { index, label ->
                  add(
                    LegendItem(
                      shapeComponent(fill(lineColors[index]), CorneredShape.Pill),
                      legendItemLabelComponent,
                      label,
                    )
                  )
                }
              },
              padding = insets(top = 16.dp),
            ),
          decorations = listOf(rememberHorizontalLine()),
        ),
      modelProducer = modelProducer,
      modifier = Modifier.height(300.dp),
      scrollState = scrollState,
      drawState = drawState,
    )

    // Per-point accessibility overlay — no pointer-input; touches fall through to the chart.
    // y=0 equals the "Human score" baseline.
    if (drawState.isReady) {
      val scroll = scrollState.value // subscribes to scroll; recomposes on every scroll tick
      val nodeSizePx = with(density) { 48.dp.toPx() }
      val halfPx = nodeSizePx / 2f
      val seriesEntries = aiTestScoresData.entries.toList()

      Box(
        Modifier.matchParentSize().semantics {
          isTraversalGroup = true
          contentDescription = "AI test scores line chart, ${seriesEntries.size} series"
          collectionInfo =
            CollectionInfo(
              rowCount = seriesEntries.size,
              columnCount = seriesEntries.maxOf { it.value.size },
            )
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
            var flatIndex = 0
            seriesEntries.forEachIndexed { seriesIndex, (seriesName, seriesData) ->
              seriesData.entries.forEachIndexed { pointIndex, (year, value) ->
                val idx = flatIndex++
                val v = value.toDouble()
                val absVal = if (v >= 0.0) v else -v
                val dir = if (v >= 0.0) "above" else "below"
                val formatted =
                  if (absVal % 1.0 == 0.0) "${absVal.toInt()}" else "%.2f".format(absVal)
                Spacer(
                  Modifier.semantics {
                    traversalIndex = idx.toFloat()
                    contentDescription =
                      "$seriesName, $year: $formatted points $dir human performance"
                    collectionItemInfo =
                      CollectionItemInfo(
                        rowIndex = seriesIndex,
                        rowSpan = 1,
                        columnIndex = pointIndex,
                        columnSpan = 1,
                      )
                  }
                )
              }
            }
          }
        ) { measurables, constraints ->
          val sizePx = nodeSizePx.roundToInt()
          val placeables = measurables.map { it.measure(Constraints.fixed(sizePx, sizePx)) }
          layout(constraints.maxWidth, constraints.maxHeight) {
            var placeableIdx = 0
            seriesEntries.forEach { (_, seriesData) ->
              seriesData.entries.forEach { (year, value) ->
                val px = drawState.pointX(year.toDouble(), scroll)
                val py = drawState.pointY(value.toDouble())
                placeables[placeableIdx++].place(
                  (px - halfPx).roundToInt(),
                  (py - halfPx).roundToInt(),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun JetpackComposeAccessibleAITestScoresChart(modifier: Modifier = Modifier) {
  val modelProducer = remember { CartesianChartModelProducer() }
  LaunchedEffect(Unit) {
    modelProducer.runTransaction {
      // Learn more: https://patrykandpatrick.com/vmml6t.
      lineSeries { aiTestScoresData.forEach { (_, map) -> series(map.keys, map.values) } }
      extras { extraStore -> extraStore[aiTestScoresLegendLabelKey] = aiTestScoresData.keys }
    }
  }
  JetpackComposeAccessibleAITestScoresChart(modelProducer, modifier)
}
