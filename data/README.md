# Данные о достопримечательностях

Приложение использует [десять встроенных записей](../app/src/main/java/ru/piterkronstadt/guide/data/GuidePlaces.kt). Координаты обозначают места для отображения на карте. Маршрутизатор привязывает их к доступной дорожной или пешеходной сети.

| Место | Источник | Дата сверки |
| --- | --- | --- |
| Дворцовая площадь | [Visit Petersburg](https://visit-petersburg.ru/leisure/places/tp-196893-dvortsovaya-ploshchad/) | 27.11.2026 |
| Исаакиевский собор | [Государственный музей «Исаакиевский собор»](https://www.cathedral.ru/ru/visitors/directions), [координаты колоннады](https://www.tourister.ru/world/europe/russia/city/saint_petersburg/viewpoints/44096) | 27.11.2026 |
| Морской Никольский собор | [Музей истории Кронштадта](https://special.visitkronshtadt.ru/morskoy_sobor) | 27.11.2026 |
| Летний сад | [Музей истории Кронштадта](https://visitkronshtadt.ru/sad), [координаты контрольной точки в саду](https://www.runcity.org/ru/events/kronshtadt2018/routes/cp908/) | 27.11.2026 |
| Медный всадник | [Visit Petersburg](https://visit-petersburg.ru/leisure/places/tp-194718-mednyy-vsadnik/), [координаты](https://www.russian-goldenring.ru/sights/3603/) | 28.11.2026 |
| Казанский собор | [Паломническая энциклопедия](https://azbyka.ru/palomnik/Казанский_собор), [координаты](https://experience.tripster.ru/sights/9014-kazanskij-sobor/) | 28.11.2026 |
| Петровский парк | [Музей истории Кронштадта](https://www.visitkronshtadt.ru/petrpark), [координаты](https://tur-ray.ru/kronshtadt-attractions.html) | 28.11.2026 |
| Гостиный двор | [Адрес и координаты](https://www.tourister.ru/world/europe/russia/city/kronshtadt/placeofinterest/28660) | 28.11.2026 |
| Музей истории религии | [Культура.РФ](https://www.culture.ru/institutes/10348/gosudarstvennyi-muzei-istorii-religii), [координаты](https://www.tourister.ru/world/europe/russia/city/saint_petersburg/museum/12527) | 30.11.2026 |
| Музей истории Кронштадта | [Музей истории Кронштадта](https://visitkronshtadt.ru/muzey-istorii-kronshtadta-yakornaya-ploschad-2a), [координаты](https://tripse.ru/excursions/russia/kronshtadt/sight-muzei-istorii-kronshtadta-4674) | 30.11.2026 |

Требования к полному каталогу описаны в документе 02, а перенос в Room — в документе 03 из папки [docs](../docs).


## Районы и тематические места

Проверено 3 декабря 2026 года. Координаты 16 новых объектов получены из OpenStreetMap, ссылки на объекты указаны в `GuidePlaces.kt`. Принадлежность 26 мест к районам вычисляется по контурам OpenStreetMap из `app/src/main/assets/spb-districts.geojson`. Источники границ и условия использования приведены в [заметке о транспорте и районах](../docs/transport-and-districts.md).
