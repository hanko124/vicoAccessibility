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

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun JetpackComposeImageFromChartTest(modifier: Modifier = Modifier) {
  val coroutineScope = rememberCoroutineScope()
  val graphicsLayer = rememberGraphicsLayer()
  var capturedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

  Column(modifier) {
    Box(
      Modifier.drawWithContent {
        graphicsLayer.record {
          this@drawWithContent.drawContent()
        }
        drawLayer(graphicsLayer)
      }
    ) {
      JetpackComposeAITestScores()
    }

    Spacer(Modifier.height(8.dp))

    Button(
      onClick = {
        coroutineScope.launch {
          capturedBitmap = graphicsLayer.toImageBitmap()
        }
      }
    ) {
      Text("Capture Chart")
    }

    capturedBitmap?.let { bitmap ->
      Spacer(Modifier.height(8.dp))
      Image(
        bitmap = bitmap,
        contentDescription = "Captured chart image",
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}
