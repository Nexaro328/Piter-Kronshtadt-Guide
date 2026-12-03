package ru.piterkronstadt.guide.data

import android.content.Context
import android.os.SystemClock
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

enum class TravelMode(val label: String, val profile: String?) {
    WALKING("Пешком", "hiking-beta"),
    DRIVING("На машине", "car-fast"),
    TRANSIT("Общественный транспорт", null),
}

data class GuideRoute(
    val line: List<MapPoint>,
    val meters: Double,
    val seconds: Double,
    val offline: Boolean = false,
    val offRoadMeters: Int = 0,
    val startGapMeters: Int = 0,
)

class RouteException(message: String, val noRoute: Boolean = false) : IOException(message)

object RouteClient {
    private val requestLock = Mutex()
    private var lastRequest = -1_000L
    private var retryAfter = 0L
    private data class Key(val points: List<MapPoint>, val mode: TravelMode)
    private data class Entry(val route: GuideRoute, val expiresAt: Long)
    private val cache = object : android.util.LruCache<Key, Entry>(100_000) {
        override fun sizeOf(key: Key, value: Entry) = 256 + value.route.line.size
    }

    suspend fun load(context: Context, points: List<MapPoint>, mode: TravelMode): GuideRoute =
        withContext(Dispatchers.IO) {
            requestLock.withLock {
                val key = Key(points.toList(), mode)
                val now = SystemClock.elapsedRealtime()
                cache.get(key)?.let { entry ->
                    if (entry.expiresAt > now) return@withLock entry.route
                    cache.remove(key)
                }
                require(points.size >= 2 && mode != TravelMode.TRANSIT)
                val result = if (key.points.all(OfflineRouter::covers)) {
                    try {
                        OfflineRouter.load(context.applicationContext, key.points, mode)
                    } catch (error: RouteException) {
                        if (error.noRoute) throw error
                        try {
                            requestOnline(key)
                        } catch (remote: RouteException) {
                            if (remote.noRoute) throw remote
                            throw error
                        }
                    }
                } else {
                    requestOnline(key)
                }
                cache.put(key, Entry(result, SystemClock.elapsedRealtime() + 30 * 60_000L))
                result
            }
        }

    private suspend fun requestOnline(key: Key): GuideRoute {
        val now = SystemClock.elapsedRealtime()
        if (now < retryAfter) throw RouteException("Сервис маршрутов занят. Попробуйте чуть позже.")
        delay((1_000 - (now - lastRequest)).coerceAtLeast(0))
        currentCoroutineContext().ensureActive()
        lastRequest = SystemClock.elapsedRealtime()
        return request(key.points, key.mode)
    }

    private fun request(points: List<MapPoint>, mode: TravelMode): GuideRoute {
        require(points.size >= 2)
        val coordinates = points.joinToString("%7C") { "${it.longitude},${it.latitude}" }
        val url = URL(
            "https://brouter.de/brouter?lonlats=$coordinates" +
                "&profile=${requireNotNull(mode.profile)}&alternativeidx=0&format=geojson",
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
                val seconds = connection.getHeaderField("Retry-After")?.toLongOrNull()?.coerceIn(1, 3600) ?: 30L
                retryAfter = SystemClock.elapsedRealtime() + seconds * 1000
                throw RouteException("Сервис маршрутов занят. Попробуйте чуть позже.")
            }
            if (status !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readLine().orEmpty() }.orEmpty()
                if (error.contains("island", ignoreCase = true) ||
                    error.contains("no track", ignoreCase = true) ||
                    error.contains("not mapped", ignoreCase = true)
                ) {
                    throw RouteException("Маршрут не найден. Измените остановки или способ передвижения.", noRoute = true)
                }
                throw RouteException("Сервис не смог рассчитать маршрут. Попробуйте чуть позже.")
            }
            return connection.inputStream.bufferedReader().use { parseRoute(JSONObject(it.readLimitedResponse())) }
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
        } ?: throw RouteException("Маршрут не найден. Попробуйте изменить остановки.", noRoute = true)

        val positions = track.getJSONObject("geometry").getJSONArray("coordinates")
        val points = List(positions.length()) { index ->
            val position = positions.getJSONArray(index)
            MapPoint(latitude = position.getDouble(1), longitude = position.getDouble(0))
        }
        val properties = track.getJSONObject("properties")
        val meters = properties.getDouble("track-length")
        val seconds = properties.getDouble("total-time")
        if (points.size < 2 || !meters.isFinite() || !seconds.isFinite() || meters <= 0 || seconds <= 0) {
            throw RouteException("Старт и остановки слишком близко. Попробуйте изменить маршрут.", noRoute = true)
        }
        return GuideRoute(points, meters, seconds)
    }
}

internal fun java.io.Reader.readLimitedResponse(maxChars: Int = 6_000_000): String {
    val buffer = CharArray(8192)
    val result = StringBuilder()
    while (true) {
        val count = read(buffer)
        if (count < 0) return result.toString()
        if (result.length + count > maxChars) throw RouteException("Ответ сервиса маршрутов слишком большой.")
        result.append(buffer, 0, count)
    }
}
