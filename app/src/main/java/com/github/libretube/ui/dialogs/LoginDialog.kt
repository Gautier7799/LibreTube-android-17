package com.github.libretube.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.setFragmentResult
import androidx.lifecycle.lifecycleScope
import com.github.libretube.BuildConfig
import com.github.libretube.R
import com.github.libretube.api.YouTubeSubscriptionImporter
import com.github.libretube.enums.ImportFormat
import com.github.libretube.helpers.ImportHelper
import com.github.libretube.constants.IntentData
import com.github.libretube.databinding.DialogLoginBinding
import com.github.libretube.extensions.toastFromMainDispatcher
import com.github.libretube.helpers.GoogleYouTubeAuth
import com.github.libretube.helpers.PreferenceHelper
import com.github.libretube.repo.UserDataRepositoryHelper
import com.github.libretube.ui.preferences.DataManagementSettings.Companion.INSTANCE_DIALOG_REQUEST_KEY
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginDialog : DialogFragment() {
    private var importAfterAuthorization = false

    private val subscriptionsFilePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val context = requireContext().applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            ImportHelper.importSubscriptions(context, uri, ImportFormat.YOUTUBECSV)
        }
    }

    private val googleAuthorizationLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode != Activity.RESULT_OK) {
            failGoogleAuth(getString(R.string.google_youtube_auth_failed, "Google authorization was cancelled"))
            return@registerForActivityResult
        }

        val data = activityResult.data
        if (data == null) {
            failGoogleAuth(getString(R.string.google_youtube_auth_failed, "Google returned no authorization data"))
            return@registerForActivityResult
        }

        runCatching {
            Identity.getAuthorizationClient(requireContext()).getAuthorizationResultFromIntent(data)
        }.onSuccess { result ->
            result.accessToken?.takeIf { it.isNotBlank() }?.let(::completeGoogleYouTubeAuthorization)
                ?: showGoogleMessage(getString(R.string.google_youtube_api_setup_needed))
        }.onFailure { exception ->
            failGoogleAuth(googleErrorMessage(exception))
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogLoginBinding.inflate(layoutInflater)

        binding.googleYoutubeLogin.setOnClickListener {
            requestGoogleYouTubeAccess()
        }

        binding.googleYoutubeImport.setOnClickListener {
            if (GoogleYouTubeAuth.isConnected()) {
                importGoogleSubscriptions()
            } else {
                requestGoogleYouTubeAccess(thenImport = true)
            }
        }

        binding.googleYoutubeImportFile.setOnClickListener {
            subscriptionsFilePicker.launch(arrayOf("text/*", "application/csv", "text/comma-separated-values"))
        }

        binding.googleYoutubeSignOut.isVisible = GoogleYouTubeAuth.channelTitle() != null
        binding.googleYoutubeSignOut.setOnClickListener {
            GoogleYouTubeAuth.clear()
            binding.googleYoutubeSignOut.isVisible = false
            showGoogleMessage(getString(R.string.google_youtube_disconnected))
        }

        lifecycleScope.launch {
            @Suppress("DEPRECATION")
            val oidcAuthUrl = runCatching {
                withContext(Dispatchers.IO) {
                    UserDataRepositoryHelper.userDataRepository.getOidcDeleteAccountUrl("${BuildConfig.APPLICATION_ID}://delete_callback")
                }
            }.getOrNull() ?: return@launch

            binding.oidcLogin.isVisible = true
            binding.oidcLogin.setOnClickListener {
                val intent = Intent().apply {
                    action = Intent.ACTION_VIEW
                    data = oidcAuthUrl.toUri()
                }
                activity?.startActivity(intent)
                dismiss()
            }
        }

        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.login)
            .setPositiveButton(R.string.login, null)
            .setNegativeButton(R.string.register, null)
            .setView(binding.root)
            .show()
            .apply {
                getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                    val email = binding.username.text?.toString()
                    val password = binding.password.text?.toString()

                    if (!email.isNullOrEmpty() && !password.isNullOrEmpty()) {
                        signIn(email, password)
                    } else {
                        Toast.makeText(context, R.string.empty, Toast.LENGTH_SHORT).show()
                    }
                }
                getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener {
                    val email = binding.username.text?.toString().orEmpty()
                    val password = binding.password.text?.toString().orEmpty()

                    if (isEmail(email)) {
                        showPrivacyAlertDialog(email, password)
                    } else if (email.isNotEmpty() && password.isNotEmpty()) {
                        signIn(email, password, true)
                    } else {
                        Toast.makeText(context, R.string.empty, Toast.LENGTH_SHORT).show()
                    }
                }
            }
    }

    private fun requestGoogleYouTubeAccess(thenImport: Boolean = false) {
        importAfterAuthorization = thenImport
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(GoogleYouTubeAuth.YOUTUBE_READ_ONLY_SCOPE)))
            .build()

        Identity.getAuthorizationClient(requireContext())
            .authorize(request)
            .addOnSuccessListener { authorizationResult ->
                if (authorizationResult.hasResolution()) {
                    val pendingIntent = authorizationResult.pendingIntent
                    if (pendingIntent == null) {
                        showGoogleMessage(getString(R.string.google_youtube_api_setup_needed))
                        return@addOnSuccessListener
                    }
                    try {
                        googleAuthorizationLauncher.launch(
                            IntentSenderRequest.Builder(pendingIntent).build()
                        )
                    } catch (exception: Exception) {
                        showGoogleMessage(getString(R.string.google_youtube_auth_failed, exception.message.orEmpty()))
                    }
                } else {
                    authorizationResult.accessToken?.takeIf { it.isNotBlank() }?.let(::completeGoogleYouTubeAuthorization)
                        ?: showGoogleMessage(getString(R.string.google_youtube_api_setup_needed))
                }
            }
            .addOnFailureListener { exception ->
                failGoogleAuth(googleErrorMessage(exception))
            }
    }

    private fun completeGoogleYouTubeAuthorization(token: String) {
        GoogleYouTubeAuth.setAccessToken(token)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { GoogleYouTubeAuth.fetchMyChannelTitle(token) }
            }
            result.onSuccess(GoogleYouTubeAuth::setChannelTitle)
            val message = result.fold(
                onSuccess = { channelTitle ->
                    if (channelTitle != null) {
                        getString(R.string.google_youtube_connected, channelTitle)
                    } else {
                        getString(R.string.google_youtube_connected_no_channel)
                    }
                },
                onFailure = { exception ->
                    getString(R.string.google_youtube_auth_failed, exception.message.orEmpty())
                }
            )
            showGoogleMessage(message)

            if (importAfterAuthorization) {
                importAfterAuthorization = false
                importGoogleSubscriptions()
            }
        }
    }

    /**
     * Copies the YouTube subscriptions of the connected account into the active subscription
     * store. Existing channels are kept, so running this twice is harmless.
     */
    private fun importGoogleSubscriptions() {
        val token = GoogleYouTubeAuth.getAccessToken()
        if (token == null) {
            requestGoogleYouTubeAccess(thenImport = true)
            return
        }

        val progress = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.google_youtube_import_title)
            .setMessage(R.string.google_youtube_import_running)
            .setCancelable(false)
            .create()
        progress.show()

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { YouTubeSubscriptionImporter.import(token) }
            }
            progress.dismiss()
            if (!isAdded) return@launch

            result.fold(
                onSuccess = { imported ->
                    showGoogleMessage(
                        getString(
                            R.string.google_youtube_import_done,
                            imported.imported,
                            imported.skipped,
                            imported.failed
                        )
                    )
                },
                onFailure = { exception ->
                    showGoogleMessage(
                        getString(R.string.google_youtube_import_failed, exception.message.orEmpty())
                    )
                }
            )
        }
    }

    /** Maps the Google Play services error codes to something the user can act on. */
    private fun googleErrorMessage(exception: Throwable): String {
        val apiException = exception as? ApiException
        return when (apiException?.statusCode) {
            10 -> getString(R.string.google_youtube_developer_error)
            12500 -> getString(R.string.google_youtube_sign_in_failed)
            12501 -> getString(R.string.google_youtube_cancelled)
            7 -> getString(R.string.google_youtube_network_error)
            else -> getString(
                R.string.google_youtube_auth_failed,
                apiException?.statusMessage ?: exception.message.orEmpty()
            )
        }
    }

    /** Aborts the pending Google request, including a queued import. */
    private fun failGoogleAuth(message: String) {
        importAfterAuthorization = false
        showGoogleMessage(message)
    }

    private fun showGoogleMessage(message: String) {
        context?.let { Toast.makeText(it, message, Toast.LENGTH_LONG).show() }
    }

    private fun signIn(username: String, password: String, createNewAccount: Boolean = false) {
        lifecycleScope.launch(Dispatchers.IO) {
            @Suppress("DEPRECATION") val token = try {
                if (createNewAccount) {
                    UserDataRepositoryHelper.userDataRepository.register(username, password)
                } else {
                    UserDataRepositoryHelper.userDataRepository.login(username, password)
                }
            } catch (e: Exception) {
                context?.toastFromMainDispatcher(e.message.orEmpty())
                return@launch
            }

            context?.toastFromMainDispatcher(
                if (createNewAccount) R.string.registered else R.string.loggedIn
            )

            PreferenceHelper.setToken(token)
            PreferenceHelper.setUsername(username)

            withContext(Dispatchers.Main) {
                setFragmentResult(
                    INSTANCE_DIALOG_REQUEST_KEY,
                    bundleOf(IntentData.loginTask to true)
                )
            }
            dialog?.dismiss()
        }
    }

    private fun showPrivacyAlertDialog(email: String, password: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.privacy_alert)
            .setMessage(R.string.username_email)
            .setNegativeButton(R.string.proceed) { _, _ ->
                signIn(email, password, true)
            }
            .setPositiveButton(R.string.cancel, null)
            .show()
    }

    private fun isEmail(text: String): Boolean {
        return Patterns.EMAIL_ADDRESS.toRegex().matches(text)
    }
}
