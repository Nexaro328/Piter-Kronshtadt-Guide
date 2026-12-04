export const weatherOptions = {DRY:['Сухо',1],WET:['Дождь или снег',1.12],HOT:['Жарко',1.1],COLD:['Холодно',1.08]};
export const ageOptions = {PRESCHOOL:['До 7',1.5,5],CHILDREN:['7–12',1.25,3],TEENS:['13–17',1.05,1],ADULTS:['18–64',1,0],SENIORS:['65+',1.35,4]};
export const durationOptions = [30,60,90,120,180,240,360];
export const defaultPreferences = {weather:'DRY',groupSize:2,ages:['ADULTS'],availableMinutes:120};
export const distance = (a,b) => {
  const rad = value => value * Math.PI / 180;
  const h = Math.sin(rad(b[1]-a[1])/2)**2 + Math.cos(rad(a[1])) * Math.cos(rad(b[1])) * Math.sin(rad(b[0]-a[0])/2)**2;
  return 12742000 * Math.asin(Math.sqrt(Math.min(1,h)));
};
export const duration = minutes => minutes < 60 ? minutes + ' мин'
  : Math.floor(minutes/60) + ' ч' + (minutes%60 ? ' ' + minutes%60 + ' мин' : '');
export const length = meters => meters < 1000 ? Math.round(meters)+' м'
  : (meters/1000).toLocaleString('ru-RU',{minimumFractionDigits:1,maximumFractionDigits:1})+' км';
export const samePoint = (a,b) => !!a && !!b && a[0]===b[0] && a[1]===b[1];

function timing(seconds, stops, mode, preferences) {
  const group = preferences.groupSize <= 3 ? 0 : preferences.groupSize <= 7 ? 1 : preferences.groupSize <= 15 ? 2 : 3;
  const ages = preferences.ages.map(age => ageOptions[age]);
  const adjustment = Math.max(...ages.map(age => age[1])) * weatherOptions[preferences.weather][1] * [1,1.07,1.15,1.24][group];
  const movement = Math.ceil(seconds * (mode==='walk' ? adjustment : 1) / 60);
  const visits = stops.reduce((sum,place) => sum + place.visitMinutes,0);
  const pauses = stops.length * ([0,2,5,9][group] + Math.max(...ages.map(age => age[2])) + (mode==='car' ? 6 : 0));
  return {movement,visits,pauses,total:movement+visits+pauses};
}

function priority(place, preferences) {
  const comfort = {DRY:place.covered ? 0 : 5,WET:9,HOT:place.covered ? 18 : place.garden ? 10 : -8,COLD:place.covered ? 15 : -10};
  const family = preferences.ages.some(age => age==='PRESCHOOL' || age==='CHILDREN');
  return 22 + comfort[preferences.weather] + (family && (place.garden || place.visitMinutes<=15) ? 4 : 0);
}

const criteria = [
  ['Рекомендуемый','Баланс времени, расстояния и количества мест.',(x,p) => x.timing.total*.20+x.meters/1000-x.stops.reduce((v,s)=>v+priority(s,p),0)],
  ['Самый быстрый','Минимальное общее время среди рассчитанных вариантов.',x=>x.timing.total],
  ['Самый короткий','Минимальное расстояние среди рассчитанных вариантов.',x=>x.meters],
  ['Больше мест','Максимальное число достопримечательностей за отведённое время.',x=>-x.stops.length],
  ['Комфортный','Дополнительные паузы для отдыха на каждой остановке.',x=>x.timing.movement/x.stops.length],
];

const key = stops => stops.map(place=>place.id).sort().join('|');
function rank(index, candidates, preferences) {
  const score = criteria[index][2];
  return candidates.filter(candidate => index!==4 || candidate.timing.total+5*candidate.stops.length<=preferences.availableMinutes)
    .sort((a,b)=>score(a,preferences)-score(b,preferences)||a.timing.total-b.timing.total||a.meters-b.meters);
}
function nearby(places, origin) {
  const left = places.slice(), chosen = [];
  while (left.length && chosen.length<5) {
    left.sort((a,b)=>distance(origin,a.point)-distance(origin,b.point));
    const nearest = left.shift();
    chosen.push(nearest);
    origin = nearest.point;
  }
  return chosen;
}

export async function planWalk({available, ready, origin, mode, preferences, title, getRoute, signal}) {
  const eligible = place => !samePoint(place.point,origin) && (preferences.weather!=='WET' || place.covered) &&
    (mode!=='car' || place.id!=='osm-r1732012');
  const patterns = [...ready, {title,stops:nearby(available.filter(eligible),origin)}];
  const choices = new Map();
  for (const pattern of patterns) {
    const list = pattern.stops.filter(eligible).slice(0,8);
    for (let mask=1;mask<(1<<list.length);mask++) {
      const subset = list.filter((_,index)=>mask&(1<<index));
      for (const stops of [subset,[...subset].reverse()]) {
        const meters = stops.reduce((sum,place,i)=>sum+distance(i ? stops[i-1].point : origin,place.point),0);
        const estimate = timing(meters/(mode==='walk' ? 1.25 : 6.4),stops,mode,preferences);
        const id = key(stops);
        if (estimate.total<=preferences.availableMinutes && (!choices.has(id) || choices.get(id).meters>meters)) {
          choices.set(id,{title:pattern.title,stops,meters,timing:estimate});
        }
      }
    }
  }
  const rankings = criteria.map((_,i)=>rank(i,[...choices.values()],preferences));
  const shortlist = [...new Set(Array.from({length:8},(_,row)=>rankings.map(list=>list[row])).flat().filter(Boolean))].slice(0,8);
  const measured = [];
  let serviceError;
  for (const candidate of shortlist) {
    signal.throwIfAborted();
    try {
      const route = await getRoute([origin,...candidate.stops.map(place=>place.point)],mode,signal);
      const schedule = timing(route.seconds,candidate.stops,mode,preferences);
      if (schedule.total<=preferences.availableMinutes) measured.push({...candidate,route,meters:route.meters,timing:schedule});
    } catch (error) {
      if (signal.aborted) throw error;
      if (error.status!==422) serviceError = error;
    }
  }
  if (!measured.length && serviceError) throw serviceError;
  const winners = new Map();
  for (const [index,[label,benefit,score]] of criteria.entries()) {
    const ranked = rank(index,measured,preferences);
    if (!ranked.length) continue;
    const best = ranked[0];
    const winner = index===4 ? ranked.find(item=>!winners.has(item))
      : ranked.find(item=>!winners.has(item)&&score(item,preferences)===score(best,preferences)) ?? best;
    if (!winner) continue;
    if (!winners.has(winner)) winners.set(winner,{...winner,labels:[],benefits:[]});
    const result = winners.get(winner);
    result.labels.push(label);
    result.benefits.push(benefit);
    if (index===4) {
      const extra = winner.stops.length*5;
      result.timing = {...winner.timing,pauses:winner.timing.pauses+extra,total:winner.timing.total+extra};
    }
  }
  for (const extra of rank(0,measured,preferences)) {
    if (winners.size===5) break;
    if (!winners.has(extra)) winners.set(extra,{...extra,labels:[],benefits:[]});
  }
  return [...winners.values()];
}
