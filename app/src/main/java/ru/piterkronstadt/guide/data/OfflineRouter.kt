package ru.piterkronstadt.guide.data

import android.content.Context
import btools.router.OsmNodeNamed
import btools.router.RoutingContext
import btools.router.RoutingEngine
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.floor
import kotlin.math.roundToInt

internal object OfflineRouter {
    private const val ASSETS = "brouter"
    private const val DATA_VERSION = "2026-12-03"
    private val tiles = setOf("E25_N55", "E25_N60", "E30_N55", "E30_N60")

    fun covers(point: MapPoint): Boolean {
        if (point.latitude !in 55.0..<65.0 || point.longitude !in 25.0..<35.0) return false
        val longitude = floor(point.longitude / 5).toInt() * 5
        val latitude = floor(point.latitude / 5).toInt() * 5
        return "E${longitude}_N$latitude" in tiles
    }

    suspend fun load(context: Context, points: List<MapPoint>, mode: TravelMode): GuideRoute {
        val root = File(context.noBackupFilesDir, "routing/$DATA_VERSION")
        val profile = when (mode) {
            TravelMode.WALKING -> "hiking-mountain"
            TravelMode.DRIVING -> "car-fast"
            TravelMode.TRANSIT -> error("Transit requires a timetable")
        }
        try {
            install(context, root, "profiles/lookups.dat")
            install(context, root, "profiles/$profile.brf")
            tiles.forEach { install(context, root, "segments/$it.rd5") }
        } catch (_: IOException) {
            throw RouteException("Не удалось открыть офлайн-данные. Проверьте свободное место на устройстве.")
        }
        val waypoints = points.mapIndexed { index, point ->
            OsmNodeNamed().apply {
                name = (index + 1).toString()
                ilat = ((point.latitude + 90) * 1_000_000).roundToInt()
                ilon = ((point.longitude + 180) * 1_000_000).roundToInt()
            }
        }
        val settings = RoutingContext().apply {
            localFunction = File(root, "profiles/$profile.brf").absolutePath
            memoryclass = 32
        }
        return suspendCancellableCoroutine { continuation ->
            if (!continuation.isActive) return@suspendCancellableCoroutine
            try {
                val engine = RoutingEngine(null, null, File(root, "segments"), waypoints, settings)
                engine.quite = true
                continuation.invokeOnCancellation { engine.terminate() }
                engine.doRun(15_000)
                val track = engine.foundTrack
                if (track == null || track.nodes.size < 2 || track.distance <= 0 || track.totalSeconds <= 0) {
                    val details = engine.errorMessage.orEmpty()
                    val noPath = details.contains("island", ignoreCase = true) ||
                        details.contains("no track", ignoreCase = true) ||
                        details.contains("not mapped", ignoreCase = true) ||
                        (track != null && details.isEmpty())
                    val message = if (noPath) "Дорожный маршрут не найден. Проверьте точки и доступность прохода."
                        else "Офлайн-карта не смогла рассчитать этот маршрут."
                    throw RouteException(message, noRoute = noPath)
                }
                val line = track.nodes.map { MapPoint(it.iLat / 1_000_000.0 - 90, it.iLon / 1_000_000.0 - 180) }
                val offRoadMeters = track.nodes.indices.maxOf { index ->
                    track.getMatchedWaypoint(index)?.radius ?: 0.0
                }.roundToInt()
                continuation.resume(
                    GuideRoute(
                        line = line,
                        meters = track.distance.toDouble(),
                        seconds = track.totalSeconds.toDouble(),
                        offline = true,
                        offRoadMeters = offRoadMeters,
                        startGapMeters = track.getMatchedWaypoint(0)?.radius?.roundToInt() ?: 0,
                    ),
                )
            } catch (error: CancellationException) {
                continuation.cancel(error)
            } catch (error: Exception) {
                continuation.resumeWithException(
                    if (error is RouteException) error else RouteException("Не удалось построить маршрут по офлайн-карте."),
                )
            }
        }
    }

    private fun install(context: Context, root: File, path: String) {
        val destination = File(root, path)
        if (destination.isFile) return
        val directory = requireNotNull(destination.parentFile)
        directory.mkdirs()
        val temporary = File.createTempFile("routing-", ".tmp", directory)
        try {
            context.assets.open("$ASSETS/$path").use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            if (!temporary.renameTo(destination)) throw IOException("Cannot install routing data")
        } finally {
            temporary.delete()
        }
    }
}
