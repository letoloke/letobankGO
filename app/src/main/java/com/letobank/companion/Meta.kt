package com.letobank.companion

import org.json.JSONArray
import org.json.JSONObject

/** Reference data returned by the desktop's `/api/meta`. */
data class Meta(
    val accounts: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val payees: List<String> = emptyList(),
    val payments: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val statuses: List<String> = listOf(
        "none", "cleared", "reconciled", "remind", "flagged", "voided",
    ),
) {
    companion object {
        val EMPTY = Meta()

        fun parse(json: String): Meta? {
            if (json.isBlank()) return null
            return runCatching { parse(JSONObject(json)) }.getOrNull()
        }

        fun parse(root: JSONObject): Meta = Meta(
            accounts = names(root.optJSONArray("accounts")),
            categories = names(root.optJSONArray("categories")),
            payees = names(root.optJSONArray("payees")),
            payments = names(root.optJSONArray("payments")),
            tags = names(root.optJSONArray("tags")),
            statuses = names(root.optJSONArray("statuses")).ifEmpty {
                Meta().statuses
            },
        )

        /** Accepts both `["Food"]` and `[{"name": "Food"}]`. */
        private fun names(array: JSONArray?): List<String> {
            if (array == null) return emptyList()
            val out = ArrayList<String>(array.length())
            for (index in 0 until array.length()) {
                when (val item = array.opt(index)) {
                    is String -> if (item.isNotBlank()) out.add(item)
                    is JSONObject ->
                        item.optString("name").takeIf { it.isNotBlank() }?.let(out::add)
                }
            }
            return out
        }
    }
}
