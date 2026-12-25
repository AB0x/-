"""Convert Material round SVG icons (Apache-2.0) to VectorDrawables. usage: make_icons.py <svg dir> <res/drawable dir>"""
import re, sys, os
src, out = sys.argv[1], sys.argv[2]
ICONS = dict(back='arrow_forward', share='share', copy='content_copy', note='edit_note', pin='push_pin', save='bookmark_border', saved='bookmark',
  prev='chevron_right', next='chevron_left', shortcuts='bolt', index='layers', search='search', settings='settings', add='add', delete='delete_outline',
  check='check', drag='drag_handle', edit='edit', more='more_vert', text='text_fields', restore='restart_alt', tree='account_tree', close='close', up='arrow_upward', down='arrow_downward', download='file_download', send='ios_share', undo='undo', palette='palette', bar='view_sidebar', fold='expand_less', unfold='expand_more', remove='remove', radio_on='radio_button_checked', radio_off='radio_button_unchecked', box_on='check_box', box_off='check_box_outline_blank',
  s_sun='light_mode', s_moon='dark_mode', s_daynight='wb_twilight', s_mosque='mosque', s_bed='bed', s_book='menu_book', s_heart='favorite', s_star='star', s_food='restaurant', s_travel='flight', s_car='directions_car',
  s_water='water_drop', s_shield='shield', s_rain='umbrella', s_home='home', s_dua='volunteer_activism', s_people='people', s_clothes='checkroom', s_health='healing', s_public='public')
for name, svg in ICONS.items():
    s = open(os.path.join(src, svg + '.svg'), encoding='utf-8').read()
    paths = []
    for m in re.finditer(r'<(path|circle|rect)\b([^>]*)>', s):
        tag, a = m.group(1), dict(re.findall(r'([\w-]+)="([^"]*)"', m.group(2)))
        if a.get('fill') == 'none': continue
        if tag == 'path': paths.append(a['d'])
        elif tag == 'circle':
            x, y, r = float(a['cx']), float(a['cy']), float(a['r'])
            paths.append(f'M{x-r},{y}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0z')
        else:
            x, y, w, h = (float(a.get(k, 0)) for k in ('x', 'y', 'width', 'height'))
            paths.append(f'M{x},{y}h{w}v{h}h{-w}z')
    assert paths and 'viewBox="0 0 24 24"' in s, name
    mirror = ''
    body = ''.join(f'    <path android:fillColor="#FFFFFFFF" android:pathData="{p}"/>\n' for p in paths)
    open(os.path.join(out, f'ic_{name}.xml'), 'w').write(
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"{mirror}>\n{body}</vector>\n')
print(len(ICONS), 'icons')
