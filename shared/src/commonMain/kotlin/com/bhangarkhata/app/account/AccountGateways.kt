package com.bhangarkhata.app.account

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Whoever is signed in on this phone. A phone sign-in has [phone]; a Google one has [email]. */
data class AuthUser(
    val uid: String,
    val name: String?,
    val phone: String?,
    val email: String?
) {
    /** How to show this person: their name, else their number or email. */
    val label: String get() = name?.takeIf { it.isNotBlank() } ?: phone ?: email ?: uid.take(6)
}

sealed interface PhoneCodeResult {
    /** The SMS went out; the person types the code into [AuthGateway.verifyPhoneCode]. */
    data object CodeSent : PhoneCodeResult

    /** The phone verified the number by itself (read the SMS, or instant verification). */
    data object SignedIn : PhoneCodeResult

    data class Failed(val reason: AuthProblem) : PhoneCodeResult
}

enum class AuthProblem { BAD_NUMBER, BAD_CODE, TOO_MANY_TRIES, OFFLINE, CANCELLED, NOT_SET_UP, OTHER }

class AuthException(val problem: AuthProblem, cause: Throwable? = null) : Exception(problem.name, cause)

/** Sign-in: an SMS code to a mobile number, or a Google account. */
interface AuthGateway {
    /** False when this build has no Firebase set up (no google-services.json). */
    val available: Boolean
    val user: StateFlow<AuthUser?>

    /** [phone] in any Indian form; "+91" is added to a 10-digit number. */
    suspend fun sendPhoneCode(phone: String): PhoneCodeResult

    suspend fun verifyPhoneCode(code: String): Result<AuthUser>

    suspend fun signInWithGoogle(): Result<AuthUser>

    fun signOut()
}

/** A family's business: who is in it, and who may join. */
data class Business(
    val id: String,
    val name: String,
    val ownerUid: String,
    val members: List<String>,
    /** Uid to how they're shown. */
    val memberLabels: Map<String, String>,
    /** "+919800000000" numbers allowed to join. */
    val phones: List<String>,
    /** Lower-case emails allowed to join. */
    val emails: List<String>,
    /** False when this copy came from the phone's cache rather than the server. */
    val confirmed: Boolean = true
)

/** One row of one table, as it goes to the shared khata. Null [values] means it was deleted. */
data class CloudRow(
    val table: String,
    val id: String,
    val values: Map<String, Any?>?
)

/** A row that changed in the shared khata, with the server time it changed at. */
data class CloudChange(
    val table: String,
    val id: String,
    val values: Map<String, Any?>?,
    val atMillis: Long
)

/** One delivery of changes. [fromServer] is false when Firestore answered from the phone's cache. */
data class ChangeBatch(val changes: List<CloudChange>, val fromServer: Boolean)

/** The family's shared khata in Firestore. */
interface CloudGateway {
    /** Businesses this person belongs to, or has been invited to by phone or email. */
    suspend fun findBusinesses(user: AuthUser): List<Business>

    suspend fun createBusiness(name: String, owner: AuthUser): Business

    /** Adds [user] to a business they were invited to. */
    suspend fun join(businessId: String, user: AuthUser)

    /** The business as it changes; null once this person can no longer see it (removed by the owner). */
    fun observeBusiness(businessId: String): Flow<Business?>

    /** Owner only: who may join. */
    suspend fun setInvites(businessId: String, phones: List<String>, emails: List<String>)

    /** Owner only. */
    suspend fun removeMember(businessId: String, uid: String)

    /**
     * Queues the rows for upload and returns at once: Firestore keeps them on the phone and sends
     * them when there's signal.
     */
    fun push(businessId: String, rows: List<CloudRow>)

    /**
     * Every change at or after [sinceMillis] (0 for everything), as it happens. The first batch
     * always comes, even when empty, so a new phone knows when it has caught up.
     */
    fun observeChanges(businessId: String, sinceMillis: Long): Flow<ChangeBatch>
}

/** "98xxxxxxxx", "098xxxxxxxx", "+91 98xxx xxxxx" all become "+9198xxxxxxxx"; null if it isn't a mobile number. */
fun normalizeIndianPhone(input: String): String? {
    val digits = input.filter { it.isDigit() }
    return when {
        input.trim().startsWith("+") && digits.length in 11..15 -> "+$digits"
        digits.length == 10 -> "+91$digits"
        digits.length == 11 && digits.startsWith("0") -> "+91${digits.drop(1)}"
        digits.length == 12 && digits.startsWith("91") -> "+$digits"
        else -> null
    }
}
