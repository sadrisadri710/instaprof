package com.profins.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.profins.core.data.auth.EncryptedSessionStore
import com.profins.core.data.auth.PendingLogin
import com.profins.core.data.auth.StoredSession
import com.profins.core.data.preferences.UserPreferencesRepositoryImpl
import com.profins.core.domain.model.AuthToken
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.Base64

class EncryptedSessionStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun TestScope.dataStore(name: String) = PreferenceDataStoreFactory.create(
        scope = backgroundScope,
        produceFile = { tmp.root.resolve("$name.preferences_pb") },
    )

    private fun store(ds: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>) =
        EncryptedSessionStore(
            ds,
            XorCipher(),
            encoder = { Base64.getEncoder().encodeToString(it) },
            decoder = { Base64.getDecoder().decode(it) },
        )

    private val session = StoredSession(
        AuthToken("very-secret-token", 42L),
        ConnectedAccount("1", "profins", "Profins", null, "Sayfa"),
    )

    @Test
    fun `session round trips and is not stored in plain text`() = runTest(UnconfinedTestDispatcher()) {
        val ds = dataStore("session")
        val store = store(ds)
        store.save(session)
        assertEquals(session, store.session.first())
        val raw = ds.data.first()[stringPreferencesKey("session_payload")]!!
        assertFalse(raw.contains("very-secret-token"))
        store.clear()
        assertNull(store.session.first())
    }

    @Test
    fun `corrupt payload reads as no session`() = runTest(UnconfinedTestDispatcher()) {
        val ds = dataStore("corrupt")
        ds.edit { it[stringPreferencesKey("session_payload")] = "@@@" }
        assertNull(store(ds).session.first())
    }

    @Test
    fun `pending login is consumed once`() = runTest(UnconfinedTestDispatcher()) {
        val store = store(dataStore("pending"))
        store.savePendingLogin(PendingLogin("s", 5))
        assertEquals(PendingLogin("s", 5), store.consumePendingLogin())
        assertNull(store.consumePendingLogin())
    }

    @Test
    fun `preferences default, update and clear`() = runTest(UnconfinedTestDispatcher()) {
        val repo = UserPreferencesRepositoryImpl(dataStore("prefs"))
        assertEquals(UserPreferences(), repo.preferences.first())
        repo.setThemeMode(ThemeMode.DARK)
        repo.setDynamicColor(false)
        repo.setOnboardingCompleted(true)
        repo.setDownloadOnWifiOnly(true)
        assertEquals(UserPreferences(ThemeMode.DARK, false, true, true), repo.preferences.first())
        repo.clear()
        assertEquals(UserPreferences(), repo.preferences.first())
    }
}
