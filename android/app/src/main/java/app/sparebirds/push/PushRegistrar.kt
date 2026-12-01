package app.sparebirds.push

import javax.inject.Inject

/**
 * Push notifications (FCM) are out of scope for now. AuthRepository calls these on
 * sign-in / sign-out; an FCM implementation would fetch the token and store it for the
 * (future) push-sender Edge Function. Needs a `device_tokens` table in the contract first.
 */
interface PushRegistrar {
    suspend fun onSignedIn(userId: String)
    suspend fun onSignedOut()
}

class NoopPushRegistrar @Inject constructor() : PushRegistrar {
    override suspend fun onSignedIn(userId: String) = Unit
    override suspend fun onSignedOut() = Unit
}
