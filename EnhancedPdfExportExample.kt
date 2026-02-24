/*
 * Example showing how to use the enhanced chart rendering detection 
 * for reliable PDF export timing
 */
package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.RenderingState
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first

/**
 * Enhanced PDF export example using the new rendering detection API.
 * This replaces the unreliable awaitFrame() workarounds.
 */
@Composable
fun EnhancedPdfExportExample() {
    val attacks12MonthsModelProducer = remember { CartesianChartModelProducer() }
    val attacks12WeeksModelProducer = remember { CartesianChartModelProducer() }
    val influencingFactorsModelProducer = remember { CartesianChartModelProducer() }
    val attacksAndMedicinesModelProducer = remember { CartesianChartModelProducer() }

    // Setup chart data...
    LaunchedEffect(Unit) {
        // Populate chart data
        attacks12MonthsModelProducer.runTransaction {
            columnSeries {
                series(x = listOf(1, 2, 3, 4), y = listOf(10, 20, 15, 25))
            }
        }
        
        attacks12WeeksModelProducer.runTransaction {
            columnSeries {
                series(x = listOf(1, 2, 3), y = listOf(5, 10, 8))
            }
        }
        
        influencingFactorsModelProducer.runTransaction {
            columnSeries {
                series(x = listOf(1, 2, 3, 4, 5), y = listOf(3, 7, 4, 9, 6))
            }
        }
        
        attacksAndMedicinesModelProducer.runTransaction {
            columnSeries {
                series(x = listOf(1, 2, 3, 4), y = listOf(12, 18, 14, 22))
            }
        }
    }

    // Enhanced PDF export with reliable chart readiness detection
    LaunchedEffect(Unit) {
        // Option 1: Wait for all charts to be rendered using renderingFlow
        combine(
            attacks12MonthsModelProducer.renderingFlow,
            attacks12WeeksModelProducer.renderingFlow,
            influencingFactorsModelProducer.renderingFlow,
            attacksAndMedicinesModelProducer.renderingFlow
        ) { chart1State, chart2State, chart3State, chart4State ->
            // Check if all charts have completed rendering
            listOf(chart1State, chart2State, chart3State, chart4State)
                .all { state -> state is RenderingState.Rendered }
        }.filter { allRendered -> allRendered }
         .first() // Wait until all charts are rendered

        println("All charts are now rendered and ready for PDF capture!")
        
        // Option 2: Wait for specific chart using the convenience method
        // attacks12MonthsModelProducer.awaitRendering(chartId)
        
        // Option 3: Check synchronously if chart is rendered
        // if (attacks12MonthsModelProducer.isRendered(chartId)) {
        //     // Safe to capture
        // }

        // Now perform PDF capture - no more awaitFrame() needed!
        capturePdf()
    }
}

/**
 * Alternative approach for single chart waiting.
 */
@Composable
fun SingleChartWaitExample() {
    val modelProducer = remember { CartesianChartModelProducer() }
    
    LaunchedEffect(Unit) {
        modelProducer.runTransaction {
            columnSeries {
                series(x = listOf(1, 2, 3), y = listOf(10, 15, 12))
            }
        }
        
        // Wait for this specific chart to finish rendering
        // Note: You would use the actual chart.id here
        modelProducer.awaitRendering("chart-id")
        
        println("Chart is ready for capture!")
        capturePdf()
    }
}

/**
 * Comparison: Old vs New approach
 */
@Composable
fun ComparisonExample() {
    val modelProducer = remember { CartesianChartModelProducer() }
    
    LaunchedEffect(Unit) {
        // OLD WAY (unreliable timing):
        // awaitFrame() // Frame 1: UI composition updates with models  
        // awaitFrame() // Frame 2: Charts complete rendering pipeline
        // awaitFrame() // Frame 3: Rendering stabilization
        // capturePdf() // Hope the timing worked...
        
        // NEW WAY (deterministic):
        modelProducer.runTransaction {
            columnSeries {
                series(x = listOf(1, 2, 3), y = listOf(5, 8, 6))
            }
        }
        
        // Wait for actual rendering completion, not arbitrary frame counts
        modelProducer.awaitRendering("chart-id")
        capturePdf() // Guaranteed to work!
    }
}

private suspend fun capturePdf() {
    println("Capturing PDF now...")
    // PDF capture implementation here
}