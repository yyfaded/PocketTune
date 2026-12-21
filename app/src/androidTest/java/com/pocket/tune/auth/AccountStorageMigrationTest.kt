package com.pocket.tune.auth

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AccountStorageMigrationTest {
    @Test
    fun existingAndNewAccountsSurviveReloadAndLogoutRemovesOnlyTheSelectedAccount() {
        val app = InstrumentationRegistry.getInstrumentation().context
        val testName = "test_accounts_${UUID.randomUUID()}"
        val prefs = app.getSharedPreferences(testName, Context.MODE_PRIVATE)
        val context = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = prefs
        }
        val legacy = JSONObject()
            .put("userId", "123")
            .put("nickname", "First")
            .put("token", "old")
            .put("loginTimeMs", 1L)
        try {
            prefs.edit().putString("account_kugou", legacy.toString()).commit()
            val storage = AccountStorage(context)
            val first = storage.getAllAccounts().getValue(MusicAccountKey(MusicPlatform.KUGOU, "123"))
            val second = first.copy(userId = "456", token = "second")
            val qq = first.copy(platform = MusicPlatform.QQ_MUSIC, token = "qq")
            storage.saveAccount(first.copy(token = "renewed", extra = mapOf("kugou_app_flavor" to "concept")))
            storage.saveAccount(second)
            storage.saveAccount(qq)

            val reloaded = AccountStorage(context)
            assertEquals(3, reloaded.getAllAccounts().size)
            assertEquals("renewed", reloaded.getAllAccounts().getValue(first.key).token)
            assertFalse(prefs.contains("account_kugou"))

            reloaded.removeAccount(first.key)
            assertEquals(setOf(second.key, qq.key), AccountStorage(context).getAllAccounts().keys)
        } finally {
            app.deleteSharedPreferences(testName)
        }
    }

    @Test
    fun verifiedQqAccountIsOnDiskBeforePublishingLogin() {
        val app = InstrumentationRegistry.getInstrumentation().context
        val testName = "test_qq_durable_${UUID.randomUUID()}"
        val prefs = app.getSharedPreferences(testName, Context.MODE_PRIVATE)
        val storage = AccountStorage(prefs)
        val name = "synthetic-qq-test"
        try {
            prefs.edit().putString("account_" + MusicPlatform.QQ_MUSIC.id,
                JSONObject().put("userId", "qq-fixture").put("nickname", name).toString()).commit()
            val account = checkNotNull(AccountStorage(prefs).getAllAccounts().values.find { it.nickname == name })
            assertTrue(storage.commitConfirmedAccount(account.copy(nickname = "confirmed-qq-fixture")))
            val diskFile = File(app.applicationInfo.dataDir, "shared_prefs/$testName.xml")
            assertTrue(diskFile.readText().contains("confirmed-qq-fixture"))
            assertEquals("confirmed-qq-fixture", AccountStorage(prefs).getAllAccounts().getValue(account.key).nickname)
        } finally {
            app.deleteSharedPreferences(testName)
        }
    }
}
