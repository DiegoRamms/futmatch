package com.devapplab.service.payment

import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.minutes

/**
 * Hours before kick-off in which payments are captured immediately and a player who leaves
 * keeps their confirmed payment charged.
 *
 * Comes from the Firebase Remote Config **server** template (parameter [PARAMETER_KEY]) so it
 * can be changed from the Firebase console without a redeploy. Reads are never blocked: [hours]
 * returns the cached value and, once it is older than [refreshIntervalMs], refreshes it in the
 * background. When the parameter is missing it uses [fallbackHours]
 * (`MATCH_PAYMENT_CAPTURE_WINDOW_HOURS`, default 6); when it is invalid or Firebase can't be
 * reached it keeps the last value it had.
 */
class CaptureWindowProvider(
    private val fallbackHours: Long,
    private val refreshIntervalMs: Long = 5.minutes.inWholeMilliseconds,
    private val clock: () -> Long = System::currentTimeMillis,
    private val scope: CoroutineScope? = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    private val fetchRemoteValue: suspend () -> String? = ::fetchFromFirebase,
) {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val refreshing = AtomicBoolean(false)

    @Volatile
    private var current: Long = fallbackHours

    @Volatile
    private var fetchedAt: Long? = null

    init {
        hours() // start the first fetch right away
    }

    fun hours(): Long {
        val last = fetchedAt
        if (scope != null && (last == null || clock() - last >= refreshIntervalMs) && refreshing.compareAndSet(false, true)) {
            scope.launch {
                try {
                    refresh()
                } finally {
                    refreshing.set(false)
                }
            }
        }
        return current
    }

    suspend fun refresh(): Long {
        val raw = try {
            fetchRemoteValue()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logger.warn("Could not read Remote Config '{}': {}", PARAMETER_KEY, e.message)
            fetchedAt = clock()
            return current
        }
        fetchedAt = clock()

        val next = when {
            raw.isNullOrBlank() -> fallbackHours
            else -> raw.trim().toLongOrNull()?.takeIf { it > 0 } ?: run {
                logger.warn("Invalid Remote Config '{}'='{}'", PARAMETER_KEY, raw)
                current
            }
        }
        if (next != current) logger.info("Payment capture window changed: {}h -> {}h", current, next)
        current = next
        return next
    }

    companion object {
        const val PARAMETER_KEY = "match_payment_capture_window_hours"
        private const val FETCH_TIMEOUT_SECONDS = 10L

        private suspend fun fetchFromFirebase(): String? = withContext(Dispatchers.IO) {
            if (FirebaseApp.getApps().isEmpty()) return@withContext null
            FirebaseRemoteConfig.getInstance()
                .getServerTemplateAsync()
                .get(FETCH_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .evaluate()
                .getString(PARAMETER_KEY)
        }
    }
}
