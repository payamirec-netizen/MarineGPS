"""One-off public API coverage audit. No device input, secrets or raw forecasts.
The exit code covers execution only. Read the PROBE records including errors.
"""
from datetime import datetime, timedelta, timezone
import json
import math
from time import sleep
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen

# Approximate, public test cells only. Neither route advice nor fishing spots.
POINTS = {
    'sira': (12.74, 45.08), 'aden': (12.72, 44.98),
    'zinjibar': (13.00, 45.36), 'shuqrah': (13.30, 45.71),
    'maqateen': (13.35, 46.43), 'ahwar': (13.40, 46.75),
    'fuqum': (12.70, 44.83), 'ras_imran': (12.70, 44.72),
    'kawa': (12.61, 44.42), 'khor_umaira': (12.60, 44.16),
    'ras_ara': (12.57, 43.92), 'bab': (12.53, 43.43),
    'sira_shore': (12.778, 45.048), 'ahwar_shore': (13.454, 46.755),
    'bab_channel': (12.58, 43.28)
}
WIND = 'wind_speed_10m,wind_gusts_10m,wind_direction_10m,pressure_msl,visibility,precipitation_probability'
SEA = ('wave_height,wave_direction,wave_period,swell_wave_height,swell_wave_period,'
       'swell_wave_direction,sea_level_height_msl,ocean_current_velocity,'
       'ocean_current_direction,sea_surface_temperature')
UA = 'MarineGPS-CoastalStudy/1.0 (https://github.com/payamirec-netizen/MarineGPS/issues)'
ZONE = timezone(timedelta(hours=3))


def emit(service, **data):
    print('PROBE', json.dumps(dict(service=service, **data), separators=(',', ':')), flush=True)


def fetch(base, params, timeout=18):
    request = Request(base + '?' + urlencode(params, safe=','), headers={'User-Agent': UA})
    with urlopen(request, timeout=timeout) as response:
        return json.load(response)


def finite(v):
    return isinstance(v, (float, int)) and not isinstance(v, bool) and math.isfinite(v)


def distance(a, b):
    x, y, u, v = map(math.radians, (*a, *b))
    h = math.sin((u-x)/2)**2 + math.cos(x)*math.cos(u)*math.sin((v-y)/2)**2
    return round(12742 * math.asin(math.sqrt(h)), 1)


def open_meteo(service, base, fields, **options):
    params = {'latitude': ','.join(str(p[0]) for p in POINTS.values()),
              'longitude': ','.join(str(p[1]) for p in POINTS.values()),
              'cell_selection': 'sea', 'hourly': fields, 'forecast_days': 7,
              'timezone': 'Asia/Aden', **options}
    results = fetch(base, params)
    if not isinstance(results, list) or len(results) != len(POINTS):
        raise ValueError('incomplete batch')
    emit(service, fields=fields.split(','), units=results[0]['hourly_units'])
    for i, (name, requested) in enumerate(POINTS.items()):
        item = results[i]
        if item.get('location_id', i) != i:
            raise ValueError('unexpected location order')
        grid = (item['latitude'], item['longitude'])
        data = item['hourly']
        times = data['time']
        start = datetime.fromisoformat(times[0])
        complete = (item['utc_offset_seconds'] == 10800 and start.hour == 0 and
                    times == [(start + timedelta(hours=j)).isoformat(timespec='minutes')
                              for j in range(168)])
        counts = [[sum(map(finite, data.get(field, [])[:n])) for field in fields.split(',')]
                  for n in [72, 168]]
        emit(service, point=name, grid=[round(v, 4) for v in grid],
             km=distance(requested, grid), first=times[0], last=times[-1],
             clock_ok=complete, first72=counts[0], week=counts[1])


def met(service, name):
    lat, lon = POINTS[name]
    params = {'lat': lat, 'lon': lon}
    if service == 'moon':
        params.update(date=datetime.now(ZONE).date().isoformat(), offset='+03:00')
        p = fetch('https://api.met.no/weatherapi/sunrise/3.0/moon', params)['properties']
        emit(service, point=name, date=params['date'], events={
            key: bool(p.get(key)) if key != 'moonphase' else finite(p.get(key))
            for key in ['moonrise', 'moonset', 'high_moon', 'low_moon', 'moonphase']})
    else:
        p = fetch('https://api.met.no/weatherapi/locationforecast/2.0/compact', params)['properties']
        rows = p['timeseries']
        instants = [r['data']['instant']['details'] for r in rows]
        emit(service, point=name, first=rows[0]['time'], last=rows[-1]['time'], n=len(rows),
             valid={key: sum(finite(row.get(key)) for row in instants)
                    for key in ['wind_speed', 'wind_from_direction', 'wind_speed_of_gust']})


def check(service, fn, *args, **options):
    try:
        fn(service, *args, **options)
    except HTTPError as exc:
        emit(service, point=args[0] if fn is met else 'batch', http=exc.code)
    except (URLError, OSError, KeyError, ValueError, IndexError, TypeError) as exc:
        emit(service, point=args[0] if fn is met else 'batch', error=type(exc).__name__)
    sleep(1)


if __name__ == '__main__':
    emit('start', utc=datetime.now(timezone.utc).isoformat(timespec='seconds'))
    check('wind', open_meteo, 'https://api.open-meteo.com/v1/forecast', WIND, wind_speed_unit='kn')
    check('sea', open_meteo, 'https://marine-api.open-meteo.com/v1/marine', SEA)
    for point in ['sira', 'ahwar', 'bab']:
        check('met', met, point)
        check('moon', met, point)
