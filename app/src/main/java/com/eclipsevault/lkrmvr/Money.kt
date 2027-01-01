package com.eclipsevault.lkrmvr

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import org.json.JSONObject

data class Quote(val rate: BigDecimal, val date: LocalDate, val source: String)

fun parseQuote(body: String, fallback: Boolean, today: LocalDate): Quote {
    val json = JSONObject(body)
    val quote = if (fallback) {
        require(json.getString("result") == "success" && json.getString("base_code") == "LKR")
        val day = LocalDate.ofEpochDay(json.getLong("time_last_update_unix") / 86400)
        Quote(json.getJSONObject("rates").get("MVR").toString().toBigDecimal(), day, "ExchangeRate-API")
    } else {
        require(json.getString("base") == "LKR" && json.getString("quote") == "MVR")
        Quote(json.get("rate").toString().toBigDecimal(), LocalDate.parse(json.getString("date")), "Frankfurter")
    }
    require(quote.rate.signum() > 0 && quote.rate.scale() in 0..16 && quote.rate.precision() <= 18)
    require(quote.date in today.minusDays(10)..today)
    return quote
}

fun grouped(raw: String): String {
    val whole = raw.substringBefore('.')
    return whole.reversed().chunked(3).joinToString(",").reversed() + raw.drop(whole.length)
}

fun convert(input: String, rate: BigDecimal, places: Int): String {
    val amount = input.toBigDecimalOrNull() ?: BigDecimal.ZERO
    return grouped((amount * rate).setScale(places, RoundingMode.HALF_UP).toPlainString())
}

val validAmount = Regex("[0-9]{0,15}([.][0-9]{0,2})?")
