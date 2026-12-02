import com.devapplab.service.payment.CaptureWindowProvider
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class CaptureWindowProviderTest {
    private fun provider(vararg responses: () -> String?): CaptureWindowProvider {
        val queue = ArrayDeque(responses.toList())
        return CaptureWindowProvider(fallbackHours = 6, scope = null) { queue.removeFirst().invoke() }
    }

    @Test
    fun `uses the fallback until a remote value is read`() {
        assertEquals(6, provider().hours())
    }

    @Test
    fun `remote value wins`() = runBlocking {
        val p = provider({ " 24 " })
        assertEquals(24, p.refresh())
        assertEquals(24, p.hours())
    }

    @Test
    fun `missing parameter goes back to the fallback`() = runBlocking {
        val p = provider({ "24" }, { null })
        p.refresh()
        assertEquals(6, p.refresh())
    }

    @Test
    fun `fetch error or invalid value keeps the last value`() = runBlocking {
        val p = provider({ "12" }, { error("network down") }, { "0" }, { "abc" })
        assertEquals(12, p.refresh())
        assertEquals(12, p.refresh())
        assertEquals(12, p.refresh())
        assertEquals(12, p.refresh())
    }
}
