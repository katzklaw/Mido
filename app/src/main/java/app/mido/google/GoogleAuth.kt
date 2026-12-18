package app.mido.google

import android.app.PendingIntent
import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/** Asks Google for permission to use your Google Tasks, and hands back a short-lived access token. */
object GoogleAuth {
    private const val TASKS_SCOPE = "https://www.googleapis.com/auth/tasks"

    sealed interface Result {
        data class Token(val value: String) : Result
        /** The person must approve (or re-approve) access; launch [pendingIntent]. */
        data class NeedsConsent(val pendingIntent: PendingIntent) : Result
    }

    private fun request() = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(TASKS_SCOPE)))
        .build()

    suspend fun authorize(context: Context): Result = suspendCoroutine { cont ->
        Identity.getAuthorizationClient(context).authorize(request())
            .addOnSuccessListener { r ->
                val token = r.accessToken
                val pending = r.pendingIntent
                when {
                    r.hasResolution() && pending != null -> cont.resume(Result.NeedsConsent(pending))
                    token != null -> cont.resume(Result.Token(token))
                    else -> cont.resumeWithException(IllegalStateException("Google returned no access token"))
                }
            }
            .addOnFailureListener { cont.resumeWithException(it) }
    }
}
