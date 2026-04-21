package com.psacebu.rtsnotify.telecom

import android.telecom.Call

fun callStateLabel(state: Int): String {
    return when (state) {
        Call.STATE_NEW -> "Preparing Call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling"
        Call.STATE_RINGING -> "Incoming Call"
        Call.STATE_ACTIVE -> "Call in Progress"
        Call.STATE_HOLDING -> "On Hold"
        Call.STATE_DISCONNECTING -> "Ending Call"
        Call.STATE_DISCONNECTED -> "Call Ended"
        else -> "Call"
    }
}
