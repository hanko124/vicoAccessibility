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

package com.patrykandpatrick.vico.core.cartesian.data

import androidx.annotation.RestrictTo
import com.patrykandpatrick.vico.core.common.data.ExtraStore
import com.patrykandpatrick.vico.core.common.data.MutableExtraStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * Creates [CartesianChartModel]s and handles difference animations.
 *
 * This class manages the data flow from transactions to chart updates,
 * handling caching, animations, and receiver notifications.
 */
public class CartesianChartModelProducer {
  private var lastPartials = emptyList<CartesianLayerModel.Partial>()
  private var lastTransactionExtraStore = MutableExtraStore()
  private val modelCache = ModelCache()
  private val mutex = Mutex()
  private val receiverManager = UpdateReceiverManager()
  private val _modelFlow = MutableStateFlow<CartesianChartModel?>(null)

  /**
   * Flow that emits the current chart model when it changes.
   * Useful for detecting when charts are ready for rendering.
   */
  public val modelFlow: StateFlow<CartesianChartModel?> = _modelFlow.asStateFlow()

  /**
   * Updates all registered receivers with new data if it has changed.
   *
   * @param partials The new partial data
   * @param transactionExtraStore The extra data from the transaction
   */
  private suspend fun update(
    partials: List<CartesianLayerModel.Partial>,
    transactionExtraStore: MutableExtraStore,
  ) {
    coroutineScope {
      mutex.withLock {
        val immutablePartials = partials.toList()
        val dataChanged = hasDataChanged(immutablePartials, transactionExtraStore)

        if (dataChanged) {
          receiverManager.notifyAll(immutablePartials, transactionExtraStore)
          updateLastKnownData(immutablePartials, transactionExtraStore)
        }
      }
    }
  }

  /**
   * Checks if the data has changed since the last update.
   */
  private fun hasDataChanged(
    partials: List<CartesianLayerModel.Partial>,
    transactionExtraStore: MutableExtraStore,
  ): Boolean {
    return partials != lastPartials || transactionExtraStore != lastTransactionExtraStore
  }

  /**
   * Updates the last known data state.
   */
  private fun updateLastKnownData(
    partials: List<CartesianLayerModel.Partial>,
    transactionExtraStore: MutableExtraStore,
  ) {
    lastPartials = partials
    lastTransactionExtraStore = transactionExtraStore
  }

  /**
   * Gets or creates a chart model for the given partials and extra store.
   * Uses caching to avoid recreating models when partials haven't changed.
   */
  private fun getModel(
    partials: List<CartesianLayerModel.Partial>,
    extraStore: ExtraStore,
  ): CartesianChartModel? = modelCache.getOrCreate(partials, extraStore)

  /**
   * Transforms a chart animation frame.
   */
  private suspend fun transform(
    key: Any,
    fraction: Float,
    model: CartesianChartModel?,
    ranges: CartesianChartRanges,
  ) {
    receiverManager.transform(key, fraction, model, ranges) { getDispatcher() }
  }

  /** @suppress */
  @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
  public suspend fun registerForUpdates(
    key: Any,
    cancelAnimation: suspend () -> Unit,
    startAnimation: (transformModel: suspend (key: Any, fraction: Float) -> Unit) -> Unit,
    prepareForTransformation:
      (CartesianChartModel?, MutableExtraStore, CartesianChartRanges) -> Unit,
    transform: suspend (MutableExtraStore, Float) -> Unit,
    hostExtraStore: MutableExtraStore,
    updateRanges: (CartesianChartModel?) -> CartesianChartRanges,
    onUpdate: (CartesianChartModel?, CartesianChartRanges, ExtraStore) -> Unit,
  ) {
    withContext(getDispatcher()) {
      val receiver = UpdateReceiver(
        cancelAnimation = cancelAnimation,
        startAnimation = startAnimation,
        onUpdate = onUpdate,
        hostExtraStore = hostExtraStore,
        prepareForTransformation = prepareForTransformation,
        transform = transform,
        updateRanges = updateRanges,
      )
      mutex.withLock {
        receiverManager.register(key, receiver)
        receiver.handleUpdate(lastPartials, lastTransactionExtraStore)
      }
    }
  }

  /** @suppress */
  @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
  public fun isRegistered(key: Any): Boolean = receiverManager.isRegistered(key)

  /** @suppress */
  @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
  public fun unregisterFromUpdates(key: Any) {
    receiverManager.unregister(key)
  }

  /**
   * Checks if this producer has any meaningful data (i.e., transactions with actual data points).
   * This goes beyond just checking if transactions were run - it verifies the data contains
   * actual chart content, not just empty series.
   * @suppress
   */
  @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
  public fun hasData(): Boolean {
    if (lastPartials.isEmpty()) return false
    // Try to create a temporary model - if it fails due to empty data, we definitively have no meaningful data
    return try {
      val tempModel = modelCache.createModel(lastPartials, MutableExtraStore())
      tempModel != null
    } catch (_: IllegalArgumentException) {
      // Model creation failed due to validation (empty series) - no meaningful data
      false
    } catch (e: Exception) {
      // For other exceptions, assume there might be data but creation failed for other reasons
      android.util.Log.w("ChartReadiness", "Error creating model for data check", e)
      false
    }
  }

  /**
   * Checks if this producer has any registered charts.
   * @suppress
   */
  @RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
  public fun hasRegisteredCharts(): Boolean = receiverManager.hasReceivers()


  /**
   * (1) Creates a [Transaction], (2) invokes [block], and (3) runs a data update, returning once
   * the update is complete. Between steps 2 and 3, if there's already an update in progress, the
   * current coroutine is suspended until the ongoing update's completion.
   */
  public suspend fun runTransaction(block: Transaction.() -> Unit) {
    withContext(Dispatchers.Default) { Transaction().also(block).commit() }
  }

  /** Handles data updates. This is used via [runTransaction]. */
  public inner class Transaction internal constructor() {
    private val newPartials = mutableListOf<CartesianLayerModel.Partial>()
    private val newExtraStore = MutableExtraStore()

    /** Adds a [CartesianLayerModel.Partial]. */
    public fun add(partial: CartesianLayerModel.Partial) {
      newPartials.add(partial)
    }

    /**
     * Allows for adding auxiliary values, which can later be retrieved via
     * [CartesianChartModel.extraStore].
     */
    public fun extras(block: (MutableExtraStore) -> Unit) {
      block(newExtraStore)
    }

    internal suspend fun commit() {
      update(newPartials, newExtraStore)
    }
  }

  /**
   * Manages update receivers and their notifications.
   */
  private inner class UpdateReceiverManager {
    private val updateReceivers = ConcurrentHashMap<Any, UpdateReceiver>()

    suspend fun notifyAll(
      partials: List<CartesianLayerModel.Partial>,
      transactionExtraStore: MutableExtraStore,
    ) {
      coroutineScope {
        updateReceivers.values
          .map { launch { it.handleUpdate(partials, transactionExtraStore) } }
          .joinAll()
      }
    }

    suspend fun transform(
      key: Any,
      fraction: Float,
      model: CartesianChartModel?,
      ranges: CartesianChartRanges,
      getDispatcher: suspend () -> CoroutineDispatcher,
    ) {
      val receiver = updateReceivers[key] ?: return
      withContext(getDispatcher()) {
        with(receiver) {
          transform(hostExtraStore, fraction)
          currentCoroutineContext().ensureActive()
          onUpdate(model, ranges, hostExtraStore.copy())
        }
      }
    }

    fun register(key: Any, receiver: UpdateReceiver) {
      updateReceivers[key] = receiver
    }

    fun unregister(key: Any) {
      updateReceivers.remove(key)
    }

    fun isRegistered(key: Any): Boolean = updateReceivers.containsKey(key)

    fun hasReceivers(): Boolean = updateReceivers.isNotEmpty()

    fun getReceiverCount(): Int = updateReceivers.size
  }

  private inner class UpdateReceiver(
    val cancelAnimation: suspend () -> Unit,
    val startAnimation: (transformModel: suspend (key: Any, fraction: Float) -> Unit) -> Unit,
    val onUpdate: (CartesianChartModel?, CartesianChartRanges, ExtraStore) -> Unit,
    val hostExtraStore: MutableExtraStore,
    val prepareForTransformation:
      (CartesianChartModel?, MutableExtraStore, CartesianChartRanges) -> Unit,
    val transform: suspend (MutableExtraStore, Float) -> Unit,
    val updateRanges: (CartesianChartModel?) -> CartesianChartRanges,
  ) {
    suspend fun handleUpdate(
      partials: List<CartesianLayerModel.Partial>,
      transactionExtraStore: ExtraStore,
    ) {
      cancelAnimation()
      val model = getModel(partials, transactionExtraStore)

      // Emit model to flow for PDF capture timing
      _modelFlow.value = model

      val ranges = updateRanges(model)
      prepareForTransformation(model, hostExtraStore, ranges)
      startAnimation { key, fraction ->
        this@CartesianChartModelProducer.transform(
          key,
          fraction,
          model,
          ranges,
        )
      }
    }

  }

  private suspend fun getDispatcher(): CoroutineDispatcher {
    val context = currentCoroutineContext()
    return if (context[PreviewContextKey] != null) Dispatchers.Unconfined else Dispatchers.Default
  }
}

/**
 * Manages caching of chart models to avoid unnecessary recreations.
 */
private class ModelCache {
  private var cachedModel: CartesianChartModel? = null
  private var cachedModelPartialHashCode: Int? = null

  fun getOrCreate(
    partials: List<CartesianLayerModel.Partial>,
    extraStore: ExtraStore,
  ): CartesianChartModel? {
    val partialsHash = partials.hashCode()

    return if (partialsHash == cachedModelPartialHashCode) {
      cachedModel?.copy(extraStore)
    } else {
      createModel(partials, extraStore).also { model ->
        cachedModel = model
        cachedModelPartialHashCode = partialsHash
      }
    }
  }

  fun createModel(
    partials: List<CartesianLayerModel.Partial>,
    extraStore: ExtraStore,
  ): CartesianChartModel? {
    return if (partials.isNotEmpty()) {
      val models = partials.map { it.complete(extraStore) }
      CartesianChartModel(models, extraStore)
    } else {
      null
    }
  }
}


internal object PreviewContextKey : CoroutineContext.Key<PreviewContext>

/** @suppress */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
public object PreviewContext : AbstractCoroutineContextElement(PreviewContextKey)
