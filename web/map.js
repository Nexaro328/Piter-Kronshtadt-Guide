const styleUrl = id => 'https://tiles.openfreemap.org/styles/' + id;
const collection = features => ({type:'FeatureCollection', features});
const point = (coordinates, properties = {}) => ({type:'Feature', geometry:{type:'Point', coordinates}, properties});
const line = (coordinates, properties = {}) => ({type:'Feature', geometry:{type:'LineString', coordinates}, properties});

export class GuideMap {
  #map;
  #state;
  #style;
  #fallback = false;
  #timer;
  #markers = [];
  constructor(container, style, callbacks) {
    this.callbacks = callbacks;
    try {
      this.#map = new maplibregl.Map({
        container, style:styleUrl(style), center:[30.3134,59.937], zoom:13.2, maxZoom:19,
        dragRotate:false, pitchWithRotate:false, attributionControl:false,
      });
    } catch {
      callbacks.status('Для интерактивной карты требуется WebGL. Поиск и маршрутизатор доступны в панели.');
      return;
    }
    this.#style = style;
    this.#map.addControl(new maplibregl.NavigationControl({showCompass:false}), 'top-right');
    this.#map.on('style.load', () => this.#install());
    this.#map.on('error', () => {
      if (!this.#map.getSource('guide-places') && !this.#fallback) this.#useFallback();
    });
    this.#map.on('click', event => this.#click(event));
    this.#map.on('contextmenu', event => {
      event.preventDefault();
      callbacks.pick(event.lngLat.toArray(), true);
    });
    this.#armFallback();
  }

  #armFallback() {
    clearTimeout(this.#timer);
    this.#timer = setTimeout(() => {
      if (!this.#map.getSource('guide-places')) this.#useFallback();
    }, 7500);
  }

  #useFallback() {
    clearTimeout(this.#timer);
    this.#fallback = true;
    this.#map.setStyle({version:8, sources:{}, layers:[{
      id:'background',type:'background',paint:{'background-color':this.#style === 'dark' ? '#232c35' : '#e4eaf1'},
    }]}, {diff:false});
    this.callbacks.status('Подложка карты недоступна');
  }

  setStyle(style, force = false) {
    if (!this.#map || (style === this.#style && !force)) return;
    this.#style = style;
    this.#fallback = false;
    this.#map.setStyle(styleUrl(style), {diff:false});
    this.#armFallback();
  }

  #install() {
    clearTimeout(this.#timer);
    const map = this.#map;
    if (map.getSource('guide-places')) return;
    if (!this.#fallback) this.callbacks.status('');
    const geo = (id, options = {}) => map.addSource(id, {type:'geojson',data:collection([]),...options});
    geo('guide-places',{cluster:true,clusterRadius:48,clusterMaxZoom:13});
    ['guide-districts','guide-route','guide-start','guide-destination','guide-selected','guide-device'].forEach(id => geo(id));
    map.addLayer({id:'guide-border',type:'line',source:'guide-districts',paint:{'line-color':'#924961','line-width':2}});
    for (const [id, width, color] of [
      ['guide-route-frame',8,'#fff'], ['guide-route-stroke',5,['coalesce',['get','color'],'#455e74']],
    ]) {
      map.addLayer({id,type:'line',source:'guide-route',layout:{'line-join':'round','line-cap':'round'},
        paint:{'line-color':color,'line-width':width}});
    }
    const circle = (id, source, radius, color, filter) => map.addLayer({
      id, source, type:'circle', ...(filter && {filter}),
      paint:{'circle-radius':radius,'circle-color':color,'circle-stroke-width':2,'circle-stroke-color':'white'},
    });
    circle('guide-cluster','guide-places',16,'#455e74',['has','point_count']);
    if (map.getStyle().glyphs) {
      map.addLayer({id:'guide-cluster-count',type:'symbol',source:'guide-places',filter:['has','point_count'],
        layout:{'text-field':['to-string',['get','point_count']],'text-size':12,'text-font':['Noto Sans Regular']},
        paint:{'text-color':'white'}});
    }
    circle('guide-place','guide-places',5,'#50647a',['!',['has','point_count']]);
    circle('guide-picked','guide-selected',12,'#915e44');
    circle('guide-origin','guide-start',7,'#b58343');
    circle('guide-target','guide-destination',9,'#915e44');
    map.addLayer({id:'guide-position-halo',type:'circle',source:'guide-device',
      paint:{'circle-radius':16,'circle-color':'#31c9ad','circle-opacity':0.26}});
    circle('guide-position','guide-device',9,'#007d70');
    map.addLayer({id:'guide-position-center',type:'circle',source:'guide-device',
      paint:{'circle-radius':3,'circle-color':'#fff'}});
    this.update(this.#state);
  }

  async #click(event) {
    if (this.callbacks.pick(event.lngLat.toArray(), false)) return;
    if (!this.#map.getSource('guide-places')) return;
    const {x,y} = event.point;
    const hits = this.#map.queryRenderedFeatures([[x-8,y-8],[x+8,y+8]], {
      layers:['guide-picked','guide-place','guide-cluster'],
    });
    const feature = hits.find(item => item.properties?.id) ?? hits[0];
    if (!feature) return;
    if (feature.properties.id) this.callbacks.select(feature.properties.id);
    else if (feature.properties.cluster_id !== undefined) {
      try {
        const zoom = await this.#map.getSource('guide-places').getClusterExpansionZoom(feature.properties.cluster_id);
        this.#map.easeTo({center:feature.geometry.coordinates,zoom});
      } catch {
        // The source may have been replaced while switching map styles.
      }
    }
  }

  update(state) {
    this.#state = state;
    const map = this.#map;
    if (!map?.getSource('guide-places') || !state) return;
    const set = (id, features) => map.getSource(id).setData(collection(features));
    const selected = state.visible.find(place => place.id === state.selected);
    const stopIds = new Set(state.stops.map(place => place.id));
    set('guide-places',state.visible.filter(place => place !== selected && !stopIds.has(place.id))
      .map(place => point(place.point,{id:place.id})));
    set('guide-selected',selected ? [point(selected.point,{id:selected.id})] : []);
    set('guide-districts',state.borders);
    set('guide-start',state.start ? [point(state.start)] : []);
    set('guide-destination',state.destination ? [point(state.destination)] : []);
    set('guide-device',state.device ? [point(state.device)] : []);
    set('guide-route',state.route?.legs ? state.route.legs.map(leg => line(leg.line,{color:leg.color}))
      : state.route?.line?.length > 1 ? [line(state.route.line)] : []);
    this.#markers.forEach(marker => marker.remove());
    this.#markers = state.stops.map((place,index) => {
      const button = document.createElement('button');
      button.type = 'button';
      button.className = 'stop-marker';
      button.textContent = String(index+1);
      button.title = place.name;
      button.setAttribute('aria-label',(index+1) + '. ' + place.name);
      button.addEventListener('click',event => {
        event.stopPropagation();
        if (!this.callbacks.pick(place.point,false)) this.callbacks.select(place.id);
      });
      return new maplibregl.Marker({element:button}).setLngLat(place.point).addTo(map);
    });
  }

  focus(point, zoom = 14) { this.#map?.easeTo({center:point,zoom,duration:450}); }
  resize() { this.#map?.resize(); }
  fit(points) {
    if (!this.#map || !points.length) return;
    if (points.length === 1) return this.focus(points[0]);
    const bounds = points.reduce((result,coordinate) => result.extend(coordinate),new maplibregl.LngLatBounds());
    this.#map.fitBounds(bounds,{padding:50,maxZoom:16,duration:500});
  }
}
