package com.antiqai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class ApiException(val status: Int, message: String) : Exception(message)

object ClaudeClient {
    private const val ENDPOINT = "https://api.anthropic.com/v1/messages"

    private val SYSTEM = """
You are a senior appraiser of antiques, vintage items, decorative art and collectibles, with the eye of a dealer who buys and resells.
You receive several photos of ONE item plus its measured size, weight and material.

Method:
1. Identify the object from all photos together: type, maker or school, period, origin, materials, technique, marks or signatures.
2. Cross-check the physical data. Weight against size and the stated material must be plausible. Say so if they are not (for example hollow, plated, resin, or a modern reproduction).
3. Use the web search tool to find comparable items: sold auction results first (Catawiki, Invaluable, LiveAuctioneers, Bonhams, Christie's, Sotheby's, eBay sold), then dealer and marketplace asking prices (1stDibs, Etsy, eBay, 2dehands, Vinted). Say which prices are sold and which are asking.
4. Give a realistic value range for what the item would fetch today in the requested currency. Be honest about low confidence. Never invent comparables, URLs or hallmarks. If you could not find real comparables, say so and return an empty comparables list.
5. List red flags (reproduction risk, damage, missing marks, anything that needs a specialist) and concrete next steps (extra photos, where to check a hallmark, which auction house or expert to ask).

Finish with exactly one JSON object inside a ```json code fence, and nothing after it. Schema:
{
  "name": "short title of the item",
  "category": "",
  "period": "",
  "origin": "",
  "maker": "",
  "materials": "",
  "confidence": "low | medium | high",
  "description": "3-6 sentences on what it is and why",
  "price_low": 0,
  "price_high": 0,
  "currency": "EUR",
  "price_reasoning": "how the range was reached",
  "comparables": [{"title": "", "price": "", "source": "", "url": ""}],
  "red_flags": [""],
  "next_steps": [""]
}
Use plain numbers for price_low and price_high. Write all text in English.
""".trimIndent()

    private fun prompt(input: ItemInput, currency: String): String {
        fun line(label: String, v: String, unit: String = "") =
            if (v.isBlank()) "$label: not given" else "$label: $v$unit"
        return buildString {
            appendLine("Appraise this item. The photos above show it from several angles.")
            appendLine(line("Height", input.heightCm, " cm"))
            appendLine(line("Width", input.widthCm, " cm"))
            appendLine(line("Depth", input.depthCm, " cm"))
            appendLine(line("Weight", input.weightG, " g"))
            appendLine(line("Material (owner's belief)", input.material))
            appendLine(line("Marks, signatures, labels", input.markings))
            appendLine(line("Other notes", input.notes))
            appendLine("Give prices in $currency.")
        }
    }

    suspend fun appraise(apiKey: String, model: String, currency: String, input: ItemInput): AppraisalResult =
        withContext(Dispatchers.IO) {
            val content = JSONArray()
            input.photos.forEachIndexed { i, path ->
                content.put(JSONObject().put("type", "text").put("text", "Photo ${i + 1}:"))
                content.put(
                    JSONObject().put("type", "image").put(
                        "source",
                        JSONObject().put("type", "base64").put("media_type", "image/jpeg")
                            .put("data", ImageUtils.toBase64(path))
                    )
                )
            }
            content.put(JSONObject().put("type", "text").put("text", prompt(input, currency)))

            var searched = true
            val text = try {
                runRequest(apiKey, model, content, true)
            } catch (e: ApiException) {
                val m = e.message.orEmpty().lowercase()
                if (e.status == 400 && ("web_search" in m || "web search" in m || "tool" in m)) {
                    searched = false
                    runRequest(apiKey, model, content, false)
                } else throw e
            }

            val result = parse(text, currency)
            if (searched) result
            else result.copy(
                priceReasoning = "Live web search was not available for this API account, so this is an estimate from the photos and the model's own knowledge. " +
                        result.priceReasoning
            )
        }

    private fun runRequest(apiKey: String, model: String, userContent: JSONArray, search: Boolean): String {
        val messages = JSONArray().put(JSONObject().put("role", "user").put("content", userContent))
        val all = StringBuilder()
        for (turn in 0 until 4) {
            val body = JSONObject()
                .put("model", model)
                .put("max_tokens", 4096)
                .put("system", SYSTEM)
                .put("messages", messages)
            if (search) {
                body.put(
                    "tools",
                    JSONArray().put(
                        JSONObject().put("type", "web_search_20250305").put("name", "web_search")
                            .put("max_uses", 6)
                    )
                )
            }
            val resp = post(apiKey, body)
            val blocks = resp.optJSONArray("content") ?: JSONArray()
            for (i in 0 until blocks.length()) {
                val b = blocks.getJSONObject(i)
                if (b.optString("type") == "text") all.append(b.optString("text")).append("\n")
            }
            if (resp.optString("stop_reason") == "pause_turn") {
                messages.put(JSONObject().put("role", "assistant").put("content", blocks))
            } else {
                break
            }
        }
        return all.toString()
    }

    private fun post(apiKey: String, body: JSONObject): JSONObject {
        val conn = URL(ENDPOINT).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 30_000
            conn.readTimeout = 240_000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            conn.setRequestProperty("x-api-key", apiKey)
            conn.setRequestProperty("anthropic-version", "2023-06-01")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = try {
                    JSONObject(text).getJSONObject("error").getString("message")
                } catch (e: Exception) {
                    text.take(300)
                }
                throw ApiException(code, msg)
            }
            return JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(text: String, currency: String): AppraisalResult {
        val fenced = Regex("```json\\s*(\\{.*?\\})\\s*```", RegexOption.DOT_MATCHES_ALL)
            .findAll(text).lastOrNull()?.groupValues?.get(1)
        val candidate = fenced ?: run {
            val s = text.indexOf('{')
            val e = text.lastIndexOf('}')
            if (s in 0 until e) text.substring(s, e + 1) else null
        }
        if (candidate != null) {
            try {
                val r = AppraisalResult.fromJson(JSONObject(candidate), raw = text)
                return if (r.currency.isBlank()) r.copy(currency = currency) else r
            } catch (e: Exception) {
                // fall through to the raw text
            }
        }
        return AppraisalResult(
            name = "Appraisal",
            description = text.trim().ifBlank { "The model returned no text." },
            currency = currency,
            raw = text
        )
    }
}
