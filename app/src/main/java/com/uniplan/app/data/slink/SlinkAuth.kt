package com.uniplan.app.data.slink

import android.content.Context
import android.util.Base64
import com.uniplan.app.data.ai.KeystoreCipher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Giữ phiên đăng nhập S-Link để đồng bộ ngầm.
 *
 * - Access token (sống ~5 giờ) chỉ nằm trong RAM.
 * - Refresh token (sống ~30 ngày, xoay vòng mỗi lần làm mới) được mã hoá AES-GCM
 *   bằng khoá trong Android Keystore rồi mới lưu vào SharedPreferences.
 * - Làm mới qua endpoint OIDC chuẩn của Keycloak PTIT (client công khai "ptit-connect").
 */
@Singleton
class SlinkAuth @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("slink_auth", Context.MODE_PRIVATE)

    @Volatile private var access: String? = null
    @Volatile private var accessExpMs: Long = 0

    val isLinked: Boolean get() = prefs.contains(KEY_REFRESH)
    val studentName: String? get() = prefs.getString(KEY_NAME, null)
    val studentId: String? get() = prefs.getString(KEY_USER, null)

    fun save(accessToken: String, refreshToken: String?) {
        access = accessToken
        val claims = claims(accessToken)
        accessExpMs = (claims?.optLong("exp") ?: 0L) * 1000
        prefs.edit().apply {
            claims?.optString("name")?.takeIf { it.isNotBlank() }?.let { putString(KEY_NAME, it) }
            claims?.optString("preferred_username")?.takeIf { it.isNotBlank() }?.let { putString(KEY_USER, it) }
            refreshToken?.takeIf { it.isNotBlank() }?.let { putString(KEY_REFRESH, KeystoreCipher.encrypt(it)) }
        }.apply()
    }

    fun logout() {
        access = null
        accessExpMs = 0
        prefs.edit().clear().apply()
    }

    /** Access token còn hạn; tự làm mới bằng refresh token nếu cần. */
    suspend fun accessToken(): String = withContext(Dispatchers.IO) {
        val cached = access
        if (cached != null && System.currentTimeMillis() < accessExpMs - 60_000) return@withContext cached
        refresh()
    }

    private fun refresh(): String {
        val stored = prefs.getString(KEY_REFRESH, null)
            ?: throw SlinkException("Chưa liên kết S-Link.", needLogin = true)
        val rt = KeystoreCipher.decrypt(stored)
            ?: run { logout(); throw SlinkException("Phiên S-Link không còn hợp lệ, hãy đăng nhập lại.", needLogin = true) }
        val body = "grant_type=refresh_token&client_id=ptit-connect&refresh_token=" + URLEncoder.encode(rt, "UTF-8")
        val conn = (URL(TOKEN_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 20_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("Origin", "https://slink.ptit.edu.vn")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code == 400 || code == 401) {
                logout()
                throw SlinkException("Phiên S-Link đã hết hạn (30 ngày), hãy đăng nhập lại.", needLogin = true)
            }
            if (code !in 200..299) throw SlinkException("Không làm mới được phiên S-Link (HTTP $code).")
            val json = JSONObject(text)
            val at = json.getString("access_token")
            save(at, json.optString("refresh_token").takeIf { it.isNotBlank() })
            return at
        } catch (e: SlinkException) {
            throw e
        } catch (e: java.io.IOException) {
            throw SlinkException("Không kết nối được tới máy chủ PTIT.")
        } finally {
            conn.disconnect()
        }
    }

    private fun claims(jwt: String): JSONObject? = runCatching {
        val part = jwt.split(".")[1]
        JSONObject(String(Base64.decode(part, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP), Charsets.UTF_8))
    }.getOrNull()

    companion object {
        private const val TOKEN_URL = "https://gwdu.ptit.edu.vn/sso/realms/ptit/protocol/openid-connect/token"
        private const val KEY_REFRESH = "rt"
        private const val KEY_NAME = "name"
        private const val KEY_USER = "user"
    }
}
