package com.sky22333.skyadb.vehicle.library

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class VehicleLibraryRepository(
    private val loader: VehicleLibraryLoader,
    val localStore: VehicleLibraryLocalStore,
) {
    private val loadMutex = Mutex()
    private val catalogState = MutableStateFlow(VehicleLibraryLoadResult())
    private var loaded = false

    val catalog = catalogState.asStateFlow()
    val localState: Flow<VehicleLibraryLocalState> = localStore.state

    suspend fun loadIfNeeded(): VehicleLibraryLoadResult = loadMutex.withLock {
        if (!loaded) {
            val result = withContext(Dispatchers.IO) { loader.load() }
            catalogState.value = result
            loaded = true
        }
        catalogState.value
    }

    suspend fun reload(): VehicleLibraryLoadResult = loadMutex.withLock {
        val result = withContext(Dispatchers.IO) { loader.load() }
        catalogState.value = result
        loaded = true
        result
    }

    companion object {
        fun fromContext(
            context: Context,
            store: VehicleLibraryLocalStore,
        ): VehicleLibraryRepository {
            val source = AndroidAssetTextSource(context.applicationContext.assets)
            return VehicleLibraryRepository(VehicleLibraryLoader(source), store)
        }
    }
}
