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
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChartDrawState
import com.patrykandpatrick.vico.core.cartesian.Scroll
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.point
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.component.shapeComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.common.insets
import com.patrykandpatrick.vico.compose.common.rememberVerticalLegend
import com.patrykandpatrick.vico.compose.common.shape.rounded
import com.patrykandpatrick.vico.compose.common.vicoTheme
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.core.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.core.common.LegendItem
import com.patrykandpatrick.vico.core.common.Position
import com.patrykandpatrick.vico.core.common.data.ExtraStore
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import kotlinx.coroutines.runBlocking

private val LegendLabelKey = ExtraStore.Key<Set<String>>()

@Composable
private fun rememberHorizontalLine(): HorizontalLine {
  val fill = fill(Color(0xfffdc8c4))
  val line = rememberLineComponent(fill = fill, thickness = 2.dp)
  val labelComponent =
    rememberTextComponent(
      margins = insets(start = 6.dp),
      padding = insets(start = 8.dp, end = 8.dp, bottom = 2.dp),
      background =
        shapeComponent(fill, CorneredShape.rounded(bottomLeft = 4.dp, bottomRight = 4.dp)),
    )
  return remember {
    HorizontalLine(
      y = { 0.0 },
      line = line,
      labelComponent = labelComponent,
      label = { "Human score" },
      verticalLabelPosition = Position.Vertical.Bottom,
    )
  }
}


private val data =
  mapOf<String, Map<Int, Number>>(
    "Image recognition" to
      mapOf(
        2009 to -100,
        2012 to -44.16,
        2014 to -6.8,
        2015 to 0.69,
        2016 to 6.62,
        2018 to 11.69,
        2019 to 9.52,
        2020 to 16.45,
        2021 to -100,
        2022 to -48.04, 2023 to -12.64, 2024 to 10.00, 2025 to -9.00, 2026 to -5.00
      ),
    "Nuanced-language interpretation" to mapOf(
      2009 to -80,
      2012 to -24.16,
      2014 to 14.8,
      2015 to 20.69,
      2016 to 26.62,
      2018 to 31.69,
      2019 to 29.52,
      2020 to 36.45,
      2021 to -20,
      2022 to -28.04, 2023 to 12.64, 2024 to 10.00, 2025 to 19.00, 2026 to 15.00),
    "Programming" to mapOf(
      2009 to -60,
      2012 to -4.16,
      2014 to 36.8,
      2015 to 40.69,
      2016 to 46.62,
      2018 to 51.69,
      2019 to 59.52,
      2020 to 56.45,
      2021 to 60,
      2022 to -8.04, 2023 to 32.64, 2024 to 12.00, 2025 to 39.00, 2026 to 35.00)
  )

@Composable
private fun AccessibleChunksLineChart(
  isChunks: Boolean,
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
                extraStore[LegendLabelKey].forEachIndexed { index, label ->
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
      val seriesEntries = data.entries.toList()
      val allYears = seriesEntries.first().value.keys.toList()

      Box(
        Modifier.matchParentSize().semantics {
          isTraversalGroup = true
          contentDescription = "AI test scores line chart, ${seriesEntries.size} series"
          collectionInfo =
            if (isChunks)
              CollectionInfo(rowCount = 1, columnCount = allYears.size)
            else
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
            if (isChunks) {
              allYears.forEachIndexed { yearIndex, year ->
                val parts = seriesEntries.joinToString(", ") { (name, pts) ->
                  val v = pts[year]?.toDouble() ?: 0.0
                  val formatted = if (v % 1.0 == 0.0) "${v.toInt()}" else "%.2f".format(v)
                  "$name $formatted"
                }
                Spacer(
                  Modifier.semantics {
                    traversalIndex = yearIndex.toFloat()
                    contentDescription = "year $year, $parts"
                    collectionItemInfo = CollectionItemInfo(
                      rowIndex = 0, rowSpan = 1, columnIndex = yearIndex, columnSpan = 1,
                    )
                  }
                )
              }
            } else {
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
          }
        ) { measurables, constraints ->
          val sizePx = nodeSizePx.roundToInt()
          val placeables =
            if (isChunks) {
              // Each year's node height spans from the topmost to bottommost series point.
              allYears.mapIndexed { yearIndex, year ->
                val yValues = seriesEntries.mapNotNull { (_, pts) -> pts[year]?.toDouble() }
                val minPy = yValues.minOf { drawState.pointY(it) }
                val maxPy = yValues.maxOf { drawState.pointY(it) }
                val spanHeight = (maxPy - minPy + nodeSizePx).roundToInt().coerceAtLeast(sizePx)
                measurables[yearIndex].measure(Constraints.fixed(sizePx, spanHeight))
              }
            } else {
              measurables.map { it.measure(Constraints.fixed(sizePx, sizePx)) }
            }
          layout(constraints.maxWidth, constraints.maxHeight) {
            if (isChunks) {
              allYears.forEachIndexed { yearIndex, year ->
                val px = drawState.pointX(year.toDouble(), scroll)
                val yValues = seriesEntries.mapNotNull { (_, pts) -> pts[year]?.toDouble() }
                val minPy = yValues.minOf { drawState.pointY(it) }
                placeables[yearIndex].place(
                  (px - halfPx).roundToInt(),
                  (minPy - halfPx).roundToInt(),
                )
              }
            } else {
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
}

@Composable
fun AccessibleChunksLineChart(modifier: Modifier = Modifier) {
  val modelProducer = remember { CartesianChartModelProducer() }
  LaunchedEffect(Unit) {
    modelProducer.runTransaction {
      // Learn more: https://patrykandpatrick.com/vmml6t.
      lineSeries { data.forEach { (_, map) -> series(map.keys, map.values) } }
      extras { extraStore -> extraStore[LegendLabelKey] = data.keys }
    }
  }
  AccessibleChunksLineChart(true, modelProducer, modifier)
}

@Composable
@Preview
private fun Preview() {
  val modelProducer = remember { CartesianChartModelProducer() }
  // Use `runBlocking` only for previews, which don’t support asynchronous execution.
  runBlocking {
    modelProducer.runTransaction {
      // Learn more: https://patrykandpatrick.com/vmml6t.
      lineSeries { data.forEach { (_, map) -> series(map.keys, map.values) } }
      extras { extraStore -> extraStore[LegendLabelKey] = data.keys }
    }
}
  PreviewBox { AccessibleChunksLineChart(true, modelProducer) }
}
