package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiEngine
import com.example.core.LocalKeyStore
import com.example.data.CachedThreadEntity
import com.example.data.CachedThreadMessageEntity
import com.example.data.ProviderProtocol
import com.example.data.VeloCodeDatabase
import com.example.update.AppUpdateManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenwillCoreRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: VeloCodeDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VeloCodeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun resources_exposeAppNameAndAccessibilityStrings() {
        assertEquals("Openwill", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.cd_search_chat).isNotBlank())
        assertTrue(context.getString(R.string.cd_export_chat).isNotBlank())
        assertTrue(context.getString(R.string.cd_clear_search).isNotBlank())
    }

    @Test
    fun localKeyStore_persistsKeysSessionOnboardingAndFontBounds() {
        val store = LocalKeyStore(context)
        store.saveApiKey("openrouter", "  sk-test-123  ")
        assertEquals("sk-test-123", store.getApiKey("openrouter"))
        store.deleteApiKey("openrouter")
        assertEquals("", store.getApiKey("openrouter"))

        store.setLocalSessionMode(LocalKeyStore.SESSION_GUEST)
        assertEquals(LocalKeyStore.SESSION_GUEST, store.getLocalSessionMode())
        store.clearLocalSession()
        assertEquals("", store.getLocalSessionMode())

        assertFalse(store.isOnboardingDismissed())
        store.setOnboardingDismissed(true)
        assertTrue(store.isOnboardingDismissed())

        store.setEditorFontSize(99)
        assertEquals(20, store.getEditorFontSize())
        store.setEditorFontSize(4)
        assertEquals(11, store.getEditorFontSize())
    }

    @Test
    fun aiEngine_parsesOpenAiOllamaAndSseResponses() {
        val engine = AiEngine()

        val openAiModels = """
            {"data":[{"id":"gpt-4o-mini"},{"id":"gpt-4o-mini"},{"id":"claude-3.5"}]}
        """.trimIndent()
        assertEquals(
            listOf("gpt-4o-mini", "claude-3.5"),
            engine.parseModelListJson(openAiModels, ProviderProtocol.OPENAI_COMPAT)
        )

        val ollamaModels = """{"models":[{"name":"llama3.2:latest"},{"name":"qwen2.5:7b"}]}"""
        assertEquals(
            listOf("llama3.2:latest", "qwen2.5:7b"),
            engine.parseModelListJson(ollamaModels, ProviderProtocol.OLLAMA)
        )

        val openAiReply = """{"choices":[{"message":{"content":"Hello from OpenAI"}}]}"""
        assertEquals(
            "Hello from OpenAI",
            engine.extractCustomProviderText(openAiReply, ProviderProtocol.OPENAI_COMPAT)
        )

        val anthropicReply = """{"content":[{"type":"text","text":"Hi from Claude"}]}"""
        assertEquals(
            "Hi from Claude",
            engine.extractCustomProviderText(anthropicReply, ProviderProtocol.OPENAI_COMPAT)
        )

        val ollamaReply = """{"message":{"content":"Local Ollama reply"}}"""
        assertEquals(
            "Local Ollama reply",
            engine.extractCustomProviderText(ollamaReply, ProviderProtocol.OLLAMA)
        )

        val sseReply = """
            data: {"choices":[{"delta":{"content":"Hello "}}]}
            data: {"choices":[{"delta":{"content":"world"}}]}
            data: [DONE]
        """.trimIndent()
        assertEquals(
            "Hello world",
            engine.extractCustomProviderText(sseReply, ProviderProtocol.OPENAI_COMPAT)
        )
    }

    @Test
    fun appUpdateManager_parsesVersionJsonAndValidatesHttps() {
        val newerJson = """
            {
              "latestVersionCode": 12,
              "latestVersionName": "1.0.12",
              "apkUrl": "https://github.com/muddassirop/openwill2/releases/download/v1.0.12/openwill.apk",
              "releaseNotes": "Faster startup"
            }
        """.trimIndent()
        val newer = AppUpdateManager.parseVersionJson(newerJson, currentVersionCode = 10).getOrThrow()
        assertNotNull(newer)
        assertEquals(12, newer?.latestVersionCode)
        assertEquals("1.0.12", newer?.latestVersionName)

        val current = AppUpdateManager.parseVersionJson(newerJson, currentVersionCode = 12).getOrThrow()
        assertNull(current)

        val insecureJson = """
            {
              "latestVersionCode": 12,
              "apkUrl": "http://example.com/openwill.apk"
            }
        """.trimIndent()
        assertTrue(AppUpdateManager.parseVersionJson(insecureJson, currentVersionCode = 10).isFailure)

        val invalidJson = """{"apkUrl":"https://example.com/openwill.apk"}"""
        assertTrue(AppUpdateManager.parseVersionJson(invalidJson, currentVersionCode = 10).isFailure)
    }

    @Test
    fun roomCache_searchesAcrossMessageBodiesAndDeletesCleanly() = runBlocking {
        val dao = db.cacheDao()
        dao.upsertThread(
            CachedThreadEntity(
                id = "t1",
                userId = "local_guest",
                title = "Anime Shots",
                preview = "Opening scene",
                modelLabel = "Gemini",
                pinned = false,
                updatedAtMillis = 1000L
            )
        )
        dao.upsertThread(
            CachedThreadEntity(
                id = "t2",
                userId = "local_guest",
                title = "Shader Notes",
                preview = "Twilight sky",
                modelLabel = "Gemini",
                pinned = false,
                updatedAtMillis = 2000L
            )
        )
        dao.upsertThreadMessage(
            CachedThreadMessageEntity(
                id = "m1",
                threadId = "t1",
                userId = "local_guest",
                role = "assistant",
                content = "Use a dynamic speedline wipe between shots 2 and 3.",
                modelLabel = "Gemini",
                attachmentsJoined = "",
                createdAtMillis = 1001L
            )
        )
        dao.upsertThreadMessage(
            CachedThreadMessageEntity(
                id = "m2",
                threadId = "t2",
                userId = "local_guest",
                role = "user",
                content = "Add cel-shaded clouds to the horizon.",
                modelLabel = "",
                attachmentsJoined = "",
                createdAtMillis = 2001L
            )
        )

        assertEquals(listOf("t1"), dao.searchThreadIds("local_guest", "SPEEDLINE"))
        assertEquals(listOf("t2"), dao.searchThreadIds("local_guest", "clouds"))
        assertTrue(dao.searchThreadIds("local_guest", "nonexistent-keyword").isEmpty())

        dao.deleteMessagesForThread("t1")
        assertTrue(dao.searchThreadIds("local_guest", "speedline").isEmpty())
    }
}
