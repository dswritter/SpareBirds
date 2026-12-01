package app.sparebirds.ui.common

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/** App-wide snackbar bus, so a result can be shown after the screen that asked is gone. */
@Singleton
class UserMessages @Inject constructor() {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val messages: SharedFlow<String> = _messages
    fun show(text: String) { _messages.tryEmit(text) }
}
