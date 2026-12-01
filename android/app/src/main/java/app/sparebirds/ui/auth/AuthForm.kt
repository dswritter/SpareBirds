package app.sparebirds.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparebirds.core.Fmt
import app.sparebirds.design.SpareBirdsColors as C
import app.sparebirds.ui.components.CheckCard
import app.sparebirds.ui.components.FieldLabel
import app.sparebirds.ui.components.GoogleButton
import app.sparebirds.ui.components.LinkText
import app.sparebirds.ui.components.OrDivider
import app.sparebirds.ui.components.PhoneInput
import app.sparebirds.ui.components.SlotButton
import app.sparebirds.ui.components.SlotTextField
import kotlinx.coroutines.launch

interface AuthActions {
    fun setPhone(v: String)
    fun setName(v: String)
    fun setBusiness(v: Boolean)
    fun setBusinessName(v: String)
    fun setCode(v: String)
    fun sendOtp()
    fun verify()
    fun changeNumber()
    fun googleStarted()
    fun onGoogle(result: GoogleResult)
}

fun AuthViewModel.actions(): AuthActions = object : AuthActions {
    override fun setPhone(v: String) = this@actions.setPhone(v)
    override fun setName(v: String) = this@actions.setName(v)
    override fun setBusiness(v: Boolean) = this@actions.setBusiness(v)
    override fun setBusinessName(v: String) = this@actions.setBusinessName(v)
    override fun setCode(v: String) = this@actions.setCode(v)
    override fun sendOtp() = this@actions.sendOtp()
    override fun verify() = this@actions.verify()
    override fun changeNumber() = this@actions.changeNumber()
    override fun googleStarted() = this@actions.googleStarted()
    override fun onGoogle(result: GoogleResult) = this@actions.onGoogle(result)
}

object NoAuthActions : AuthActions {
    override fun setPhone(v: String) = Unit
    override fun setName(v: String) = Unit
    override fun setBusiness(v: Boolean) = Unit
    override fun setBusinessName(v: String) = Unit
    override fun setCode(v: String) = Unit
    override fun sendOtp() = Unit
    override fun verify() = Unit
    override fun changeNumber() = Unit
    override fun googleStarted() = Unit
    override fun onGoogle(result: GoogleResult) = Unit
}

/**
 * Phone OTP first, "I'm a business" reveals the business name, Google as the alternative.
 * Shared by the sign-up screen and the sign-in gate sheet ([inSheet] reorders it like the mockup).
 */
@Composable
fun AuthForm(state: AuthUiState, actions: AuthActions, modifier: Modifier = Modifier, inSheet: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val google = {
        actions.googleStarted()
        scope.launch { actions.onGoogle(GoogleIdTokens.request(context)) }
        Unit
    }
    Column(modifier.fillMaxWidth()) {
        if (state.codeStep) {
            Text("Enter the 6-digit code", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sent to +91 ${Fmt.phoneDisplay(state.phone)}", color = C.ink2, fontSize = 14.sp, modifier = Modifier.weight(1f))
                LinkText("Change", actions::changeNumber)
            }
            Spacer(Modifier.height(8.dp))
            SlotTextField(state.code, actions::setCode, label = "Code", placeholder = "••••••", keyboardType = KeyboardType.NumberPassword)
            SlotButton(
                "Verify and continue", actions::verify, Modifier.fillMaxWidth().padding(top = 14.dp),
                enabled = state.canVerify, loading = state.busy,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                if (state.resendIn > 0) Text("Resend code in ${state.resendIn}s", color = C.ink3, fontSize = 14.sp, modifier = Modifier.padding(top = 14.dp))
                else LinkText("Resend code", actions::sendOtp)
            }
        } else {
            if (!inSheet) FieldLabel("Mobile number")
            PhoneInput(state.phone, actions::setPhone)
            if (inSheet) {
                SlotButton("Send OTP", actions::sendOtp, Modifier.fillMaxWidth().padding(top = 12.dp), enabled = state.canSend, loading = state.busy)
                GoogleButton(google, Modifier.padding(top = 10.dp), loading = state.googleBusy)
                Spacer(Modifier.height(12.dp))
                CheckCard(state.isBusiness, "I'm a business", "Only posting slots, never applying", actions::setBusiness, compact = true)
                BusinessOrName(state, actions)
            } else {
                Spacer(Modifier.height(10.dp))
                CheckCard(state.isBusiness, "I'm a business", "I'll only post slots and won't apply to any.", actions::setBusiness)
                BusinessOrName(state, actions)
                SlotButton("Send OTP", actions::sendOtp, Modifier.fillMaxWidth().padding(top = 14.dp), enabled = state.canSend, loading = state.busy)
                OrDivider(Modifier.padding(vertical = 12.dp))
                GoogleButton(google, loading = state.googleBusy)
            }
        }
        state.error?.let {
            Text(it, color = C.bad, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
private fun BusinessOrName(state: AuthUiState, actions: AuthActions) {
    AnimatedVisibility(state.isBusiness) {
        SlotTextField(state.businessName, actions::setBusinessName, Modifier.padding(top = 12.dp), label = "Business name", placeholder = "e.g. Brew & Bun Café")
    }
    AnimatedVisibility(!state.isBusiness) {
        SlotTextField(state.name, actions::setName, Modifier.padding(top = 12.dp), label = "Your name (if you're new)", placeholder = "How posters will see you")
    }
}
