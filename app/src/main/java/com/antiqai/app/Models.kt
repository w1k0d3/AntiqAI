package com.antiqai.app

import org.json.JSONArray
import org.json.JSONObject

private fun JSONArray?.toStringList(): List<String> =
    if (this == null) emptyList() else List(length()) { optString(it) }.filter { it.isNotBlank() }

data class ItemInput(
    val photos: List<String>,
    val heightCm: String = "",
    val widthCm: String = "",
    val depthCm: String = "",
    val weightG: String = "",
    val material: String = "",
    val markings: String = "",
    val notes: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("photos", JSONArray(photos))
        put("heightCm", heightCm)
        put("widthCm", widthCm)
        put("depthCm", depthCm)
        put("weightG", weightG)
        put("material", material)
        put("markings", markings)
        put("notes", notes)
    }

    companion object {
        fun fromJson(o: JSONObject) = ItemInput(
            photos = o.optJSONArray("photos").toStringList(),
            heightCm = o.optString("heightCm"),
            widthCm = o.optString("widthCm"),
            depthCm = o.optString("depthCm"),
            weightG = o.optString("weightG"),
            material = o.optString("material"),
            markings = o.optString("markings"),
            notes = o.optString("notes")
        )
    }
}

data class Comp(val title: String, val price: String, val source: String, val url: String)

data class AppraisalResult(
    val name: String = "",
    val category: String = "",
    val period: String = "",
    val origin: String = "",
    val maker: String = "",
    val materials: String = "",
    val confidence: String = "",
    val description: String = "",
    val priceLow: Double = 0.0,
    val priceHigh: Double = 0.0,
    val currency: String = "EUR",
    val priceReasoning: String = "",
    val comparables: List<Comp> = emptyList(),
    val redFlags: List<String> = emptyList(),
    val nextSteps: List<String> = emptyList(),
    val raw: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("category", category)
        put("period", period)
        put("origin", origin)
        put("maker", maker)
        put("materials", materials)
        put("confidence", confidence)
        put("description", description)
        put("price_low", priceLow)
        put("price_high", priceHigh)
        put("currency", currency)
        put("price_reasoning", priceReasoning)
        put("comparables", JSONArray().also { arr ->
            comparables.forEach {
                arr.put(
                    JSONObject().put("title", it.title).put("price", it.price)
                        .put("source", it.source).put("url", it.url)
                )
            }
        })
        put("red_flags", JSONArray(redFlags))
        put("next_steps", JSONArray(nextSteps))
        put("raw", raw)
    }

    companion object {
        fun fromJson(o: JSONObject, raw: String = o.optString("raw")): AppraisalResult {
            val comps = o.optJSONArray("comparables")
            val list = if (comps == null) emptyList() else List(comps.length()) { i ->
                val c = comps.optJSONObject(i) ?: JSONObject()
                Comp(c.optString("title"), c.optString("price"), c.optString("source"), c.optString("url"))
            }.filter { it.title.isNotBlank() }
            return AppraisalResult(
                name = o.optString("name"),
                category = o.optString("category"),
                period = o.optString("period"),
                origin = o.optString("origin"),
                maker = o.optString("maker"),
                materials = o.optString("materials"),
                confidence = o.optString("confidence"),
                description = o.optString("description"),
                priceLow = o.optDouble("price_low", 0.0),
                priceHigh = o.optDouble("price_high", 0.0),
                currency = o.optString("currency", "EUR").ifBlank { "EUR" },
                priceReasoning = o.optString("price_reasoning"),
                comparables = list,
                redFlags = o.optJSONArray("red_flags").toStringList(),
                nextSteps = o.optJSONArray("next_steps").toStringList(),
                raw = raw
            )
        }
    }
}

data class HistoryEntry(
    val id: String,
    val createdAt: Long,
    val input: ItemInput,
    val result: AppraisalResult
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("createdAt", createdAt)
        put("input", input.toJson())
        put("result", result.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject) = HistoryEntry(
            id = o.getString("id"),
            createdAt = o.optLong("createdAt"),
            input = ItemInput.fromJson(o.getJSONObject("input")),
            result = AppraisalResult.fromJson(o.getJSONObject("result"))
        )
    }
}
