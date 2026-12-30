package com.iconcraft.studio

import com.iconcraft.studio.engine.AiIconClient
import com.iconcraft.studio.model.AiProviderProfile
import com.iconcraft.studio.model.AiProviderType
import java.io.IOException
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartReader
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AiIconClientTest {
    @get:Rule
    val server = MockWebServer()

    private val client = AiIconClient(OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build())
    private val marker = UUID.randomUUID().toString()
    private val reference = byteArrayOf(0, 1, -1, 42)
    private val generated = byteArrayOf(-1, -2, 0, 3, 4)
    private val reference64 = Base64.getEncoder().encodeToString(reference)
    private val generated64 = Base64.getEncoder().encodeToString(generated)
    private val imageJson = """{"data":[{"b64_json":"$generated64"}]}"""

    private fun profile(type: AiProviderType = AiProviderType.OPENAI_IMAGES) = AiProviderProfile(
        id = "local",
        name = "Mock provider",
        providerType = type,
        baseUrl = server.url("/").toString(),
        apiKey = marker,
        modelName = "custom-model",
        defaultPromptTemplate = "Draw {appName}",
        outputSize = "512x512"
    )

    private fun request(path: String, method: String = "POST"): RecordedRequest {
        val request = requireNotNull(server.takeRequest(2, TimeUnit.SECONDS)) { "Missing $method $path" }
        assertEquals(method, request.method)
        assertEquals(path, request.path)
        return request
    }

    private fun RecordedRequest.json() = Json.parseToJsonElement(body.readUtf8()).jsonObject
    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun assertGeneration() {
        val generation = request("/images/generations")
        assertEquals("Bearer $marker", generation.getHeader("Authorization"))
        val body = generation.json()
        assertEquals("custom-model", body.text("model"))
        assertEquals("Draw Mail", body.text("prompt"))
        assertEquals("512x512", body.text("size"))
        assertFalse("image" in body)
    }

    @Test
    fun imagesWithoutReferenceUsesGenerationsAndDecodesBase64() = runBlocking {
        server.enqueue(MockResponse().setBody(imageJson))
        assertArrayEquals(generated, client.generateIcon(profile(), "Mail"))
        assertGeneration()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun imagesPostsReferenceAsMultipartThenFallsBackOn404() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404))
        server.enqueue(MockResponse().setBody(imageJson))
        assertArrayEquals(generated, client.generateIcon(profile(), "Mail", referenceIconPng = reference))

        val edit = request("/images/edits")
        val contentType = requireNotNull(edit.getHeader("Content-Type")).toMediaType()
        assertEquals("form-data", contentType.subtype)
        val fields = mutableMapOf<String, ByteArray>()
        MultipartReader(edit.body, requireNotNull(contentType.parameter("boundary"))).use { reader ->
            while (true) {
                val part = reader.nextPart() ?: break
                val disposition = requireNotNull(part.headers["Content-Disposition"])
                val name = disposition.substringAfter("name=\"").substringBefore('"')
                if (name == "image") assertEquals("image/png", part.headers["Content-Type"])
                fields[name] = part.body.readByteArray()
            }
        }
        assertEquals("custom-model", fields.getValue("model").decodeToString())
        assertEquals("Draw Mail", fields.getValue("prompt").decodeToString())
        assertArrayEquals(reference, fields.getValue("image"))
        assertGeneration()
        assertEquals(2, server.requestCount)
    }

    @Test
    fun successfulEditDoesNotFallBack() = runBlocking {
        server.enqueue(MockResponse().setBody(imageJson))
        assertArrayEquals(generated, client.generateIcon(profile(), "Mail", referenceIconPng = reference))
        request("/images/edits")
        assertEquals(1, server.requestCount)
    }

    @Test
    fun urlDownloadOmitsProviderCredentialsAndRespectsDisabledReference() = runBlocking {
        val url = server.url("/files/result.png")
        server.enqueue(MockResponse().setBody("""{"data":[{"url":"$url"}]}"""))
        server.enqueue(MockResponse().setBody(Buffer().write(generated)))
        val provider = profile().copy(useOriginalIconAsReference = false)
        assertArrayEquals(generated, client.generateIcon(provider, "Mail", referenceIconPng = reference))
        assertGeneration()
        val download = request("/files/result.png", "GET")
        assertNull(download.getHeader("Authorization"))
        assertNull(download.getHeader("x-goog-api-key"))
    }

    @Test
    fun chatSendsReferenceAsImageUrlAndReadsDataUriInContent() = runBlocking {
        server.enqueue(MockResponse().setBody(
            """{"choices":[{"message":{"content":"Result: data:image/png;base64,$generated64"}}]}"""
        ))
        val provider = profile(AiProviderType.OPENAI_CHAT_IMAGE)
        assertArrayEquals(generated, client.generateIcon(provider, "Mail", referenceIconPng = reference))

        val body = request("/chat/completions").json()
        assertEquals("custom-model", body.text("model"))
        val message = body.getValue("messages").jsonArray.single().jsonObject
        assertEquals("user", message.text("role"))
        val parts = message.getValue("content").jsonArray
        assertEquals("Draw Mail", parts[0].jsonObject.text("text"))
        val image = parts[1].jsonObject
        assertEquals("image_url", image.text("type"))
        assertEquals("data:image/png;base64,$reference64", image.getValue("image_url").jsonObject.text("url"))
    }

    @Test
    fun chatReadsNestedMessageImagesWithoutReference() = runBlocking {
        val image = """{"image_url":{"url":"data:image/png;base64,$generated64"}}"""
        server.enqueue(MockResponse().setBody(
            """{"choices":[{"message":{"content":"Done","images":[$image]}}]}"""
        ))
        val provider = profile(AiProviderType.OPENAI_CHAT_IMAGE)
        assertArrayEquals(generated, client.generateIcon(provider, "Mail", promptOverride = "Icon of {appName}"))
        val message = request("/chat/completions").json().getValue("messages").jsonArray.single().jsonObject
        assertEquals("Icon of Mail", message.text("content"))
    }

    @Test
    fun geminiSendsInlineReferenceAndReadsImageAfterTextPart() = runBlocking {
        val image = """{"inlineData":{"mimeType":"image/png","data":"$generated64"}}"""
        server.enqueue(MockResponse().setBody(
            """{"candidates":[{"content":{"parts":[{"text":"Done"},$image]}}]}"""
        ))
        val provider = profile(AiProviderType.GEMINI_IMAGE)
        assertArrayEquals(generated, client.generateIcon(provider, "Mail", referenceIconPng = reference))

        val gemini = request("/v1beta/models/custom-model:generateContent")
        assertEquals(marker, gemini.getHeader("x-goog-api-key"))
        assertNull(gemini.getHeader("Authorization"))
        val content = gemini.json().getValue("contents").jsonArray.single().jsonObject
        val parts = content.getValue("parts").jsonArray
        assertEquals("Draw Mail", parts[0].jsonObject.text("text"))
        val inline = parts[1].jsonObject.getValue("inlineData").jsonObject
        assertEquals("image/png", inline.text("mimeType"))
        assertEquals(reference64, inline.text("data"))
    }

    @Test
    fun rateLimitRetriesTheSameGenerationAndSucceeds() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429))
        server.enqueue(MockResponse().setBody(imageJson))
        assertArrayEquals(generated, client.generateIcon(profile(), "Mail"))
        repeat(2) { assertGeneration() }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun authenticationFailureDoesNotRetryFallBackOrExposeEchoedKey() {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"Rejected $marker"}"""))
        val failure = assertThrows(IOException::class.java) {
            runBlocking { client.generateIcon(profile(), "Mail", referenceIconPng = reference) }
        }
        assertFalse(marker in failure.stackTraceToString())
        assertTrue(failure.message.orEmpty().contains("401"))
        request("/images/edits")
        assertEquals(1, server.requestCount)
    }

    @Test
    fun malformedProviderResponseDoesNotExposeKeyInDecoderException() {
        server.enqueue(MockResponse().setBody("invalid JSON containing $marker"))
        val failure = assertThrows(IOException::class.java) {
            runBlocking { client.generateIcon(profile(), "Mail") }
        }
        assertFalse(marker in failure.stackTraceToString())
        assertEquals(1, server.requestCount)
    }
}
