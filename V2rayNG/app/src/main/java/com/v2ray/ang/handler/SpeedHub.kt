package com.v2ray.ang.handler

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * PattNG: the speed of the running core, as the main screen shows it.
 *
 * The core's traffic is read in the service process, see [NotificationManager], which sends each reading to the screen
 * with [MSG_SPEED_UPDATE]; [MainRepository] hands it to [push], and the screen draws [samples]. The service only reads
 * the traffic while "Enable speed display" is on in the settings, so with it off there are no samples.
 */
object SpeedHub {
    /** The message id of a speed reading; its content is the upload and the download speed in bytes a second, "up,down". */
    const val MSG_SPEED_UPDATE = 90

    /** How many readings are kept: one every three seconds, so a minute and a half. */
    private const val MAX_SAMPLES = 30

    data class Sample(val up: Long, val down: Long)

    private val _samples = MutableStateFlow<List<Sample>>(emptyList())
    val samples: StateFlow<List<Sample>> = _samples.asStateFlow()

    /** Takes in the content of a [MSG_SPEED_UPDATE] message; a malformed one is ignored. */
    fun push(content: String?) {
        val parts = content?.split(',') ?: return
        if (parts.size != 2) return
        val up = parts[0].trim().toLongOrNull() ?: return
        val down = parts[1].trim().toLongOrNull() ?: return
        _samples.update { (it + Sample(up.coerceAtLeast(0L), down.coerceAtLeast(0L))).takeLast(MAX_SAMPLES) }
    }

    fun clear() {
        _samples.value = emptyList()
    }
}
