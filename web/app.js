import {GuideMap} from './map.js';
import {planWalk,weatherOptions,ageOptions,durationOptions,defaultPreferences,distance,duration,length,samePoint} from './planner.js';

const $ = selector => document.querySelector(selector);
const icons = {
  search:'<circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 4 4"/>',
  settings:'<circle cx="12" cy="12" r="3"/><path d="M12 2v3m0 14v3M2 12h3m14 0h3M5 5l2 2m10 10 2 2M5 19l2-2M17 7l2-2"/><circle cx="12" cy="12" r="7"/>',
  layers:'<path d="m3 8 9-5 9 5-9 5-9-5Zm0 5 9 5 9-5M3 18l9 5 9-5"/>',
  locate:'<circle cx="12" cy="12" r="7"/><circle cx="12" cy="12" r="2"/><path d="M12 2v3m0 14v3M2 12h3m14 0h3"/>',
  pin:'<path d="M19 9c0 5-7 12-7 12S5 14 5 9a7 7 0 1 1 14 0Z"/><circle cx="12" cy="9" r="2"/>',
  route:'<circle cx="5" cy="5" r="2"/><circle cx="19" cy="19" r="2"/><path d="M8 5h9a3 3 0 0 1 0 6H7a4 4 0 0 0 0 8h9"/>',
  places:'<circle cx="12" cy="12" r="9"/><path d="M12 11v6m0-10h.01"/>',
  heart:'<path d="M12 20 4 12a5 5 0 0 1 8-6 5 5 0 0 1 8 6Z"/>',
  heartFill:'<path fill="currentColor" d="M12 20 4 12a5 5 0 0 1 8-6 5 5 0 0 1 8 6Z"/>',
  close:'<path d="m6 6 12 12M18 6 6 18"/>',
  swap:'<path d="M8 20V4m-4 4 4-4 4 4m4-4v16m-4-4 4 4 4-4"/>',
};
const icon = name => '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'+icons[name]+'</svg>';
document.querySelectorAll('[data-icon]').forEach(element=>element.insertAdjacentHTML('afterbegin',icon(element.dataset.icon)));
const escape = text => String(text ?? '').replace(/[&<>"']/g,char=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'})[char]);
const external = value => {
  try { const url=new URL(value); return ['https:','http:'].includes(url.protocol) ? url.href : ''; }
  catch { return ''; }
};
const link = (url,text) => url ? '<a href="'+escape(url)+'" target="_blank" rel="noopener noreferrer">'+escape(text)+'</a>' : '';
const read = (key,fallback) => {
  try { return JSON.parse(localStorage.getItem('nevsky:'+key)) ?? fallback; }
  catch { return fallback; }
};
const save = (key,value) => {
  try { localStorage.setItem('nevsky:'+key,JSON.stringify(value)); } catch {}
};
const gps = {label:'Моё местоположение',point:null};
const modes = {walk:'Пешком',car:'Авто',transit:'Транспорт'};
const themes = {HISTORY:'Исторические',ARCHITECTURE:'Архитектурные',CULTURE:'Культурные',MUSEUM:'Музейные',PARK:'Парковые',FAMILY:'Семейные',MILITARY:'Военно-исторические',OVERVIEW:'Обзорные'};
const mapStyles = {system:'Карта как в системе',liberty:'Подробная карта',positron:'Светлая карта',dark:'Тёмная карта',bright:'Контрастная карта'};
const appearances = {system:'Как в системе',light:'Светлая',dark:'Тёмная'};
const transitKinds = {WALK:['Пешком','#526479'],SUBWAY:['Метро','#9b2455'],BUS:['Автобус','#245da3'],
  TRAM:['Трамвай','#953d24'],TROLLEYBUS:['Троллейбус','#6a4d9c'],RAIL:['Поезд','#28694c']};
const routerCache = new Map();
const systemTheme = matchMedia('(prefers-color-scheme: dark)');
let map;
const state = {
  tab:'map',panel:'place',selected:'palace-square',query:'',filters:{},favoriteTab:'places',
  favorites:read('places',[]),saved:read('routes',[]),drafts:read('drafts',{}),area:'petersburg',
  trip:{from:gps,to:null,mode:'walk'},walk:{from:gps,mode:'walk'},
  preferences:read('preferences',defaultPreferences), appearance:read('appearance','system'),
  style:read('map-style','system'), boundaries:read('boundaries',false),
  route:null,options:[],chosen:0,expanded:false,status:'',error:false,external:'',ferry:false,busy:false,pick:null,
};

const catalog = await fetch('/catalog.json').then(response=>{
  if (!response.ok) throw new Error('Каталог недоступен');
  return response.json();
}).catch(error=>{
  $('#panel').textContent=error.message+'. Запустите Start-Nevsky-Course.cmd.';
  throw error;
});
const boundaries = await fetch('/districts.geojson').then(response=>response.json()).then(data=>data.features).catch(()=>[]);
const lookup = items => Object.fromEntries(items.map(item=>[item.id,item]));
const areas = lookup(catalog.settlements), regions=lookup(catalog.regions);
const districts=lookup(catalog.districts), categories=lookup(catalog.categories);
const normalize = value => String(value ?? '').toLowerCase().replaceAll('ё','е');
const places = catalog.places.map(place=>{
  const area=areas[place.settlementId], category=categories[place.categoryId]?.name, district=districts[place.districtId]?.name;
  return {...place,area,category,district,point:[place.longitude,place.latitude],region:regions[area.regionId].name,
    search:normalize([place.name,place.shortName,place.address,area.name,regions[area.regionId].name,district,category].join(' '))};
});
const byId=lookup(places);
const routes=catalog.routes.map(route=>({...route,places:route.stops.map(id=>byId[id]).filter(Boolean)}));
const byRoute=lookup(routes);
const asEndpoint = place => ({label:place.name,point:place.point});
const fallBackStart = () => state.panel==='trip' ? state.trip : state.walk;
const activePoint = endpoint => endpoint ? endpoint.point ?? state.device : null;
const scopeKey = () => state.filters.districts?.length ? 'districts:'+state.filters.districts.slice().sort().join(',') : state.area;
const currentStops = () => (state.drafts[scopeKey()] ?? initialStops()).map(id=>byId[id]).filter(Boolean);
const visibleStops = () => currentStops().filter(place=>!samePoint(place.point,activePoint(state.walk.from)));

function initialStops() {
  const available=walkPlaces();
  const ids=new Set(available.map(place=>place.id));
  const suggested=routes.find(route=>route.settlementId===state.area&&route.isDefault)?.stops.filter(id=>ids.has(id)) ?? [];
  return suggested.length ? suggested : available.slice(0,4).map(place=>place.id);
}

function setStops(ids) {
  state.drafts[scopeKey()]=[...new Set(ids)];
  save('drafts',state.drafts);
}

function openAt(place) {
  clearRoute();
  state.selected=place.id;
  state.placeExpanded=false;
  state.resetScroll=true;
  state.tab='map';
  state.panel='place';
  expandSheet(true);
  state.query='';
  $('#search').value='';
  render();
  map.focus(place.point,15);
}

function openPanel(panel, place) {
  if (state.panel!==panel || place) { clearRoute(); state.resetScroll=true; }
  state.tab='map';
  state.panel=panel;
  expandSheet(true);
  if (place) state.trip.to=asEndpoint(place);
  state.query='';
  $('#search').value='';
  render();
}

function clearRoute() {
  state.request?.abort();
  state.request=null;
  Object.assign(state,{route:null,options:[],chosen:0,expanded:false,status:'',error:false,external:'',busy:false});
}

function searchPlaces(query, filters={}) {
  const words=normalize(query).trim().split(/\s+/).filter(Boolean);
  return places.filter(place=>
    words.every(word=>place.search.includes(word)) &&
    (!filters.region || place.area.regionId===filters.region) &&
    (!filters.area || place.settlementId===filters.area) &&
    (!filters.districts?.length || filters.districts.includes(place.districtId)) &&
    (!filters.category || place.categoryId===filters.category) &&
    (!filters.theme || place.themes.includes(filters.theme)) &&
    (!filters.shelter || place.covered===(filters.shelter==='in')) &&
    (!filters.admission || place.visitInfo?.admission===filters.admission) &&
    (!filters.minutes || place.visitMinutes<=Number(filters.minutes)) &&
    (!filters.radius || (state.device && distance(place.point,state.device)<=Number(filters.radius)*1000)) &&
    (!filters.visit || admitsAt(place.visitInfo,filters.visit))
  );
}

function admitsAt(info,time) {
  if (!info) return false;
  const day=Number(time.slice(0,10).replaceAll('-',''));
  const hour=Number(time.slice(11,13))*60+Number(time.slice(14,16));
  const week=new Date(time.slice(0,10)+'T12:00:00Z');
  return day>=info.fromDate && day<=info.throughDate && info.days.includes(week.getUTCDay()+1) &&
    hour>=info.opens && hour<info.lastEntry;
}

function walkPlaces() {
  return searchPlaces('',state.filters).filter(place=>state.filters.districts?.length || place.settlementId===state.area);
}

const button = (text,action,options={}) =>
  '<button type="button" class="'+(options.class??'')+'" data-action="'+action+'"'+
  (options.id!==undefined ? ' data-id="'+escape(options.id)+'"' : '')+
  (options.pressed!==undefined ? ' aria-pressed="'+options.pressed+'"' : '')+
  (options.disabled ? ' disabled' : '')+
  (options.label ? ' aria-label="'+escape(options.label)+'" title="'+escape(options.label)+'"' : '')+
  '>'+(options.icon ? icon(options.icon) : '')+escape(text)+'</button>';
const actions = content => '<div class="panel-actions">'+content+'</div>';
const body = content => '<div class="panel-body">'+content+'</div>';
const chip = (text,action,id,pressed) => button(text,action,{class:'chip',id,pressed});
const toolbar = content => '<div class="toolbar">'+content+'</div>';

function placeResult(place,action='open-place') {
  return '<button class="result" type="button" data-action="'+action+'" data-id="'+escape(place.id)+'"><strong>'+escape(place.name)+
    '</strong><span class="small muted">'+escape(place.area.name+' · '+place.category)+'</span><span class="small">'+escape(place.address)+'</span></button>';
}

function photo(place) {
  if (!place.photoUrl) return '';
  const origin=external(place.photoUrl);
  const marker='/wiki/File:';
  if (!origin.includes(marker)) return '';
  const title=origin.split(marker)[1];
  return '<img class="place-photo" src="https://commons.wikimedia.org/wiki/Special:FilePath/'+escape(title)+
    '?width=650" alt="'+escape(place.name)+'" loading="lazy" referrerpolicy="no-referrer">';
}

function placePanel(place) {
  if (!place) return body('<h1>Выберите место</h1><p class="muted">Нажмите на метку или найдите место в каталоге.</p>')+
    actions(button('Спланировать прогулку','open-walk',{class:'primary'}));
  const favorite=state.favorites.includes(place.id);
  const info=(place.hours ? '<p class="small"><strong>Часы работы</strong> · '+escape(place.hours)+'</p>' : '')+
    (place.price ? '<p class="small"><strong>Стоимость</strong> · '+escape(place.price)+'</p>' : '');
  const already=currentStops().some(stop=>stop.id===place.id);
  const coordinates=state.device ? '<p class="small muted">GPS '+state.device[1].toFixed(5)+' / '+state.device[0].toFixed(5)+
    ' · по прямой '+length(distance(place.point,state.device))+'</p>' : '';
  return body('<div class="heading-row"><h1>'+escape(place.name)+'</h1>'+
    button('','favorite-place',{icon:favorite?'heartFill':'heart',class:'icon-button',id:place.id,label:favorite?'Убрать из избранного':'Добавить в избранное'})+
    '</div><p class="muted">'+escape(place.category)+' · ≈ '+duration(place.visitMinutes)+' на осмотр</p>'+
    '<p>'+escape(place.address)+'</p>'+photo(place)+
    place.description.split(/\n+/).filter(Boolean).map(text=>'<p>'+escape(text)+'</p>').join('')+info+
    '<details'+(state.placeExpanded?' open':'')+'><summary>Подробности</summary><p class="small muted">'+
    escape([place.region,place.area.name!==place.region?place.area.name:null,place.district].filter(Boolean).join(' · '))+'</p>'+
    coordinates+'<div class="inline">'+button(already?'В прогулке':'Добавить в прогулку','add-place',{id:place.id,disabled:already})+
    link(navigatorLink(null,place.point),'Открыть в навигаторе')+
    link(external(place.officialSource||place.source),'Источник')+link(external(place.photoUrl),'Фото и лицензия')+
    '</div></details>')+actions(button('Маршрут сюда','open-trip',{id:place.id,class:'primary'})+
    button('Спланировать прогулку','open-walk',{class:'quiet'}));
}

function endpoint(field, label) {
  return '<button class="endpoint" type="button" data-action="endpoint" data-id="'+field+'"><small>'+
    (field==='from'?'Откуда':'Куда')+'</small><strong>'+escape(label)+'</strong></button>';
}

function routeStatus() {
  let top=state.status;
  if (state.route) top=length(state.route.meters)+' · ≈ '+duration(Math.max(1,Math.round(state.route.seconds/60)))+
    (state.route.offline?' · Офлайн':state.route.legs?'':' · BRouter');
  const gap=state.route?.gap>150
    ? '<p class="small">До дорожной сети от одной из точек '+length(state.route.gap)+'. Этот участок не рассчитан.</p>' : '';
  const ferry=state.ferry ? '<p class="small">К крепости Орешек нужна отдельная переправа. Уточните её работу перед поездкой.</p>' : '';
  if (!top&&!state.external&&!gap&&!ferry) return '';
  return '<div class="status'+(state.error?' error':'')+'" role="status">'+escape(top)+gap+ferry+
    (state.external?'<a class="button" target="_blank" rel="noopener noreferrer" href="'+escape(state.external)+'">Открыть в Яндекс Картах</a>':'')+
    (state.error&&fallBackStart().from.point===null?button('Выбрать старт на карте','pick-map',{class:'quiet',id:'from'}):'')+'</div>';
}

function tourOptions() {
  if (!state.options.length) return '';
  return '<h2>Варианты прогулки · '+state.options.length+'</h2><div class="stack">'+state.options.map((option,i)=>{
    const selected=i===state.chosen;
    const time=option.timing;
    const detail=selected&&state.expanded ? '<div class="option-detail"><h3>'+escape(option.title)+'</h3>'+
      '<p class="small">'+modes[state.walk.mode]+' · В пути '+duration(time.movement)+' · Осмотр '+duration(time.visits)+
      (time.pauses?' · Паузы '+duration(time.pauses):'')+'</p><ol>'+
      option.stops.map(place=>'<li>'+escape(place.name)+'</li>').join('')+'</ol><p class="small">'+escape(option.benefits.join(' '))+'</p></div>' : '';
    return '<div><button class="option" data-action="tour-option" data-id="'+i+'" aria-pressed="'+selected+'" aria-expanded="'+(selected&&state.expanded)+'">'+
      escape(option.labels.join(' · ')||option.title)+'<span>'+duration(time.total)+' · '+length(option.meters)+' · остановок: '+option.stops.length+
      '</span></button>'+detail+'</div>';
  }).join('')+'</div>';
}

function transitDetails() {
  if (!state.route?.legs) return '';
  return '<h2>Этапы поездки</h2><p class="small muted">Пересадок: '+state.route.transfers+
    (state.route.waitMinutes!==null?' · ожидание '+duration(state.route.waitMinutes):'')+'</p>'+
    state.route.legs.map(leg=>'<div class="status"><strong>'+escape([leg.label,leg.number].filter(Boolean).join(' '))+'</strong>'+
      '<p class="small">'+escape([leg.from,leg.to].filter(Boolean).join(' → '))+'</p><p class="small">'+
      escape([clock(leg.start)+'–'+clock(leg.end),leg.headsign,leg.realtime?'По данным реального времени':null].filter(Boolean).join(' · '))+
      '</p></div>').join('');
}
const clock = time => new Intl.DateTimeFormat('ru-RU',{hour:'2-digit',minute:'2-digit',timeZone:'Europe/Moscow'}).format(time);

function plannerPanel() {
  const trip=state.panel==='trip';
  const form=fallBackStart();
  const stops=visibleStops();
  const choices=(trip?Object.keys(modes):['walk','car']).map(mode=>chip(modes[mode],'mode',mode,mode===form.mode)).join('');
  const territory=state.filters.districts?.length ? state.filters.districts.map(id=>districts[id]?.name).filter(Boolean).join(', ') : areas[state.area].name;
  const options=trip?transitDetails():tourOptions();
  return body(options+'<h1>'+(trip?'Маршрут к месту':'План прогулки')+'</h1>'+
    (trip?'':button(territory,'filters',{class:'quiet'}))+
    '<div class="endpoint-row"><div class="stack">'+endpoint('from',form.from.label)+
    (trip?endpoint('to',form.to?.label??'Выбрать место'):'')+'</div>'+
    (trip?button('','swap',{icon:'swap',class:'icon-button',label:'Поменять точки местами',disabled:!form.to}):'')+
    '</div><div class="mode-row">'+choices+'</div>'+
    (trip?'':'<button class="stop-preview" type="button" data-action="stops"><strong>Остановки ('+stops.length+
      ')</strong><span class="small muted">'+escape(stops.map((place,i)=>(i+1)+'. '+place.shortName).join(' · ')||'Добавьте места')+'</span></button>'))+
    actions(routeStatus()+
    (trip?'':button('Параметры прогулки · '+weatherOptions[state.preferences.weather][0]+' · '+state.preferences.groupSize+' чел. · '+
      duration(state.preferences.availableMinutes),'preferences',{disabled:state.busy}))+
    button(state.busy?'Строим маршрут…':state.route?'Перестроить маршрут':trip?'Построить маршрут':'Построить прогулку','build',
      {class:'primary',disabled:state.busy||(trip?!form.to:!stops.length)}));
}


function tourResult(tour) {
  const saved=state.saved.includes(tour.id);
  return '<div class="result-row"><button class="result" type="button" data-action="open-tour" data-id="'+escape(tour.id)+'"><strong>'+
    escape(tour.title)+'</strong><span class="small muted">'+escape(areas[tour.settlementId].name)+' · остановок: '+tour.places.length+
    '</span></button>'+button('','save-tour',{class:'icon-button',icon:saved?'heartFill':'heart',id:tour.id,
    label:saved?'Убрать сохранённый маршрут':'Сохранить маршрут'})+'</div>';
}

function library() {
  const headings={routes:'Маршруты',places:'Места',favorites:'Избранное'};
  const favorites=state.tab==='favorites';
  const search=searchPlaces(state.query,state.filters);
  let title=state.tab==='map'?'Места':headings[state.tab];
  let header='', rows=[], empty='Места не найдены';
  if (state.tab==='routes') {
    header=toolbar(button('Спланировать прогулку','open-walk')+button('Маршрут между точками','open-trip'));
    rows=[...routes].sort((a,b)=>Number(state.saved.includes(b.id))-Number(state.saved.includes(a.id))).map(tourResult);
  } else if (favorites) {
    header=toolbar(chip('Места','favorite-tab','places',state.favoriteTab==='places')+
      chip('Маршруты','favorite-tab','routes',state.favoriteTab==='routes'));
    if (state.favoriteTab==='routes') {
      rows=routes.filter(route=>state.saved.includes(route.id)).map(tourResult);
      empty='Сохраните маршрут во вкладке «Маршруты».';
    } else {
      rows=state.favorites.map(id=>byId[id]).filter(Boolean).map(place=>placeResult(place));
      empty='Добавьте место в избранное из его карточки.';
    }
  } else rows=search.map(place=>placeResult(place));
  return '<h1>'+title+'</h1>'+header+(rows.length?'<div class="grid-list">'+rows.join('')+'</div>':'<p class="muted">'+empty+'</p>');
}

function activeFilters(visible) {
  const f=state.filters, chips=[];
  for (const [field,label] of Object.entries({
    region:regions[f.region]?.name,area:areas[f.area]?.name,category:categories[f.category]?.name,theme:themes[f.theme],
    radius:f.radius&&'До '+f.radius+' км',minutes:f.minutes&&'До '+f.minutes+' мин',
    admission:f.admission&&(f.admission==='FREE'?'Бесплатно':'Платно'),
    shelter:f.shelter&&(f.shelter==='in'?'Есть крытая часть':'Открытые места'),visit:f.visit&&'Время посещения',
  })) {
    if (label) chips.push(button(label+' ×','clear-filter',{class:'chip',id:field,label:'Убрать фильтр '+label}));
  }
  for (const id of f.districts??[]) {
    const label=districts[id]?.name??id;
    chips.push(button(label+' ×','clear-district',{class:'chip',id,label:'Убрать фильтр '+label}));
  }
  $('#filters').textContent=chips.length?'Фильтры · '+chips.length:'Фильтры';
  const strip=$('#active-filters');
  strip.hidden=!chips.length;
  strip.innerHTML=chips.join('')+'<span class="filter-count">Найдено мест: '+visible.length+'</span>';
}

function render() {
  const visible=searchPlaces(state.query,state.filters);
  const showingMap=state.tab==='map'&&!state.query.trim();
  $('#workspace').hidden=!showingMap;
  $('#library').hidden=showingMap;
  $('.search-bar').hidden=!['map','places'].includes(state.tab);
  for (const tab of document.querySelectorAll('[data-tab]')) {
    if (tab.dataset.tab===state.tab) tab.setAttribute('aria-current','page');
    else tab.removeAttribute('aria-current');
  }
  if (['map','places'].includes(state.tab)) activeFilters(visible);
  else $('#active-filters').hidden=true;
  const panel=$('#panel');
  const previousScroll=panel.querySelector('.panel-body')?.scrollTop??0;
  panel.innerHTML=state.panel==='place'?placePanel(byId[state.selected]):plannerPanel();
  panel.querySelector('.panel-body').scrollTop=state.resetScroll?0:previousScroll;
  state.resetScroll=false;
  if (!showingMap) $('#library').innerHTML=library();
  const notice=$('#pick-notice');
  notice.hidden=!state.pick;
  notice.innerHTML=state.pick ? (state.pick==='from'?'Выберите старт на карте':'Выберите пункт назначения на карте')+
    button('Отмена','cancel-pick',{class:'quiet'}) : '';
  const form=fallBackStart();
  map.update({
    visible,selected:state.panel==='place'?state.selected:null,stops:state.panel==='walk'?visibleStops():[],
    start:state.panel==='place'?null:activePoint(form.from),destination:state.panel==='trip'?activePoint(state.trip.to):null,
    device:state.device,borders:state.boundaries?boundaries:[],route:state.route,
  });
  if (showingMap) requestAnimationFrame(()=>map.resize());
}

function dialog(title,content) {
  $('#dialog-title').textContent=title;
  $('#dialog-body').innerHTML=content;
  if (!$('#dialog').open) $('#dialog').showModal();
}
const close = () => $('#dialog').close();
const select = (name,label,values,current,blank='Любой') =>
  '<label class="form-field"><span>'+escape(label)+'</span><select name="'+name+'">'+
  (blank?'<option value="">'+escape(blank)+'</option>':'')+values.map(([id,text])=>'<option value="'+escape(id)+'"'+
    (String(id)===String(current)?' selected':'')+'>'+escape(text)+'</option>').join('')+'</select></label>';
const values = items => Object.values(items).map(item=>[item.id,item.name]);

function filtersDialog(draft={...state.filters}) {
  const shownAreas=Object.values(areas).filter(area=>!draft.region||area.regionId===draft.region);
  const shownDistricts=Object.values(districts).filter(item=>!draft.region||item.regionId===draft.region);
  const multi=shownDistricts.map(({id,name})=>'<option value="'+escape(id)+'"'+(draft.districts?.includes(id)?' selected':'')+'>'+
    escape(name)+'</option>').join('');
  dialog('Фильтры мест','<form id="filter-form" class="stack"><div class="form-grid">'+
    select('region','Регион',values(regions),draft.region)+select('area','Город или направление',shownAreas.map(a=>[a.id,a.name]),draft.area)+
    select('category','Категория',values(categories),draft.category)+select('theme','Тема прогулки',Object.entries(themes),draft.theme)+
    '</div><label class="form-field">Районы<select multiple size="4" name="districts">'+multi+'</select></label>'+
    '<div class="form-grid">'+select('radius','Расстояние по прямой',[1,3,5,10,25,50].map(x=>[x,'До '+x+' км']),draft.radius)+
    select('shelter','Помещение',[['in','Есть крытая часть'],['out','Открытые места']],draft.shelter)+
    select('admission','Вход',[['FREE','Бесплатно'],['PAID','Платно']],draft.admission)+
    select('minutes','Время осмотра',[15,30,45,60,90].map(x=>[x,'До '+x+' мин']),draft.minutes)+
    '</div><label class="form-field">Открыто в выбранное время (МСК)<input type="datetime-local" name="visit" value="'+escape(draft.visit??'')+'"></label>'+
    '<p class="small muted">Фильтр по времени использует подтверждённое расписание.</p><div class="inline">'+
    button('Сбросить','reset-filters',{class:'quiet'})+'<button class="primary" type="submit">Показать</button></div><p id="filter-error" class="small" role="status"></p></form>');
  const form=$('#filter-form');
  const extract=()=>{
    const fields=new FormData(form), next={};
    for (const name of ['region','area','category','theme','radius','shelter','admission','minutes','visit']) {
      if (fields.get(name)) next[name]=fields.get(name);
    }
    const ids=fields.getAll('districts');
    if (ids.length) next.districts=ids;
    return next;
  };
  form.region.addEventListener('change',()=>{
    const next=extract();
    delete next.area;
    delete next.districts;
    filtersDialog(next);
  });
  form.addEventListener('submit',async event=>{
    event.preventDefault();
    const next=extract();
    if (next.radius&&!state.device) {
      $('#filter-error').textContent='Определяем местоположение…';
      try { await locate(); }
      catch (error) {
        const status=$('#filter-error');
        if (status) status.textContent=error.message;
        return;
      }
    }
    applyFilters(next);
    close();
  });
}

function applyFilters(next) {
  state.filters=next;
  if (next.area) state.area=next.area;
  else if (next.region&&areas[state.area].regionId!==next.region) {
    state.area=Object.values(areas).find(area=>area.regionId===next.region)?.id??state.area;
  }
  if (state.panel==='walk') clearRoute();
  render();
  if (state.tab==='map'&&!state.query) map.fit(searchPlaces('',state.filters).map(place=>place.point));
}

function endpointDialog(field) {
  state.endpointField=field;
  dialog(field==='from'?'Откуда':'Куда','<label class="search-field">'+icon('search')+
    '<input id="endpoint-query" type="search" aria-label="Поиск точки" placeholder="Поиск мест"></label><div class="inline">'+
    button('Моё местоположение','use-location',{class:'quiet',id:field})+
    button('На карте','pick-map',{class:'quiet',id:field})+'</div><div class="picker-results" id="endpoint-results"></div>');
  const input=$('#endpoint-query');
  const update=()=>{
    const hits=searchPlaces(input.value);
    $('#endpoint-results').innerHTML=hits.length?hits.map(place=>placeResult(place,'choose-endpoint')).join(''):'<p>Места не найдены</p>';
  };
  input.addEventListener('input',update);
  update();
  input.focus();
}

function setEndpoint(field,value) {
  clearRoute();
  fallBackStart()[field]=value;
  state.pick=null;
  expandSheet(true);
  close();
  render();
}

function startPicking(field) {
  close();
  clearRoute();
  state.pick=field;
  expandSheet(false);
  render();
}

function stopDialog() {
  const stops=visibleStops(), all=currentStops().map(place=>place.id);
  dialog('Остановки маршрута','<div id="stop-list">'+(stops.length?stops.map((place,i)=>
    '<div class="stop-row" draggable="true" data-stop="'+escape(place.id)+'"><span>'+escape((i+1)+'. '+place.name)+'</span>'+
    button('↑','move-stop',{id:place.id+',-1',disabled:i===0,label:'Поднять '+place.name})+
    button('↓','move-stop',{id:place.id+',1',disabled:i===stops.length-1,label:'Опустить '+place.name})+
    button('×','remove-stop',{id:place.id,label:'Убрать '+place.name})+'</div>').join(''):'<p>Добавьте место из списка ниже.</p>')+
    '</div><label class="search-field">'+icon('search')+'<input id="stop-query" type="search" placeholder="Найти остановку" aria-label="Найти остановку"></label>'+
    '<div class="picker-results" id="stop-results"></div><div class="inline">'+button('По умолчанию','reset-stops',{class:'quiet'})+
    button('Готово','close',{class:'primary'})+'</div>');
  const input=$('#stop-query');
  const update=()=>{
    $('#stop-results').innerHTML=searchPlaces(input.value,state.filters).filter(place=>
      !all.includes(place.id)&&!samePoint(place.point,activePoint(state.walk.from))).map(place=>placeResult(place,'add-stop')).join('');
  };
  input.addEventListener('input',update);
  update();
  let dragged;
  for (const row of $('#stop-list').querySelectorAll('[data-stop]')) {
    row.addEventListener('dragstart',event=>{
      dragged=row.dataset.stop;
      event.dataTransfer.setData('text/plain',dragged);
      row.classList.add('dragging');
    });
    row.addEventListener('dragend',()=>row.classList.remove('dragging'));
    row.addEventListener('dragover',event=>event.preventDefault());
    row.addEventListener('drop',event=>{
      event.preventDefault();
      if (!dragged||dragged===row.dataset.stop) return;
      const ids=currentStops().map(place=>place.id), from=ids.indexOf(dragged), to=ids.indexOf(row.dataset.stop);
      ids.splice(from,1);
      ids.splice(to,0,dragged);
      editStops(ids);
    });
  }
}

function editStops(ids) {
  clearRoute();
  setStops(ids);
  render();
  stopDialog();
}

function preferencesDialog() {
  const p=state.preferences;
  dialog('Параметры прогулки','<form class="stack" id="preferences-form">'+
    select('weather','Погода',Object.entries(weatherOptions).map(([id,item])=>[id,item[0]]),p.weather,'')+
    '<label class="form-field">Сколько человек<input type="number" name="count" min="1" max="999" value="'+p.groupSize+'" required></label>'+
    '<fieldset class="stack"><legend>Возраст участников</legend><div class="chips">'+Object.entries(ageOptions).map(([id,item])=>
      '<label><input type="checkbox" name="age" value="'+id+'"'+(p.ages.includes(id)?' checked':'')+'>'+item[0]+'</label>').join('')+'</div></fieldset>'+
    select('minutes','Время всей прогулки',durationOptions.map(n=>[n,duration(n)]),p.availableMinutes,'')+
    '<p class="small muted">Включает дорогу, осмотр и паузы.</p><p id="preferences-error" role="status"></p>'+
    '<button class="primary" type="submit">Подобрать маршрут</button></form>');
  $('#preferences-form').addEventListener('submit',event=>{
    event.preventDefault();
    const fields=new FormData(event.currentTarget), ages=fields.getAll('age'), groupSize=Number(fields.get('count'));
    if (!ages.length||ages.length>groupSize) {
      $('#preferences-error').textContent=ages.length?'Возрастных групп больше, чем участников.':'Выберите хотя бы одну возрастную группу.';
      return;
    }
    const preferences={weather:fields.get('weather'),groupSize,ages,availableMinutes:Number(fields.get('minutes'))};
    state.preferences=preferences;
    save('preferences',preferences);
    close();
    build(preferences);
  });
}


function navigatorLink(from,to,mode='car') {
  const format=point=>point?[point[1],point[0]].join(','):'';
  return 'https://yandex.ru/maps/?mode=routes&rtt='+({walk:'pd',car:'auto',transit:'mt'}[mode])+'&rtext='+format(from)+'~'+format(to);
}

function locate() {
  return new Promise((resolve,reject)=>{
    if (!navigator.geolocation) { reject(new Error('Геолокация недоступна в этом браузере.')); return; }
    navigator.geolocation.getCurrentPosition(({coords})=>{
      state.device=[coords.longitude,coords.latitude];
      resolve(state.device);
    },error=>reject(new Error(error.code===1?'Разрешите геолокацию или выберите точку на карте.':'Не удалось определить местоположение.')),
    {enableHighAccuracy:true,timeout:10000,maximumAge:20000});
  });
}

async function request(path,points,mode,signal) {
  const params=new URLSearchParams({points:points.map(point=>point.join(',')).join('|'),mode});
  const response=await fetch(path+'?'+params,{signal});
  const data=await response.json();
  if (!response.ok) throw Object.assign(new Error(data.error||'Маршрут недоступен.'),{status:response.status});
  return data;
}

async function roadRoute(points,mode,signal) {
  const key=mode+':'+JSON.stringify(points);
  const old=routerCache.get(key);
  if (old&&Date.now()-old.time<30*60*1000) return old.route;
  const data=await request('/api/route',points,mode,signal);
  let result=data;
  if (!data.line) {
    const item=data.features?.find(feature=>feature.geometry.type==='LineString');
    result={line:item?.geometry.coordinates,meters:Number(item?.properties['track-length']),
      seconds:Number(item?.properties['total-time']),offline:false};
  }
  if (!result.line||result.line.length<2||!(result.meters>0)||!(result.seconds>0)) {
    throw Object.assign(new Error('Дорожный маршрут не найден.'),{status:422});
  }
  if (routerCache.size>=64) routerCache.delete(routerCache.keys().next().value);
  routerCache.set(key,{time:Date.now(),route:result});
  return result;
}

function decodePolyline(encoded='') {
  let index=0, latitude=0, longitude=0;
  const delta=()=>{
    let value=0,shift=0;
    while (index<encoded.length&&shift<30) {
      const byte=encoded.charCodeAt(index++)-63;
      if (byte<0||byte>63) throw new Error('Некорректная геометрия.');
      value|=(byte&31)<<shift;
      shift+=5;
      if (byte<32) return value&1 ? ~(value>>1) : value>>1;
    }
    throw new Error('Некорректная геометрия.');
  };
  const points=[];
  while (index<encoded.length) {
    latitude+=delta();
    longitude+=delta();
    if (Math.abs(latitude)>9000000||Math.abs(longitude)>18000000) throw new Error('Некорректная геометрия.');
    points.push([longitude/1e5,latitude/1e5]);
  }
  return points;
}

async function transitRoute(points,signal) {
  const result=await request('/api/transit',points,'transit',signal);
  if (result.errors?.length) throw new Error('Сервер расписаний не смог рассчитать поездку.');
  const now=Date.now();
  const journeys=[];
  for (const {node} of result.data?.planConnection?.edges??[]) {
    try {
      const legs=node.legs.map(leg=>{
        const mode=transitKinds[leg.mode], line=decodePolyline(leg.legGeometry?.points);
        if (!mode||line.length<2||!(leg.distance>=0)||!(leg.startTime>0)||leg.endTime<leg.startTime) throw new Error();
        return {label:mode[0],color:mode[1],line,from:leg.from?.name,to:leg.to?.name,number:leg.route?.shortName||leg.route?.longName,
          headsign:leg.headsign,realtime:leg.realTime,start:leg.startTime,end:leg.endTime,meters:leg.distance,mode:leg.mode};
      });
      if (!legs.some(leg=>leg.mode!=='WALK')||!(node.duration>0)||!(node.numberOfTransfers>=0)||
          legs.at(-1).end<now||legs.some((leg,i)=>i>0&&leg.start<legs[i-1].end)) continue;
      const wait=Math.max(0,(legs[0].start-now)/1000);
      journeys.push({legs,line:legs.flatMap(leg=>leg.line),meters:legs.reduce((sum,leg)=>sum+leg.meters,0),
        seconds:node.duration+wait,transfers:node.numberOfTransfers,
        waitMinutes:node.waitingTime>=0?Math.round((node.waitingTime+wait)/60):null});
    } catch { /* Skip incomplete journeys. */ }
  }
  if (!journeys.length) throw new Error('На это время нет доступной поездки на транспорте.');
  return journeys.sort((a,b)=>a.seconds-b.seconds)[0];
}

function selectTour(index,expand=true) {
  const option=state.options[index];
  if (!option) return;
  state.expanded=expand&&(index!==state.chosen||!state.expanded);
  state.chosen=index;
  state.route=option.route;
  state.ferry=option.stops.some(place=>place.id==='osm-r1732012');
  setStops(option.stops.map(place=>place.id));
  render();
  map.fit(state.route.line);
}

async function build(preferences=null) {
  if (state.busy) return;
  clearRoute();
  const requestId=new AbortController();
  const {signal}=requestId;
  state.request=requestId;
  state.busy=true;
  const trip=state.panel==='trip', form=fallBackStart(), mode=form.mode;
  state.status='Строим маршрут…';
  let origin,target;
  try {
    const needsLocation=!form.from.point||(trip&&form.to&&!form.to.point);
    if (needsLocation) state.status='Определяем местоположение…';
    render();
    if (needsLocation) await locate();
    signal.throwIfAborted();
    origin=activePoint(form.from);
    target=trip?activePoint(form.to):null;
    if (!origin||trip&&(!target||samePoint(origin,target))) throw new Error('Выберите пункт назначения, отличный от старта.');
    state.status=preferences?'Сравниваем прогулки…':'Строим маршрут…';
    render();
    const fortress=byId['osm-r1732012']?.point;
    const points=trip?[origin,target]:[origin,...visibleStops().map(place=>place.point)];
    state.ferry=points.some(point=>samePoint(point,fortress));
    if (mode==='car'&&(samePoint(origin,fortress)||(!preferences&&state.ferry))) {
      throw new Error('К крепости Орешек можно добраться с переправой. Автомобильный путь на остров недоступен.');
    }
    if (!trip&&preferences) {
      const available=walkPlaces(), ids=new Set(available.map(place=>place.id));
      state.options=await planWalk({available,ready:routes.filter(route=>route.settlementId===state.area)
        .map(route=>({...route,stops:route.places.filter(place=>ids.has(place.id))})),origin,mode,preferences,
        title:themes[state.filters.theme]??'Прогулка · '+areas[state.area].name,getRoute:roadRoute,signal});
      signal.throwIfAborted();
      if (!state.options.length) throw new Error('Подходящего маршрута нет. Увеличьте время или выберите старт ближе.');
      state.resetScroll=true;
      selectTour(0,false);
    } else {
      if (points.length<2) throw new Error('Добавьте хотя бы одну остановку после старта.');
      const route=await (mode==='transit'?transitRoute(points,signal):roadRoute(points,mode,signal));
      signal.throwIfAborted();
      state.route=route;
      map.fit(route.line);
    }
    state.status='';
  } catch (error) {
    if (signal.aborted) return;
    state.error=true;
    state.status=error.message||'Не удалось построить маршрут.';
    if (mode==='transit'&&origin&&target) state.external=navigatorLink(origin,target,'transit');
  } finally {
    if (state.request===requestId) {
      state.busy=false;
      state.request=null;
      render();
    }
  }
}

function applyAppearance() {
  const dark=state.appearance==='dark'||state.appearance==='system'&&systemTheme.matches;
  document.documentElement.dataset.theme=dark?'dark':'light';
  if (map) map.setStyle(resolvedStyle());
}
const resolvedStyle = () => state.style==='system' ? document.documentElement.dataset.theme==='dark'?'dark':'positron' : state.style;

function layerDialog() {
  dialog('Слои',Object.entries(mapStyles).map(([id,label])=>chip(label,'map-style',id,state.style===id)).join('')+
    chip('Границы районов','boundaries','',state.boundaries)+button('Обновить подложку','reload-map',{class:'quiet'}));
}

function switchTab(tab) {
  state.tab=tab;
  state.query='';
  $('#search').value='';
  render();
}

function toggleItem(key,id) {
  state[key]=state[key].includes(id)?state[key].filter(value=>value!==id):[...state[key],id];
  save(key==='favorites'?'places':'routes',state[key]);
  render();
}

const actionsByName={
  'open-place':id=>openAt(byId[id]),
  'open-trip':id=>openPanel('trip',byId[id]),
  'open-walk':()=>openPanel('walk'),
  'open-tour':id=>{
    const route=byRoute[id];
    state.area=route.settlementId;
    state.filters={area:state.area};
    setStops(route.stops);
    clearRoute();
    openPanel('walk');
    map.fit(route.places.map(place=>place.point));
  },
  'favorite-place':id=>toggleItem('favorites',id),
  'save-tour':id=>toggleItem('saved',id),
  'favorite-tab':id=>{state.favoriteTab=id;render();},
  'filters':()=>filtersDialog(),
  'reset-filters':()=>{applyFilters({});close();},
  'clear-filter':id=>{const next={...state.filters};delete next[id];applyFilters(next);},
  'clear-district':id=>applyFilters({...state.filters,districts:state.filters.districts.filter(value=>value!==id)}),
  'endpoint':id=>endpointDialog(id),
  'choose-endpoint':id=>setEndpoint(state.endpointField,asEndpoint(byId[id])),
  'use-location':id=>setEndpoint(id,gps),
  'pick-map':id=>startPicking(id),
  'cancel-pick':()=>{state.pick=null;expandSheet(true);render();},
  'swap':()=>{
    clearRoute();
    [state.trip.from,state.trip.to]=[state.trip.to,state.trip.from];
    render();
  },
  'mode':id=>{clearRoute();fallBackStart().mode=id;render();},
  'build':()=>build(state.options.length?state.preferences:null),
  'preferences':preferencesDialog,
  'tour-option':id=>selectTour(Number(id)),
  'stops':stopDialog,
  'add-place':id=>{setStops([...currentStops().map(place=>place.id),id]);render();},
  'add-stop':id=>editStops([...currentStops().map(place=>place.id),id]),
  'remove-stop':id=>editStops(currentStops().filter(place=>place.id!==id).map(place=>place.id)),
  'move-stop':value=>{
    const [id,delta]=value.split(','), visible=visibleStops(), ids=currentStops().map(place=>place.id);
    const peer=visible[visible.findIndex(place=>place.id===id)+Number(delta)];
    if (!peer) return;
    const a=ids.indexOf(id),b=ids.indexOf(peer.id);
    [ids[a],ids[b]]=[ids[b],ids[a]];
    editStops(ids);
  },
  'reset-stops':()=>editStops(initialStops()),
  'close':close,
  'appearance':id=>{state.appearance=id;save('appearance',id);applyAppearance();settingsDialog();},
  'map-style':id=>{state.style=id;save('map-style',id);applyAppearance();close();},
  'boundaries':()=>{state.boundaries=!state.boundaries;save('boundaries',state.boundaries);render();layerDialog();},
  'reload-map':()=>{map.setStyle(resolvedStyle(),true);close();},
};

function expandSheet(expanded) {
  $('#workspace').classList.toggle('sheet-collapsed',!expanded);
  const control=$('#sheet-toggle');
  control.setAttribute('aria-expanded',String(expanded));
  control.setAttribute('aria-label',expanded?'Свернуть панель':'Развернуть панель');
  if (map) requestAnimationFrame(()=>map.resize());
}

function settingsDialog() {
  dialog('Оформление',Object.entries(appearances).map(([id,label])=>chip(label,'appearance',id,state.appearance===id)).join('')+
    button('Готово','close',{class:'primary'}));
}

applyAppearance();
map=new GuideMap($('#map'),resolvedStyle(),{
  select:id=>openAt(byId[id]),
  pick:(point,context)=>{
    if (!point) return false;
    if (!state.pick&&!context) return false;
    if (state.panel==='place') openPanel('walk');
    setEndpoint(state.pick??'from',{label:'Точка на карте',point});
    return true;
  },
  status:message=>{
    const status=$('#map-status');
    status.textContent=message;
    status.hidden=!message;
  },
});
systemTheme.addEventListener('change',applyAppearance);
document.addEventListener('click',event=>{
  const action=event.target.closest('[data-action]');
  if (action) actionsByName[action.dataset.action]?.(action.dataset.id);
  const tab=event.target.closest('[data-tab]');
  if (tab) switchTab(tab.dataset.tab);
});
$('#panel').addEventListener('toggle',event=>{
  if (event.target.tagName==='DETAILS') state.placeExpanded=event.target.open;
},true);
$('#search').addEventListener('input',event=>{state.query=event.target.value;render();});
$('#filters').addEventListener('click',()=>filtersDialog());
$('#settings').addEventListener('click',settingsDialog);
$('#layers').addEventListener('click',layerDialog);
$('#dialog-close').addEventListener('click',close);
$('#sheet-toggle').addEventListener('click',event=>expandSheet(event.currentTarget.getAttribute('aria-expanded')!=='true'));
$('#locate').addEventListener('click',async ()=>{
  $('#locate').disabled=true;
  try { const point=await locate();render();map.focus(point,15.5); }
  catch (error) { $('#map-status').textContent=error.message;$('#map-status').hidden=false; }
  finally { $('#locate').disabled=false; }
});
document.addEventListener('keydown',event=>{
  if (event.key!=='Escape'||$('#dialog').open) return;
  if (state.pick) { state.pick=null;expandSheet(true);render(); }
  else if (state.query) { state.query='';$('#search').value='';render(); }
});
render();
