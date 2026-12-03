# Данные о достопримечательностях

Приложение использует [каталог из 103 записей](../app/src/main/assets/catalog.json). Координаты обозначают места для отображения на карте. Маршрутизатор привязывает их к доступной дорожной или пешеходной сети.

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

Проверено 3 декабря 2026 года. Координаты 16 новых объектов получены из OpenStreetMap, ссылки на объекты указаны в `catalog.json`. Принадлежность 26 мест к районам вычисляется по контурам OpenStreetMap из `app/src/main/assets/spb-districts.geojson`. Источники границ и условия использования приведены в [заметке о транспорте и районах](../docs/transport-and-districts.md).

## Ленинградская область и Room

Каталог содержит 103 объекта, включая 77 новых мест в Выборге, Гатчине, Приозерске, Шлиссельбурге, Старой Ладоге, Тихвине, Ивангороде, Кингисеппе, Лодейном Поле, Сосновом Бору и Всеволожске. Карточка показывает категорию, регион, населённый пункт, район, адрес или местность и оценку длительности осмотра. Данные сверены 3 декабря 2026 года. Координаты и названия областных объектов получены из OpenStreetMap через Overpass. У каждой записи есть ссылка на исходный объект. Когда официальный источник опубликован, он указан отдельно. Адрес без номера дома означает местность или улицу, известную по источнику. Координаты парков и крепостей могут обозначать центр объекта, поэтому перед поездкой уточните вход. Данные OpenStreetMap предоставлены по ODbL с атрибуцией © OpenStreetMap contributors. [Лицензия](https://www.openstreetmap.org/copyright) · [Туристические объекты области](https://lenoblinvest.ru/o-regione/turisticheskij-potencial-leningradskoj-oblasti/)

Фотоссылки ведут на страницы Wikimedia Commons с авторством и лицензией. Файлы фотографий в APK не включены. Отсутствующие фото, часы и цены остаются пустыми. Проверенные условия посещения внесены для части объектов. [Режим работы музея «Гатчина»](https://gatchinapalace.ru/visitors/schedule.php) · [Билеты музея «Гатчина»](https://gatchinapalace.ru/visitors/admission_fee/) · [Крепость Орешек](https://spbmuseum.ru/themuseum/museum_complex/oreshek_fortress/?SHOWALL_1=1) · [Андерсенград и «Белые пески»](https://www.andersengrad.info/)

Room заполняется из [catalog.json](../app/src/main/assets/catalog.json) при первом запуске. Каталог и готовые последовательности остановок доступны офлайн. Для подложки карты, внешних фотографий и расчёта пути требуется сеть. Избранное и сохранённые готовые маршруты читаются и записываются через Room и доступны после перезапуска.

Для расширения добавьте записи в нужные массивы `regions`, `districts`, `settlements`, `categories`, `places` и `routes`. Сохраняйте идентификаторы существующих объектов и маршрутов, чтобы ссылки в пользовательских данных оставались действительными. Увеличьте верхнеуровневый `version` при изменении поставляемого каталога. Импорт применяет дополнения и обновления одной транзакцией. Снятие записи из JSON само по себе её из существующей базы не удаляет. Номер схемы Room изменяется отдельно при структурных миграциях.

### Проверенная доступность

Объект может содержать `visitInfo` с подтверждённым типом входа и графиком. Для графика используются календарные даты начала и окончания действия, дни недели и время в минутах от полуночи по Москве. Графики дворцов и Дворцового парка в Гатчине внесены для части декабря 2026 года. Праздничные даты за пределами этого периода в фильтр не попадают. Платность дворцов и свободный вход на территорию Андерсенграда и «Белых песков» сверены по официальным источникам.

[Расписание ГМЗ «Гатчина»](https://gatchinapalace.ru/visitors/schedule.php) · [Билеты ГМЗ «Гатчина»](https://gatchinapalace.ru/visitors/admission_fee/) · [Сосновоборский парк](https://www.andersengrad.info/)
