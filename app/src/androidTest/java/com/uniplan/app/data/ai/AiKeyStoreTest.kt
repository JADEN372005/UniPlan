package com.uniplan.app.data.ai

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiKeyStoreTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs = context.getSharedPreferences("uniplan_ai", Context.MODE_PRIVATE)
    private val fakeKey = "AIzaTEST_khong_phai_key_that_1234567890"

    // Giữ lại key thật (nếu có) trên máy chạy test để không làm mất cấu hình demo
    private val saved: Map<String, *> = prefs.all.toMap()

    @After
    fun restore() {
        prefs.edit().clear().apply {
            saved.forEach { (k, v) -> if (v is String) putString(k, v) }
        }.commit()
    }

    @Test
    fun maHoaRoiGiaiMaRaDungChuoiGoc() {
        val enc = KeystoreCipher.encrypt(fakeKey)
        assertTrue(KeystoreCipher.isEncrypted(enc))
        assertFalse(enc.contains(fakeKey))
        assertEquals(fakeKey, KeystoreCipher.decrypt(enc))
    }

    @Test
    fun keyLuuXuongPrefsKhongConDangChuThuong() {
        val store = AiKeyStore(context)
        store.saveKey("  $fakeKey  ")
        val raw = prefs.getString("gemini_api_key", null)!!
        assertNotEquals(fakeKey, raw)
        assertFalse(raw.contains(fakeKey))
        assertEquals(fakeKey, store.apiKey())
    }

    @Test
    fun keyCuDangChuThuongDuocTuDongMaHoa() {
        prefs.edit().putString("gemini_api_key", fakeKey).commit()
        val store = AiKeyStore(context)
        assertEquals(fakeKey, store.apiKey())
        assertTrue(KeystoreCipher.isEncrypted(prefs.getString("gemini_api_key", null)!!))
    }
}
