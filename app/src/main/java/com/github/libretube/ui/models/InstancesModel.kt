package com.github.libretube.ui.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.libretube.api.RetrofitInstance
import com.github.libretube.api.obj.PipedInstance
import com.github.libretube.db.DatabaseHolder.Database
import com.github.libretube.db.obj.CustomInstance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.MalformedURLException

class InstancesModel : ViewModel() {
    val customInstances = Database.customInstanceDao().getAllFlow()
        .flowOn(Dispatchers.IO)

    /*
     * Keep the instance chooser useful even when the legacy official endpoint is
     * unavailable. These are public endpoints listed by TeamPiped and currently
     * observed responding to the Piped streams API. Their authentication support
     * is not guaranteed; users must select the server where their account exists.
     */
    private val knownPublicInstances = listOf(
        PipedInstance(
            name = "ducks.party",
            apiUrl = "https://pipedapi.ducks.party",
            locations = "🇳🇱"
        ),
        PipedInstance(
            name = "private.coffee",
            apiUrl = "https://api.piped.private.coffee",
            locations = "🇦🇹"
        )
    )

    val instances = customInstances.map { custom ->
        val instances = (knownPublicInstances + custom.map {
            PipedInstance(it.name, it.apiUrl)
        }).distinctBy { it.apiUrl }.toMutableList()

        // Keep the currently selected endpoint visible even when it is not in
        // the public candidates or a user-defined instance.
        val selectedApiUrl = RetrofitInstance.pipedAuthUrl
        if (instances.none { it.apiUrl == selectedApiUrl }) {
            val origin = selectedApiUrl.toHttpUrl().host
            instances.add(
                PipedInstance(
                    name = origin,
                    apiUrl = selectedApiUrl,
                    isCurrentlyDown = true
                )
            )
        }
        instances.sortBy { it.name }
        instances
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
