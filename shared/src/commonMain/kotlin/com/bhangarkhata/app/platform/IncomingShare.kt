package com.bhangarkhata.app.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Something forwarded to the app from WhatsApp or the gallery: a rate message or a rate card photo. */
class SharedIntake(
    val text: String?,
    /** A JPEG, already scaled down. */
    val image: ByteArray?
)

/** Where the activity leaves what was shared to the app, until the rate card reader takes it. */
object IncomingShare {
    private val pending = MutableStateFlow<SharedIntake?>(null)
    val intake: StateFlow<SharedIntake?> = pending.asStateFlow()

    fun offer(intake: SharedIntake) {
        pending.value = intake
    }

    /** Hands over what was shared, once. */
    fun take(): SharedIntake? = pending.value.also { pending.value = null }
}

/** Big enough for Munim to read small print on a rate card, small enough to send on a weak signal. */
const val RATE_CARD_PHOTO_SIDE = 1600
