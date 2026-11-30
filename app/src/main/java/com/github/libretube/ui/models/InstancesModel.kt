package com.github.libretube.ui.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.libretube.api.PipedInstanceDirectory
import com.github.libretube.api.RetrofitInstance
import com.github.libretube.api.obj.PipedInstance
import com.github.libretube.db.DatabaseHolder.Database
import com.github.libretube.db.obj.CustomInstance
import com.github.libretube.util.InstanceListMerger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.MalformedURLException

class InstancesModel : ViewModel() {
    val customInstances = Database.customInstanceDao().getAllFlow()
        .flowOn(Dispatchers.IO)

    /** Public instances from the last successful download, or the cached copy of it. */
    private val publicInstances = MutableStateFlow(PipedInstanceDirectory.cached())

    val instances = combine(customInstances, publicInstances) { custom, public ->
        InstanceListMerger.merge(
            custom = custom.map { PipedInstance(it.name, it.apiUrl) },
            bundled = PipedInstanceDirectory.bundled,
            fetched = public,
            selectedApiUrl = RetrofitInstance.pipedAuthUrl
        )
    }

    init {
        refreshInstances()
    }

    /** Reloads the public instance list in the background; failures keep the cached entries. */
    fun refreshInstances() = viewModelScope.launch(Dispatchers.IO) {
        val refreshed = PipedInstanceDirectory.refresh()
        if (refreshed.isNotEmpty()) publicInstances.value = refreshed
    }

    fun addCustomInstance(
        apiUrlInput: String,
        instanceNameInput: String?,
        frontendUrlInput: String?
    ) {
        if (apiUrlInput.isEmpty()) throw IllegalArgumentException()

        val apiUrl = apiUrlInput.toHttpUrlOrNull() ?: throw MalformedURLException()
        val frontendUrl = if (!frontendUrlInput.isNullOrBlank()) {
            frontendUrlInput.toHttpUrlOrNull() ?: throw MalformedURLException()
        } else {
            null
        }

        viewModelScope.launch(Dispatchers.IO) {
            val instanceName = instanceNameInput ?: apiUrl.host

            Database.customInstanceDao()
                .insert(
                    CustomInstance(
                        instanceName,
                        apiUrl.toString(),
                        frontendUrl?.toString().orEmpty()
                    )
                )
        }
    }

    fun deleteCustomInstance(customInstance: CustomInstance) =
        viewModelScope.launch(Dispatchers.IO) {
            Database.customInstanceDao().deleteCustomInstance(customInstance)
        }
}
