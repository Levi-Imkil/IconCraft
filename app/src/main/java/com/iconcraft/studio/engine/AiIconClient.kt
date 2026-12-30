package com.iconcraft.studio.engine

import com.iconcraft.studio.model.AiProviderProfile
import com.iconcraft.studio.model.AiProviderType
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

class AiIconClient(private val httpClient: OkHttpClient = defaultHttpClient()) {
    // In particular, OkHttp does not strip x-goog-api-key on cross-origin redirects.
    private val apiClient = httpClient.newBuilder().followRedirects(false).build()

    suspend fun generateIcon(
        profile: AiProviderProfile,
        appName: String,
        promptOverride: String? = null,
        referenceIconPng: ByteArray? = null
    ): ByteArray = withContext(Dispatchers.Default) {
        try {
            val prompt = (promptOverride?.takeIf { it.isNotBlank() } ?: profile.defaultPromptTemplate)
                .replace("{appName}", appName)
            val reference = referenceIconPng?.takeIf { profile.useOriginalIconAsReference && it.isNotEmpty() }
            val bytes = when (profile.providerType) {
                AiProviderType.OPENAI_IMAGES -> images(profile, prompt, reference)
                AiProviderType.OPENAI_CHAT_IMAGE -> chat(profile, prompt, reference)
                AiProviderType.GEMINI_IMAGE -> gemini(profile, prompt, reference)
            }
            if (bytes.isEmpty()) throw MissingImage()
            bytes
        } catch (e: CancellationException) {
            ensureActive()
            throw CancellationException("Image request cancelled")
        } catch (e: Exception) {
            ensureActive()
            // Provider bodies, URLs, header validation and nested causes may all contain keys.
            val message = when (e) {
                is HttpFailure -> "Image request failed (HTTP ${e.status})"
                is MissingImage -> "No image in provider response"
                else -> "Unable to request or decode image"
            }
            throw IOException(if (profile.apiKey.isNotEmpty() && profile.apiKey in message) "" else message)
        }
    }

    private suspend fun images(p: AiProviderProfile, prompt: String, reference: ByteArray?): ByteArray {
        if (reference != null) {
            val form = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("model", p.modelName)
                .addFormDataPart("prompt", prompt)
                .addFormDataPart("size", p.outputSize)
                .addFormDataPart("image", "icon.png", reference.toRequestBody("image/png".toMediaType()))
                .build()
            val edited = try {
                post(p, "images/edits", form)
            } catch (e: HttpFailure) {
                if (e.status !in setOf(400, 404, 405)) throw e
                null
            }
            if (edited != null) return imageResult(edited)
        }
        val body = buildJsonObject {
            put("model", p.modelName)
            put("prompt", prompt)
            put("size", p.outputSize)
            put("n", 1)
        }
        return imageResult(post(p, "images/generations", body.requestBody()))
    }

    private suspend fun imageResult(response: JsonObject): ByteArray {
        val data = response.array("data").firstOrNull() as? JsonObject ?: throw MissingImage()
        return data.string("b64_json")?.let(::decode) ?: resolve(data.string("url"))
    }

    private suspend fun chat(p: AiProviderProfile, prompt: String, reference: ByteArray?): ByteArray {
        val message = buildJsonObject {
            put("role", "user")
            if (reference == null) {
                put("content", prompt)
            } else {
                put("content", buildJsonArray {
                    add(buildJsonObject {
                        put("type", "text")
                        put("text", prompt)
                    })
                    add(buildJsonObject {
                        put("type", "image_url")
                        put("image_url", buildJsonObject {
                            put("url", "data:image/png;base64," + Base64.getEncoder().encodeToString(reference))
                        })
                    })
                })
            }
        }
        val body = buildJsonObject {
            put("model", p.modelName)
            put("messages", buildJsonArray { add(message) })
        }
        val choice = post(p, "chat/completions", body.requestBody()).array("choices").firstOrNull() as? JsonObject
        val result = choice?.get("message") as? JsonObject ?: throw MissingImage()
        return resolve(imageSource(result["images"]) ?: imageSource(result["content"]))
    }

    private fun imageSource(part: JsonElement?): String? = when (part) {
        is JsonArray -> part.firstNotNullOfOrNull(::imageSource)
        is JsonObject -> imageSource(part["image_url"]) ?: imageSource(part["url"])
            ?: part.string("b64_json")?.let { "data:image/png;base64,$it" } ?: imageSource(part["text"])
        is JsonPrimitive -> part.content.trim().let { text ->
            dataUri.find(text)?.value ?: markdownImage.find(text)?.groupValues?.get(1)
                ?: text.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        }
        else -> null
    }

    private suspend fun gemini(p: AiProviderProfile, prompt: String, reference: ByteArray?): ByteArray {
        val parts = buildJsonArray {
            add(buildJsonObject { put("text", prompt) })
            if (reference != null) add(buildJsonObject {
                put("inlineData", buildJsonObject {
                    put("mimeType", "image/png")
                    put("data", Base64.getEncoder().encodeToString(reference))
                })
            })
        }
        val body = buildJsonObject {
            put("contents", buildJsonArray { add(buildJsonObject { put("parts", parts) }) })
            put("generationConfig", buildJsonObject {
                put("responseModalities", JsonArray(listOf(JsonPrimitive("IMAGE"), JsonPrimitive("TEXT"))))
            })
        }
        val model = p.modelName.removePrefix("models/")
        val response = post(p, "v1beta/models/$model:generateContent", body.requestBody())
        val candidate = response.array("candidates").firstOrNull() as? JsonObject
        val content = candidate?.get("content") as? JsonObject ?: throw MissingImage()
        for (part in content.array("parts").filterIsInstance<JsonObject>()) {
            val inline = (part["inlineData"] ?: part["inline_data"]) as? JsonObject
            inline?.string("data")?.let { return decode(it) }
        }
        throw MissingImage()
    }

    private suspend fun resolve(source: String?): ByteArray {
        if (source == null) throw MissingImage()
        if (source.startsWith("data:", ignoreCase = true)) return decode(source.substringAfter(','))
        // Download using a fresh request without provider authorization headers.
        return execute(httpClient, Request.Builder().url(source).build())
    }

    private suspend fun post(p: AiProviderProfile, path: String, body: RequestBody): JsonObject {
        val url = p.baseUrl.trim().toHttpUrl().newBuilder().addPathSegments(path).build()
        val request = Request.Builder().url(url).post(body)
        if (p.providerType == AiProviderType.GEMINI_IMAGE) {
            request.header("x-goog-api-key", p.apiKey)
        } else {
            request.header("Authorization", "Bearer " + p.apiKey)
        }
        val bytes = execute(apiClient, request.build())
        return Json.parseToJsonElement(bytes.decodeToString()) as? JsonObject ?: throw MissingImage()
    }

    private suspend fun execute(client: OkHttpClient, request: Request): ByteArray {
        var retries = 0
        while (true) {
            try {
                return client.newCall(request).awaitBytes()
            } catch (e: HttpFailure) {
                if (e.status !in retryable || retries == 2) throw e
                delay(500L shl retries)
                retries++
            }
        }
    }

    private suspend fun Call.awaitBytes(): ByteArray = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                // Keep cancellation connected to the call until the body has been read and closed.
                val bytes = try {
                    response.use {
                        if (!it.isSuccessful) throw HttpFailure(it.code)
                        it.body?.bytes() ?: throw MissingImage()
                    }
                } catch (e: Exception) {
                    continuation.resumeWithException(e)
                    return
                }
                continuation.resume(bytes)
            }
        })
    }

    private class HttpFailure(val status: Int) : IOException()
    private class MissingImage : IOException()

    private fun JsonObject.array(name: String): List<JsonElement> = this[name] as? JsonArray ?: emptyList()
    private fun JsonObject.string(name: String) =
        (this[name] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.requestBody() = toString().toRequestBody("application/json".toMediaType())
    private fun decode(value: String): ByteArray = Base64.getDecoder().decode(value.filterNot(Char::isWhitespace))

    companion object {
        private val retryable = setOf(429, 500, 502, 503, 504)
        private val dataUri = Regex("""data:image/[\w.+-]+;base64,[A-Za-z0-9+/]+=*""", RegexOption.IGNORE_CASE)
        private val markdownImage = Regex("""!\[[^\]]*]\(\s*<?(https?://[^\s)>]+)""", RegexOption.IGNORE_CASE)

        private fun defaultHttpClient() = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
