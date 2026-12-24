"""Small land-station forecast benchmark and separate sea-level timing cross-check.
The port's *published tide tables* are interpreted separately in the study.
This is not verification of conditions offshore. No device input or credentials.
"""
import csv
from datetime import datetime
import io
import math
from statistics import mean
from urllib.error import URLError, HTTPError
from time import sleep
from urllib.parse import urlencode
from urllib.request import Request, urlopen

from probe import UA, check, emit, fetch, finite

MODELS = ['ecmwf_ifs', 'gfs_global', 'ecmwf_ifs025']
LEADS = [1, 2, 3]


def observations(month):
    query = {'data': 'sknt,drct', 'network': 'YE__ASOS', 'station': 'OYAA',
             'sts': f'2026-{month:02}-01T00:00:00Z', 'ets': f'2026-{month+1:02}-01T00:00:00Z',
             'format': 'onlycomma', 'tz': 'UTC', 'report_type': '3'}
    url = 'https://mesonet.agron.iastate.edu/cgi-bin/request/asos.py?' + urlencode(query)
    with urlopen(Request(url, headers={'User-Agent': UA}), timeout=25) as f:
        text = f.read().decode('utf-8-sig')
    obs = {}
    for row in csv.DictReader(line for line in io.StringIO(text) if not line.startswith('#')):
        if row.get('station') != 'OYAA':
            continue
        dt = datetime.fromisoformat(row['valid'])
        if dt.day > 30 or dt.minute or dt.second or dt.month != month or dt.year != 2026:
            continue
        try:
            speed = float(row['sknt'])
        except ValueError:
            continue
        try:
            direction = float(row['drct'])
        except ValueError:
            direction = None
        if finite(speed) and speed >= 0:
            obs[dt.isoformat(timespec='minutes')] = (speed, direction)
    return obs


def forecast(service, month, model, series):
    fields = [f'wind_{key}_10m_previous_day{d}' for d in LEADS for key in ['speed', 'direction']]
    params = {'latitude': 12.8295, 'longitude': 45.0288, 'timezone': 'GMT',
              'start_date': f'2026-{month:02}-01', 'end_date': f'2026-{month:02}-30',
              'hourly': ','.join(fields), 'wind_speed_unit': 'kn', 'models': model,
              'cell_selection': 'land'}
    url = 'https://previous-runs-api.open-meteo.com/v1/forecast'
    try:
        res = fetch(url, params, timeout=30)
    except HTTPError:
        raise
    except (TimeoutError, URLError):
        # Retry once on transport errors only.
        sleep(3)
        res = fetch(url, params, timeout=30)
    data = res['hourly']
    if res['hourly_units'][fields[0]] != 'kn' or res['utc_offset_seconds'] != 0:
        raise ValueError('units')
    for day in LEADS:
        speeds = data[f'wind_speed_10m_previous_day{day}']
        dirs = data[f'wind_direction_10m_previous_day{day}']
        valid = {t: (s, a) for t, s, a in zip(data['time'], speeds, dirs) if finite(s)}
        if valid:
            series[model, day] = valid
    emit(service, month=month, model=model, grid=[res['latitude'], res['longitude']],
         hours=[len(series.get((model, d), {})) for d in LEADS])


def score(obs, fc, times, direction_times):
    delta = [fc[t][0] - obs[t][0] for t in times]
    angles = [abs((fc[t][1] - obs[t][1] + 180) % 360 - 180) for t in direction_times]
    days = [[t for t in times if t[:10] == date] for date in sorted({t[:10] for t in times})]
    peaks = [max(fc[t][0] for t in d) - max(obs[t][0] for t in d) for d in days if len(d) == 24]
    strongest = [fc[t][0] - obs[t][0] for t in times if obs[t][0] >= 15]
    return dict(complete_days=len(peaks), peak_mae=round(mean(map(abs, peaks)), 2) if peaks else None,
                peak_bias=round(mean(peaks), 2) if peaks else None, strong_n=len(strongest),
                strong_bias=round(mean(strongest), 2) if strongest else None,
                n=len(delta), mae=round(mean(map(abs, delta)), 2), bias=round(mean(delta), 2),
                p90=round(sorted(map(abs, delta))[math.ceil(len(delta)*.9)-1], 2),
                angle_n=len(angles), angle_mae=round(mean(angles), 1) if angles else None)


def wind(service, month):
    obs = observations(month)
    emit(service, month=month, station='OYAA', n=len(obs))
    if not obs:
        return
    series = {}
    for model in MODELS:
        check(model, forecast, month, model, series)
    times = sorted(set(obs).intersection(*(set(f) for f in series.values())))
    if len(series) != len(MODELS)*len(LEADS) or not times:
        emit(service, month=month, incomplete=True)
        return
    # Compare identical timestamps. Exclude light observed winds and missing directions.
    angle_times = [t for t in times if obs[t][0] >= 5 and finite(obs[t][1])
                   and all(finite(f[t][1]) for f in series.values())]
    emit(service, month=month, days=len({t[:10] for t in times}), hours=sorted({t[11:13] for t in times}),
         obs_mean_kn=round(mean(obs[t][0] for t in times), 2))
    for (model, day), values in series.items():
        emit(service, month=month, model=model, lead_hours=24*day,
             **score(obs, values, times, angle_times))


def level(service):
    params = {'latitude': '12.72,12.79,12.74', 'longitude': '44.98,44.98,45.08',
              'timezone': 'Asia/Aden', 'start_date': '2026-12-22', 'end_date': '2026-12-25',
              'cell_selection': 'sea', 'hourly': 'sea_level_height_msl'}
    items = fetch('https://marine-api.open-meteo.com/v1/marine', params)
    for name, res in zip(['entrance', 'inner', 'sira'], items):
        if res['utc_offset_seconds'] != 10800:
            raise ValueError('offset')
        h = res['hourly']['sea_level_height_msl']
        events = []
        for i, t in enumerate(res['hourly']['time']):
            if t[:10] not in ('2026-12-23', '2026-12-24') or not 0 < i < len(h)-1:
                continue
            a, b, c = h[i-1:i+2]
            if not all(map(finite, [a, b, c])):
                continue
            # One-hour sampling. Do not invent minute precision by interpolation.
            if a < b >= c or a > b <= c:
                events.append([t, 'H' if a < b else 'L'])
        emit(service, point=name, grid=[res['latitude'], res['longitude']],
             n=sum(map(finite, h)), extrema=events)


if __name__ == '__main__':
    check('level', level)
    for month in [7, 11]:
        check('airport', wind, month)
