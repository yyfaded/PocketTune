package com.pocket.tune.auth

import android.content.SharedPreferences
import com.pocket.tune.ui.home.transientId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class MultiAccountAuditTest {

    @Test
    fun sixAccountsPersistAndEitherKugouEntryUpdatesOnlyTheSameUser() {
        val prefs = memoryPreferences(mapOf(
            "account_kugou" to """{"userId":"11","nickname":"First","token":"legacy","loginTimeMs":1}"""
        ))
        val storage = AccountStorage(prefs)
        val first = storage.getAllAccounts().values.single()
        val pairs = listOf(
            account(MusicPlatform.KUGOU, "22"),
            account(MusicPlatform.KUGOU, "33"),
            account(MusicPlatform.QQ_MUSIC, "11"),
            account(MusicPlatform.NETEASE, "11"),
            account(MusicPlatform.QISHUI, "11")
        )
        pairs.forEach(storage::saveAccount)
        storage.saveAccount(first.copy(token = "renewed", extra = mapOf("kugou_app_flavor" to "concept")))

        val reopened = AccountStorage(prefs)
        assertEquals(6, reopened.getAllAccounts().size)
        assertEquals("renewed", reopened.getAllAccounts().getValue(first.key).token)

        reopened.removeAccount(first.key)
        assertEquals(pairs.map { it.key }.toSet(), AccountStorage(prefs).getAllAccounts().keys)
    }

    @Test
    fun twoAccountsWithTheSameTrackKeepIndependentQueueItemsAndCredentials() {
        val first = account(MusicPlatform.KUGOU, "11")
        val second = account(MusicPlatform.KUGOU, "22")
        val track = RemoteSong(first.platform, "same-id", "Song", "Artist", accountKey = first.key)

        assertNotEquals(track.transientId(), track.copy(accountKey = second.key).transientId())
        assertTrue(first.canReadCloudItem(track.platform, track.accountKey))
        assertFalse(second.canReadCloudItem(track.platform, track.accountKey))
        assertFalse(null.canReadCloudItem(track.platform, track.accountKey))
        assertFalse(account(MusicPlatform.QQ_MUSIC, "11").canReadCloudItem(track.platform, track.accountKey))
    }

    private fun account(platform: MusicPlatform, id: String) =
        MusicAccount(platform, id, nickname = "Listener", avatarUrl = "", token = "fixture-$id")

    private fun memoryPreferences(initial: Map<String, String>): SharedPreferences {
        val values = initial.toMutableMap()
        return stub(SharedPreferences::class.java) { _, name, args ->
            when (name) {
                "getString" -> values[args[0] as String] ?: args[1]
                "contains" -> (args[0] as String) in values
                "getAll" -> values.toMap()
                "edit" -> {
                    val edits = linkedMapOf<String, String?>()
                    stub(SharedPreferences.Editor::class.java) { editor, method, fields ->
                        when (method) {
                            "putString" -> editor.also { edits[fields[0] as String] = fields[1] as String? }
                            "remove" -> editor.also { edits[fields[0] as String] = null }
                            "apply" -> edits.forEach { (key, value) ->
                                if (value == null) values.remove(key) else values[key] = value
                            }
                            else -> error(method)
                        }
                    }
                }
                else -> error(name)
            }
        }
    }

    private fun <T> stub(type: Class<T>, call: (Any, String, Array<out Any?>) -> Any?): T =
        type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, method, args ->
            call(proxy, method.name, args ?: emptyArray())
        })!!
}
