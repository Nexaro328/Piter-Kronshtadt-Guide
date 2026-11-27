package ru.piterkronstadt.guide.data

import android.os.SystemClock
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

enum class TravelMode(val label: String, val profile: String) {
    WALKING("Пешком", "hiking-beta"),
    DRIVING("На машине", "car-fast"),
}

data class GuideRoute(val line: List<MapPoint>, val meters: Double, val seconds: Double)

class RouteException(message: String) : IOException(message)

object RouteClient {
    private val requestLock = Mutex()
    private var lastRequest = 0L

    suspend fun load(start: MapPoint, finish: MapPoint, mode: TravelMode): GuideRoute =
        withContext(Dispatchers.IO) {
            requestLock.withLock {
                val sinceLast = SystemClock.elapsedRealtime() - lastRequest
                delay((1_000 - sinceLast).coerceAtLeast(0))
                ensureActive()
                lastRequest = SystemClock.elapsedRealtime()
                request(start, finish, mode)
            }
        }

    private fun request(start: MapPoint, finish: MapPoint, mode: TravelMode): GuideRoute {
        val coordinates = listOf(start, finish).joinToString("%7C") { "${it.longitude},${it.latitude}" }
        val url = URL(
            "https://brouter.de/brouter?lonlats=$coordinates" +
                "&profile=${mode.profile}&alternativeidx=0&format=geojson",
        )
        val connection = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 12_000
            setRequestProperty("User-Agent", "PiterKronstadtGuide/0.1 (ru.piterkronstadt.guide)")
            setRequestProperty("Accept", "application/geo+json, application/json")
        }

        try {
            val status = connection.responseCode
            if (status == 429 || status == 503) {
                throw RouteException("Сервис маршрутов занят. Попробуйте чуть позже.")
            }
            if (status !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readLine().orEmpty() }.orEmpty()
                if (error.contains("island", ignoreCase = true) ||
                    error.contains("no track", ignoreCase = true) ||
                    error.contains("not mapped", ignoreCase = true)
                ) {
                    throw RouteException("Маршрут не найден. Выберите другую точку или способ передвижения.")
                }
                throw RouteException("Сервис не смог рассчитать маршрут. Попробуйте чуть позже.")
            }
            return connection.inputStream.bufferedReader().use { parseRoute(JSONObject(it.readText())) }
        } catch (error: RouteException) {
            throw error
        } catch (_: SocketTimeoutException) {
            throw RouteException("Сервис маршрутов не ответил. Попробуйте ещё раз.")
        } catch (_: IOException) {
            throw RouteException("Не удалось подключиться. Проверьте интернет и повторите.")
        } catch (_: JSONException) {
            throw RouteException("Сервис маршрутов вернул неполные данные. Попробуйте ещё раз.")
        } finally {
            connection.disconnect()
        }
    }

    private fun parseRoute(response: JSONObject): GuideRoute {
        val features = response.getJSONArray("features")
        val track = (0 until features.length()).firstNotNullOfOrNull { index ->
            val feature = features.getJSONObject(index)
            feature.takeIf { it.optJSONObject("geometry")?.optString("type") == "LineString" }
        } ?: throw RouteException("Маршрут не найден. Попробуйте изменить старт.")

        val positions = track.getJSONObject("geometry").getJSONArray("coordinates")
        val points = List(positions.length()) { index ->
            val position = positions.getJSONArray(index)
            MapPoint(latitude = position.getDouble(1), longitude = position.getDouble(0))
        }
        val properties = track.getJSONObject("properties")
        val meters = properties.getDouble("track-length")
        val seconds = properties.getDouble("total-time")
        if (points.size < 2 || !meters.isFinite() || !seconds.isFinite() || meters <= 0 || seconds <= 0) {
            throw RouteException("Точки старта и финиша слишком близко. Попробуйте изменить старт.")
        }
        return GuideRoute(points, meters, seconds)
    }
}
