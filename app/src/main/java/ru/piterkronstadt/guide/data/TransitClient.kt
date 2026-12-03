package ru.piterkronstadt.guide.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

internal enum class TransitKind(val label: String, val icon: String, val color: Int) {
    WALK("Пешком", "⇢", 0xFF526479.toInt()),
    SUBWAY("Метро", "М", 0xFF9B2455.toInt()),
    BUS("Автобус", "▣", 0xFF245DA3.toInt()),
    TRAM("Трамвай", "◈", 0xFF953D24.toInt()),
    TROLLEYBUS("Троллейбус", "⚡", 0xFF6A4D9C.toInt()),
    RAIL("Поезд", "▤", 0xFF28694C.toInt()),
}

internal data class TransitLeg(
    val kind: TransitKind,
    val from: String?,
    val to: String?,
    val number: String?,
    val headsign: String?,
    val meters: Double,
    val seconds: Double,
    val startMillis: Long,
    val endMillis: Long,
    val line: List<MapPoint>,
    val realtime: Boolean,
    val stayOnVehicle: Boolean,
)

internal data class TransitJourney(
    val legs: List<TransitLeg>,
    val transfers: Int,
    val waitSeconds: Double?,
    val seconds: Double,
) {
    val route = GuideRoute(legs.flatMap(TransitLeg::line), legs.sumOf(TransitLeg::meters), seconds)
}

internal object TransitClient {
    suspend fun load(endpoint: String, start: MapPoint, target: MapPoint): TransitJourney =
        withContext(Dispatchers.IO) {
            if (endpoint.isBlank()) throw RouteException("Расписание внутри приложения недоступно: сервер транспорта не подключён.")
            val url = try {
                URL(endpoint).takeIf { it.protocol == "https" && it.host.isNotBlank() && it.userInfo == null }
            } catch (_: IOException) {
                null
            } ?: throw RouteException("Адрес сервера расписаний недействителен.")
            val now = System.currentTimeMillis()
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 12_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            try {
                val query = JSONObject().put("query", query(start, target, now))
                connection.outputStream.use { it.write(query.toString().toByteArray(Charsets.UTF_8)) }
                if (connection.responseCode !in 200..299) throw IOException("Unsuccessful schedule response")
                connection.inputStream.bufferedReader().use { parse(JSONObject(it.readLimitedResponse()), now) }
            } catch (error: RouteException) {
                throw error
            } catch (_: IOException) {
                throw RouteException("Сервис транспорта недоступен. Проверьте соединение или откройте маршрут в Яндекс Картах.")
            } catch (_: JSONException) {
                throw RouteException("Сервис не предоставил данные о поездке.")
            } finally {
                connection.disconnect()
            }
        }

    private fun query(start: MapPoint, target: MapPoint, now: Long): String {
        val time = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Europe/Moscow")
        }.format(Date(now))
        return """
            { planConnection(
                origin: { location: { coordinate: { latitude: ${start.latitude}, longitude: ${start.longitude} } } }
                destination: { location: { coordinate: { latitude: ${target.latitude}, longitude: ${target.longitude} } } }
                dateTime: { earliestDeparture: "$time" }
                modes: { direct: [WALK], transit: { transit: [
                    { mode: BUS }, { mode: SUBWAY }, { mode: TRAM }, { mode: TROLLEYBUS }, { mode: RAIL }
                ] } }
            ) { edges { node {
                duration waitingTime numberOfTransfers
                legs {
                    mode distance duration startTime endTime headsign realTime interlineWithPreviousLeg
                    from { name }
                    to { name }
                    route { shortName longName }
                    legGeometry { points }
                }
            } } } }
        """.trimIndent()
    }

    internal fun parse(json: JSONObject, now: Long): TransitJourney {
        if ((json.optJSONArray("errors")?.length() ?: 0) > 0) {
            throw RouteException("Сервер расписаний не смог рассчитать поездку.")
        }
        val edges = json.getJSONObject("data").getJSONObject("planConnection").getJSONArray("edges")
        return (0 until edges.length()).mapNotNull { index ->
            val itinerary = edges.getJSONObject(index).getJSONObject("node")
            val items = itinerary.getJSONArray("legs")
            val legs = (0 until items.length()).map { parseLeg(items.getJSONObject(it)) }
            if (legs.any { it == null } || legs.none { it != null && it.kind != TransitKind.WALK }) return@mapNotNull null
            val valid = legs.filterNotNull()
            if (valid.zipWithNext().any { (a, b) -> b.startMillis < a.endMillis }) return@mapNotNull null
            val initialWait = ((valid.first().startMillis - now) / 1000.0).coerceAtLeast(0.0)
            val duration = itinerary.optDouble("duration")
            val transfers = itinerary.optInt("numberOfTransfers", -1)
            if (!duration.isFinite() || duration <= 0 || transfers < 0 || valid.first().startMillis <= 0 ||
                valid.last().endMillis < now) return@mapNotNull null
            TransitJourney(valid, transfers, itinerary.optDouble("waitingTime").takeIf { it.isFinite() && it >= 0 }
                ?.plus(initialWait), duration + initialWait)
        }.minByOrNull(TransitJourney::seconds) ?: throw RouteException(
            "На это время нет доступной поездки на транспорте. Проверьте другую точку или расписание.",
            noRoute = true,
        )
    }

    private fun parseLeg(json: JSONObject): TransitLeg? {
        val kind = TransitKind.entries.firstOrNull { it.name == json.optString("mode") } ?: return null
        val route = json.optJSONObject("route")
        val line = json.optJSONObject("legGeometry")?.optionalText("points")?.let(::decodePolyline).orEmpty()
        val meters = json.optDouble("distance")
        val duration = json.optDouble("duration")
        val start = json.optLong("startTime")
        val end = json.optLong("endTime")
        if (line.size < 2 || !meters.isFinite() || meters < 0 || !duration.isFinite() || duration < 0 ||
            start <= 0 || end < start) return null
        return TransitLeg(
            kind, json.optJSONObject("from")?.optionalText("name"), json.optJSONObject("to")?.optionalText("name"),
            route?.optionalText("shortName") ?: route?.optionalText("longName"), json.optionalText("headsign"),
            meters, duration, start, end, line, json.optBoolean("realTime"), json.optBoolean("interlineWithPreviousLeg"),
        )
    }

    private fun JSONObject.optionalText(key: String) = if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    // OTP encodes coordinates using the Google polyline format with five decimal places.
    private fun decodePolyline(encoded: String): List<MapPoint> {
        var index = 0
        var latitude = 0
        var longitude = 0
        fun nextDelta(): Int {
            var value = 0
            var shift = 0
            while (index < encoded.length && shift <= 25) {
                val chunk = encoded[index++].code - 63
                if (chunk !in 0..63) break
                value = value or ((chunk and 31) shl shift)
                if (chunk < 32) return if (value and 1 == 0) value shr 1 else (value shr 1).inv()
                shift += 5
            }
            throw JSONException("Invalid transit polyline")
        }
        return buildList {
            while (index < encoded.length) {
                latitude += nextDelta()
                longitude += nextDelta()
                if (latitude !in -9_000_000..9_000_000 || longitude !in -18_000_000..18_000_000) {
                    throw JSONException("Invalid transit latitude or longitude")
                }
                add(MapPoint(latitude / 100_000.0, longitude / 100_000.0))
            }
        }
    }
}

internal fun transitMapsUrl(start: MapPoint, end: MapPoint): String =
    "https://yandex.ru/maps/?rtt=mt&rtext=${start.latitude},${start.longitude}~${end.latitude},${end.longitude}"
