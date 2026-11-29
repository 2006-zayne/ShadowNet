package com.shadownet.calculator.feature.calculator.data

import android.content.Context
import android.content.SharedPreferences
import com.shadownet.calculator.feature.calculator.domain.CalculationHistoryItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Boundary between calculator presentation state and history storage.
 */
interface CalculatorHistoryRepository {
    fun loadHistory(): List<CalculationHistoryItem>
    fun saveHistory(history: List<CalculationHistoryItem>)
    fun clearHistory()
}

/**
 * Plaintext SharedPreferences history store.
 *
 * This is an explicit WP1 limitation, not a protected evidence store. It must not be used for
 * survivor evidence, emergency records or secrets. Future protected data requires a separately
 * designed encrypted store.
 */
class SharedPreferencesCalculatorHistoryRepository(
    context: Context
) : CalculatorHistoryRepository {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun loadHistory(): List<CalculationHistoryItem> {
        val jsonStr = prefs.getString(KEY_HISTORY_JSON, null) ?: return emptyList()
        return try {
            val jsonArray = JSONArray(jsonStr)
            buildList {
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    add(
                        CalculationHistoryItem(
                            id = obj.optLong("id", System.currentTimeMillis()),
                            expression = obj.optString("expression", ""),
                            result = obj.optString("result", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Corrupt or unreadable history is treated as empty. Do not log calculator contents.
            emptyList()
        }
    }

    override fun saveHistory(history: List<CalculationHistoryItem>) {
        val jsonArray = JSONArray()
        for (item in history) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("expression", item.expression)
                put("result", item.result)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString(KEY_HISTORY_JSON, jsonArray.toString()).apply()
    }

    override fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY_JSON).apply()
    }

    private companion object {
        const val PREFS_NAME = "calculator_persistent_history_prefs"
        const val KEY_HISTORY_JSON = "key_history_json"
    }
}
