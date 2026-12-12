package io.legado.app.api.controller

import androidx.annotation.Keep
import io.legado.app.api.ReturnData
import io.legado.app.constant.BookSourceType
import io.legado.app.data.appDb
import io.legado.app.model.webBook.SourceHealthProbe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import java.security.MessageDigest

/** LAN-only diagnostics. No rule/script body is accepted or serialized. */
object SourceHealthController {
    @Keep
    data class Source(val id: String, val name: String, val group: String?, val enabled: Boolean)

    private val active = Mutex()
    private val probe = SourceHealthProbe()

    private fun id(url: String) = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).toHexString().take(24)

    fun sources(): ReturnData = ReturnData().setData(appDb.bookSourceDao.allPart.asSequence()
        .filter { it.bookSourceType == BookSourceType.default }
        .map { Source(id(it.bookSourceUrl), it.bookSourceName.take(256), it.bookSourceGroup?.take(256), it.enabled) }
        .toList())

    suspend fun check(body: String?): ReturnData {
        if (body.isNullOrBlank() || body.length > 2048) return ReturnData().setErrorMsg("invalidInput")
        val (sourceId, keyword) = try {
            val request = JSONObject(body)
            request.getString("id") to request.getString("keyword").trim()
        } catch (_: Exception) {
            return ReturnData().setErrorMsg("invalidInput")
        }
        if (!sourceId.matches(Regex("[0-9a-f]{24}")) || keyword.length !in 1..200)
            return ReturnData().setErrorMsg("invalidInput")
        if (!active.tryLock()) return ReturnData().setErrorMsg("busy")
        return try {
            val part = appDb.bookSourceDao.allPart.firstOrNull {
                it.bookSourceType == BookSourceType.default && it.enabled && id(it.bookSourceUrl) == sourceId
            }
            val source = part?.let { appDb.bookSourceDao.getBookSource(it.bookSourceUrl) }
                ?: return ReturnData().setErrorMsg("unavailable")
            ReturnData().setData(probe.run(source, keyword))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ReturnData().setErrorMsg("sourceError")
        } finally {
            active.unlock()
        }
    }
}
