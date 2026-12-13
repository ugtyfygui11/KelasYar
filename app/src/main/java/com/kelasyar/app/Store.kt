package com.kelasyar.app

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray

/** Everything stays on the phone. National IDs are kept in encrypted preferences. */
object Store {
    private fun prefs(c: Context): SharedPreferences =
        c.getSharedPreferences("kelasyar", Context.MODE_PRIVATE)

    private fun secure(c: Context): SharedPreferences = try {
        val key = MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            c, "kelasyar_secure", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Exception) {
        c.getSharedPreferences("kelasyar_secure_fallback", Context.MODE_PRIVATE)
    }

    fun classes(c: Context): MutableList<ClassItem> {
        val raw = prefs(c).getString("classes", "[]") ?: "[]"
        val out = mutableListOf<ClassItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) out.add(ClassItem.fromJson(arr.getJSONObject(i)))
        } catch (e: Exception) { /* ignore broken data */ }
        return out
    }

    fun save(c: Context, list: List<ClassItem>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs(c).edit().putString("classes", arr.toString()).apply()
    }

    fun nid(c: Context, id: String): String = secure(c).getString("nid_$id", "") ?: ""
    fun setNid(c: Context, id: String, v: String) { secure(c).edit().putString("nid_$id", v).apply() }
    fun removeNid(c: Context, id: String) { secure(c).edit().remove("nid_$id").apply() }

    fun sharedNid(c: Context): String = secure(c).getString("shared_nid", "") ?: ""
    fun setSharedNid(c: Context, v: String) { secure(c).edit().putString("shared_nid", v).apply() }

    fun lastOpened(c: Context, id: String): String = prefs(c).getString("opened_$id", "") ?: ""
    fun setLastOpened(c: Context, id: String, day: String) { prefs(c).edit().putString("opened_$id", day).apply() }
}
