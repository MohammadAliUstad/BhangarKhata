package com.bhangarkhata.app.account

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume

/** Firebase Auth: SMS code to a mobile number, or a Google account through Credential Manager. */
class AndroidAuthGateway(private val context: Context) : AuthGateway {

    override val available: Boolean = FirebaseApp.getApps(context).isNotEmpty()

    private val auth: FirebaseAuth? = if (available) FirebaseAuth.getInstance() else null

    private val current = MutableStateFlow(auth?.currentUser?.toAuthUser())
    override val user: StateFlow<AuthUser?> = current.asStateFlow()

    private var verificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var lastNumber: String? = null

    init {
        auth?.addAuthStateListener { current.value = it.currentUser?.toAuthUser() }
    }

    override suspend fun sendPhoneCode(phone: String): PhoneCodeResult {
        val auth = auth ?: return PhoneCodeResult.Failed(AuthProblem.NOT_SET_UP)
        val number = normalizeIndianPhone(phone) ?: return PhoneCodeResult.Failed(AuthProblem.BAD_NUMBER)
        val activity = CurrentActivity.get() ?: return PhoneCodeResult.Failed(AuthProblem.OTHER)
        return suspendCancellableCoroutine { cont ->
            val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    // The SMS was read or the number verified instantly. If the code screen is
                    // already showing, signing in here moves the app on by itself.
                    auth.signInWithCredential(credential).addOnCompleteListener { task ->
                        if (cont.isActive) {
                            cont.resume(
                                if (task.isSuccessful) PhoneCodeResult.SignedIn
                                else PhoneCodeResult.Failed(problemOf(task.exception, sendingCode = false))
                            )
                        }
                    }
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    if (cont.isActive) cont.resume(PhoneCodeResult.Failed(problemOf(e, sendingCode = true)))
                }

                override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                    verificationId = id
                    resendToken = token
                    if (cont.isActive) cont.resume(PhoneCodeResult.CodeSent)
                }
            }
            val options = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(number)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
            // Asking again for the same number resends instead of starting over.
            if (number == lastNumber) resendToken?.let(options::setForceResendingToken)
            lastNumber = number
            PhoneAuthProvider.verifyPhoneNumber(options.build())
        }
    }

    override suspend fun verifyPhoneCode(code: String): Result<AuthUser> = runAuth(sendingCode = false) {
        val auth = requireAuth()
        val id = verificationId ?: throw AuthException(AuthProblem.BAD_CODE)
        val credential = PhoneAuthProvider.getCredential(id, code.filter { it.isDigit() })
        auth.signInWithCredential(credential).await().user!!.toAuthUser()
    }

    override suspend fun signInWithGoogle(): Result<AuthUser> = runAuth(sendingCode = false) {
        val auth = requireAuth()
        val activity = CurrentActivity.get() ?: throw AuthException(AuthProblem.OTHER)
        // Made by the google-services plugin once Google sign-in is on in the Firebase console.
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) throw AuthException(AuthProblem.NOT_SET_UP)
        val option = GetSignInWithGoogleOption.Builder(context.getString(resId)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw AuthException(AuthProblem.OTHER)
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await().user!!.toAuthUser()
    }

    override fun signOut() {
        auth?.signOut()
        verificationId = null
        resendToken = null
        lastNumber = null
    }

    private fun requireAuth(): FirebaseAuth = auth ?: throw AuthException(AuthProblem.NOT_SET_UP)

    private suspend fun runAuth(sendingCode: Boolean, block: suspend () -> AuthUser): Result<AuthUser> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(if (e is AuthException) e else AuthException(problemOf(e, sendingCode), e))
    }

    private fun problemOf(e: Throwable?, sendingCode: Boolean): AuthProblem = when (e) {
        is AuthException -> e.problem
        is GetCredentialCancellationException -> AuthProblem.CANCELLED
        is GetCredentialException -> AuthProblem.OTHER
        is FirebaseTooManyRequestsException -> AuthProblem.TOO_MANY_TRIES
        is FirebaseNetworkException -> AuthProblem.OFFLINE
        is FirebaseAuthInvalidCredentialsException -> if (sendingCode) AuthProblem.BAD_NUMBER else AuthProblem.BAD_CODE
        // The sign-in method isn't switched on in the Firebase console.
        is FirebaseAuthException -> if (e.errorCode == "ERROR_OPERATION_NOT_ALLOWED") AuthProblem.NOT_SET_UP else AuthProblem.OTHER
        else -> AuthProblem.OTHER
    }

    private fun FirebaseUser.toAuthUser() = AuthUser(
        uid = uid,
        name = displayName,
        phone = phoneNumber?.takeIf { it.isNotBlank() },
        email = email?.takeIf { it.isNotBlank() }
    )
}
