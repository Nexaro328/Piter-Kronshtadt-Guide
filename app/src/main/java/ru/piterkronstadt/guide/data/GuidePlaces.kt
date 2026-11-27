package ru.piterkronstadt.guide.data

data class MapPoint(val latitude: Double, val longitude: Double)

enum class GuideArea(val label: String, val center: MapPoint, val zoom: Double) {
    PETERSBURG("Санкт-Петербург", MapPoint(59.9372, 30.3112), 13.7),
    KRONSTADT("Кронштадт", MapPoint(59.9897, 29.7777), 14.1),
}

data class Place(
    val id: String,
    val name: String,
    val shortName: String,
    val area: GuideArea,
    val address: String,
    val description: String,
    val point: MapPoint,
)

// These are map markers. The router snaps each point to its road or footpath network.
val guidePlaces = listOf(
    Place(
        id = "palace-square",
        name = "Дворцовая площадь",
        shortName = "Дворцовая",
        area = GuideArea.PETERSBURG,
        address = "Дворцовая площадь",
        description = "Площадь перед Зимним дворцом с Александровской колонной в центре.",
        point = MapPoint(59.9398, 30.3146),
    ),
    Place(
        id = "saint-isaacs-cathedral",
        name = "Исаакиевский собор",
        shortName = "Исаакиевский",
        area = GuideArea.PETERSBURG,
        address = "Исаакиевская площадь, 4",
        description = "Собор с мозаиками, монументальным куполом и смотровой площадкой на колоннаде.",
        point = MapPoint(59.9344057, 30.3062299),
    ),
    Place(
        id = "naval-cathedral",
        name = "Морской Никольский собор",
        shortName = "Морской собор",
        area = GuideArea.KRONSTADT,
        address = "Якорная площадь, 1",
        description = "Собор на Якорной площади, посвящённый памяти российских моряков.",
        point = MapPoint(59.9911, 29.7781),
    ),
    Place(
        id = "kronstadt-summer-garden",
        name = "Летний сад",
        shortName = "Летний сад",
        area = GuideArea.KRONSTADT,
        address = "Петровская улица",
        description = "Исторический сад Кронштадта. Его главная аллея проходит по линии первой улицы города.",
        point = MapPoint(59.987506, 29.776821),
    ),
)
