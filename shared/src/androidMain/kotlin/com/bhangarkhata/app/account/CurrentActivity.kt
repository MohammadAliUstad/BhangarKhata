package com.bhangarkhata.app.account

import android.app.Activity
import java.lang.ref.WeakReference

/**
 * The activity on screen. Phone verification and the Google account picker both need one;
 * MainActivity sets it when created and clears it when destroyed.
 */
object CurrentActivity {
    private var ref: WeakReference<Activity>? = null

    fun set(activity: Activity) {
        ref = WeakReference(activity)
    }

    fun clear(activity: Activity) {
        if (ref?.get() === activity) ref = null
    }

    fun get(): Activity? = ref?.get()?.takeUnless { it.isFinishing || it.isDestroyed }
}
