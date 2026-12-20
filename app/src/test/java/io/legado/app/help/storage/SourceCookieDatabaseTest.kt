package io.legado.app.help.storage

import android.app.Application
import androidx.room.Room
import io.legado.app.data.AppDatabase
import io.legado.app.data.entities.Cookie
import io.legado.app.help.CacheManager
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, manifest = Config.NONE)
class SourceCookieDatabaseTest {
    @Test fun sourceToDestinationRestoresCookiesAndInvalidatesOnlyReplacedMemoryEntries() {
        val app = RuntimeEnvironment.getApplication().apply { injectAsAppCtx() }
        val source = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        val destination = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            source.cookieDao.insert(Cookie("fixture.invalid", "token=restored"))
            destination.cookieDao.insert(Cookie("fixture.invalid", "token=old"), Cookie("other.invalid", "keep=yes"))
            CacheManager.putMemory("fixture.invalid_cookie", "token=stale-memory")
            CacheManager.putMemory("other.invalid_cookie", "keep=yes")
            val backup = SourceRuntimeBackup(cookies = source.cookieDao.getAll(), sessionCookies = mapOf("fixture.invalid" to "live=restored"))
            val transferred = SourceRuntimeCodec.decode(SourceRuntimeCodec.encode(backup, BackupAES()), BackupAES())
            SourceCookieBackup.restoreStoredCookies(transferred, destination.cookieDao)
            assertEquals("token=restored", destination.cookieDao.get("fixture.invalid")?.cookie)
            assertEquals("keep=yes", destination.cookieDao.get("other.invalid")?.cookie)
            assertNull(CacheManager.getFromMemory("fixture.invalid_cookie"))
            assertEquals("keep=yes", CacheManager.getFromMemory("other.invalid_cookie"))
            assertEquals("live=restored", CacheManager.getFromMemory("fixture.invalid_session_cookie"))
        } finally {
            source.close()
            destination.close()
            listOf("fixture.invalid_cookie", "other.invalid_cookie", "fixture.invalid_session_cookie").forEach(CacheManager::deleteMemory)
        }
    }
}
