package ru.piterkronstadt.guide.data

data class Place(
    val id: String,
    val name: String,
    val area: String,
    val address: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
)

// Coordinates are sample map points for the prototype.
val testPlaces = listOf(
    Place(
        id = "palace-square",
        name = "Дворцовая площадь",
        area = "Санкт-Петербург",
        address = "Дворцовая площадь",
        description = "Площадь перед Зимним дворцом с Александровской колонной в центре.",
        latitude = 59.9398,
        longitude = 30.3146,
    ),
    Place(
        id = "naval-cathedral",
        name = "Морской Никольский собор",
        area = "Кронштадт",
        address = "Якорная площадь, 1",
        description = "Собор на Якорной площади, посвящённый памяти российских моряков.",
        latitude = 59.9911,
        longitude = 29.7781,
    ),
)
