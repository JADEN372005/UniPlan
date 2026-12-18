package com.uniplan.app.data.ai

import android.content.Context
import com.uniplan.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lưu API key Gemini do người dùng dán trong app (ưu tiên hơn key trong local.properties).
 * Key được mã hoá bằng [KeystoreCipher] trước khi ghi xuống SharedPreferences.
 * Key trong local.properties chỉ được nhúng vào bản debug (xem app/build.gradle.kts).
 */
@Singleton
class AiKeyStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("uniplan_ai", Context.MODE_PRIVATE)

    fun apiKey(): String? = storedKey() ?: BuildConfig.GEMINI_API_KEY.takeIf { it.isNotBlank() }

    private fun storedKey(): String? {
        val raw = prefs.getString(KEY_API, null)?.takeIf { it.isNotBlank() } ?: return null
        if (!KeystoreCipher.isEncrypted(raw)) {
            // Bản cũ lưu dạng chữ thường → mã hoá lại ngay
            saveKey(raw)
            return raw
        }
        return KeystoreCipher.decrypt(raw) ?: run {
            // Khoá Keystore mất (đổi khoá màn hình, khôi phục máy…) → buộc người dùng dán lại
            clearKey()
            null
        }
    }

    fun hasKey(): Boolean = apiKey() != null

    fun saveKey(key: String) {
        prefs.edit().putString(KEY_API, KeystoreCipher.encrypt(key.trim())).apply()
    }

    fun clearKey() {
        prefs.edit().remove(KEY_API).apply()
    }

    /** Thử lần lượt: model cấu hình → các model Flash phổ biến (phòng khi một model bị ngừng). */
    fun modelCandidates(): List<String> =
        listOf(
            prefs.getString(KEY_LAST_MODEL, null).orEmpty(), // model chạy được lần trước → thử trước
            BuildConfig.GEMINI_MODEL,
            "gemini-2.5-flash-lite",   // nhanh nhất, gói miễn phí rộng rãi
            "gemini-flash-lite-latest",
            "gemini-2.5-flash",
            "gemini-flash-latest"
        ).filter { it.isNotBlank() }.distinct()

    fun rememberWorkingModel(model: String) {
        prefs.edit().putString(KEY_LAST_MODEL, model).apply()
    }

    private companion object {
        const val KEY_API = "gemini_api_key"
        const val KEY_LAST_MODEL = "gemini_last_model"
    }
}

class AiException(message: String) : Exception(message)

/**
 * Gọi Gemini API qua REST (generateContent) bằng HttpURLConnection – không cần thêm thư viện.
 * Hỗ trợ systemInstruction, hội thoại nhiều lượt và ép trả về JSON theo responseSchema.
 */
@Singleton
class GeminiClient @Inject constructor(
    private val keyStore: AiKeyStore
) {
    data class Turn(val role: String, val text: String) // role: "user" | "model"

    private class ModelNotFound(model: String) : Exception(model)
    private class BadThinkingConfig : Exception()
    /** Model quá tải / hết lượt → chuyển sang model khác. */
    private class Busy(val code: Int, message: String, val raw: String) : Exception(message)

    suspend fun generate(
        systemInstruction: String,
        turns: List<Turn>,
        responseSchema: JSONObject? = null,
        temperature: Double = 0.4
    ): String = withContext(Dispatchers.IO) {
        val key = keyStore.apiKey() ?: throw AiException("Chưa có API key Gemini. Hãy dán key trong màn Trợ lý.")

        fun bodyFor(model: String, withThinking: Boolean) = JSONObject().apply {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))))
            put("contents", JSONArray().apply {
                turns.forEach { t ->
                    put(
                        JSONObject()
                            .put("role", t.role)
                            .put("parts", JSONArray().put(JSONObject().put("text", t.text)))
                    )
                }
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", temperature)
                put("maxOutputTokens", 2048)
                if (responseSchema != null) {
                    put("responseMimeType", "application/json")
                    put("responseSchema", responseSchema)
                }
                // Tắt/giảm "suy nghĩ" của model để trả lời nhanh hơn nhiều
                if (withThinking) {
                    when {
                        model.contains("2.5") -> put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                        model.startsWith("gemini-3") -> put("thinkingConfig", JSONObject().put("thinkingLevel", "low"))
                    }
                }
            })
        }

        val busyErrors = mutableListOf<Pair<String, Busy>>()
        for (model in keyStore.modelCandidates()) {
            // Mỗi model thử tối đa 2 lần: lỗi 503 "quá tải" của Google thường hết sau 1–2 giây
            var attempt = 0
            while (attempt < 2) {
                try {
                    val result = try {
                        call(model, key, bodyFor(model, withThinking = true))
                    } catch (e: BadThinkingConfig) {
                        call(model, key, bodyFor(model, withThinking = false))
                    }
                    keyStore.rememberWorkingModel(model)
                    return@withContext result
                } catch (_: ModelNotFound) {
                    break
                } catch (e: Busy) {
                    android.util.Log.w("UniPlanAI", "$model -> HTTP ${e.code}: ${e.raw}")
                    busyErrors += model to e
                    if (e.code == 429) break          // hết hạn mức của model này → sang model khác
                    attempt++
                    if (attempt < 2) kotlinx.coroutines.delay(1200L)
                }
            }
        }
        if (busyErrors.isNotEmpty()) {
            // Ưu tiên báo lỗi hạn mức (429) vì đó thường là nguyên nhân thật
            val (model, e) = busyErrors.firstOrNull { it.second.code == 429 } ?: busyErrors.last()
            val detail = e.raw.lineSequence().firstOrNull().orEmpty().take(160)
            throw AiException("${e.message}\n($model · HTTP ${e.code}${if (detail.isNotBlank()) ": $detail" else ""})")
        }
        throw AiException("Không tìm thấy model Gemini khả dụng. Hãy đặt GEMINI_MODEL trong local.properties.")
    }

    private fun call(model: String, key: String, body: JSONObject): String {
        val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", key)
        }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code == 404) throw ModelNotFound(model)
            if (code == 400 && text.contains("thinking", ignoreCase = true)) throw BadThinkingConfig()
            if (code == 429 || code >= 500) {
                val m = runCatching { JSONObject(text).getJSONObject("error").getString("message") }.getOrDefault("")
                throw Busy(code, friendlyError(code, m), m)
            }
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(text).getJSONObject("error").getString("message") }
                    .getOrDefault(text.take(200))
                throw AiException(friendlyError(code, msg))
            }

            val json = JSONObject(text)
            val candidates = json.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                throw AiException("Trợ lý không trả lời được câu này. Hãy thử diễn đạt khác.")
            }
            val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
                ?: throw AiException("Trợ lý không trả lời được câu này. Hãy thử diễn đạt khác.")
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val p = parts.getJSONObject(i)
                if (!p.optBoolean("thought", false)) sb.append(p.optString("text"))
            }
            return sb.toString().trim()
        } catch (e: UnknownHostException) {
            throw AiException("Không có kết nối mạng. Kiểm tra Internet của máy/máy ảo.")
        } catch (e: SocketTimeoutException) {
            throw AiException("Trợ lý phản hồi quá lâu, hãy thử lại.")
        } finally {
            conn.disconnect()
        }
    }

    private fun friendlyError(code: Int, msg: String): String = when {
        msg.contains("API key not valid", ignoreCase = true) || msg.contains("API_KEY_INVALID") ->
            "API key không hợp lệ. Kiểm tra lại key đã dán."
        code == 429 && (msg.contains("limit: 0") || msg.contains("free_tier", ignoreCase = true) && msg.contains("per day", ignoreCase = true)) ->
            "API key này đã hết hạn mức miễn phí trong ngày (hoặc dự án Google chưa được cấp hạn mức). Thử lại ngày mai hoặc tạo key mới ở aistudio.google.com."
        code == 429 -> "Đã hết lượt dùng miễn phí trong lúc này. Đợi ít phút rồi thử lại."
        code == 403 -> "Key chưa được bật quyền dùng Gemini API."
        code >= 500 -> "Máy chủ Gemini đang bận, thử lại sau ít phút."
        else -> "Lỗi Gemini ($code): $msg"
    }
}
