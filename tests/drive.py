"""Drives the debug build on an emulator the way a person would: finds buttons by their Arabic labels and taps them."""
import os, re, subprocess, sys, time, traceback
import xml.etree.ElementTree as ET
OUT = sys.argv[1]; PKG = 'com.ab0x.adhkar'; log = open(f'{OUT}/results.txt', 'w', encoding='utf-8'); fails = 0
def say(*a):
    print(*a, flush=True); print(*a, file=log, flush=True)
def adb(*a, t=60, raw=False):
    r = subprocess.run(['adb', *a], capture_output=True, timeout=t); return r.stdout if raw else r.stdout.decode('utf-8', 'replace')
def sh(c, t=60): return adb('shell', c, t=t)
def shot(n): open(f'{OUT}/{n}.png', 'wb').write(adb('exec-out', 'screencap', '-p', raw=True))
def nodes():
    for _ in range(6):
        sh('rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml')
        x = adb('exec-out', 'cat', '/sdcard/u.xml', raw=True)
        if x.strip().startswith(b'<?xml'):
            r = []
            for e in ET.fromstring(x).iter('node'):
                b = list(map(int, re.findall(r'\d+', e.get('bounds'))))
                r.append(dict(text=e.get('text'), desc=e.get('content-desc'), b=b, click=e.get('clickable') == 'true', cls=e.get('class'), pkg=e.get('package')))
            w = [n for n in r if n['text'] == 'Wait' and n['pkg'] == 'android']  # a slow emulator, not the app
            if not w: return r
            x, y = mid(w[0]); sh(f'input tap {x} {y}')
        time.sleep(1)
    raise RuntimeError('no ui dump')
def find(label, ns=None, exact=True):
    for n in reversed(ns or nodes()):  # panels and the rail come after the content under them
        for k in ('desc', 'text'):
            if n[k] == label or (not exact and label in n[k]): return n
def mid(n): return (n['b'][0] + n['b'][2]) // 2, (n['b'][1] + n['b'][3]) // 2
def tap(label, exact=True, wait=.7):
    n = find(label, exact=exact)
    if not n: raise RuntimeError(f'not on screen: {label}')
    x, y = mid(n); sh(f'input tap {x} {y}'); time.sleep(wait); return n
def check(name, ok, info=''):
    global fails
    fails += not ok; say('PASS' if ok else 'FAIL', name, info)
def step(f):
    global fails
    try: f()
    except Exception as e:
        fails += 1; say('FAIL', f.__name__, repr(e)); shot('fail_' + f.__name__); traceback.print_exc(file=log)
        start()
def start(extra=''):
    sh(f'am force-stop {PKG}'); sh(f'am start -W -n {PKG}/com.ab0x.adhkar.MainActivity {extra}'); time.sleep(1.5)
def texts(): return [n['text'] for n in nodes() if n['text']]
W, H = map(int, re.findall(r'(\d+)x(\d+)', sh('wm size'))[-1])

def right_side(where):
    """Every button must be in the right half. Full-width list rows and text are not buttons."""
    bad = [(n['desc'] or n['text'], n['b']) for n in nodes() if n['click'] and n['pkg'] == PKG and n['b'][2] - n['b'][0] < W * .6 and mid(n)[0] < W / 2 and n['cls'] not in ('android.widget.TextView', 'android.widget.SeekBar')]
    check(f'buttons on the right: {where}', not bad, bad)

top_y = {}
def order_on_bar(name, want):
    ns = nodes(); ys = [mid(find(w, ns))[1] for w in want]; top_y[name] = ys[0]
    check(f'bar order on {name}', ys == sorted(ys), ys); check(f'button names shown on {name}', all(any(n['text'] == w and n['b'][0] > W * .75 for n in ns) for w in want))
def home():
    start(); shot('01_home'); right_side('home'); order_on_bar('home', ['المختصرات', 'الفهرس', 'المحفوظات', 'الملاحظات', 'بحث', 'الإعدادات'])
    check('sample notice shown', find('لم تُنقل بعد', exact=False) is not None)
def shortcuts_panel():
    tap('المختصرات'); shot('02_shortcuts_panel'); right_side('panel')
    tap('سورة الملك'); check('shortcut opens chapter', find('١ من ٣') is not None); shot('03_reader_mulk'); right_side('reader')
    order_on_bar('reader', ['المختصرات', 'الفهرس', 'التالي', 'السابق', 'حفظ', 'ملاحظة']); check('shortcuts button at the same height everywhere', abs(top_y['home'] - top_y['reader']) < 6, top_y)
def paging():
    y = int(H * .4); sh(f'input swipe {int(W*.15)} {y} {int(W*.7)} {y} 180'); time.sleep(.8)
    check('swipe right goes to next page', find('٢ من ٣') is not None)
    tap('التالي'); check('next button', find('٣ من ٣') is not None)
    sh(f'input swipe {int(W*.7)} {y} {int(W*.15)} {y} 180'); time.sleep(.8)
    check('swipe left goes back a page', find('٢ من ٣') is not None)
    for ms in (60, 90, 120): sh(f'input swipe {int(W*.15)} {y} {int(W*.6)} {y} {ms}'); time.sleep(.7); sh(f'input swipe {int(W*.6)} {y} {int(W*.15)} {y} {ms}'); time.sleep(.7)
    check('quick flicks all count', find('٢ من ٣') is not None)
    tap('السابق'); check('previous button', find('١ من ٣') is not None)
def bookmark_note():
    tap('حفظ'); check('bookmark lit', find('محفوظة') is not None)
    tap('ملاحظة', wait=1.5); sh('input text "test%snote"'); time.sleep(.5); shot('04_note'); tap('تم')
    [sh(f'input swipe {W//3} {int(H*.75)} {W//3} {int(H*.2)} 150') for _ in range(3)]; time.sleep(1); check('note shown on page', find('test note') is not None); shot('05_reader_marked')
    tap('نسخ'); shot('06_copied')
def select_part():
    n = max((n for n in nodes() if n['cls'] == 'android.widget.TextView' and n['pkg'] == PKG), key=lambda n: len(n['text']))
    x, y = mid(n); sh(f'input swipe {x} {n["b"][1]+150} {x} {n["b"][1]+150} 900'); time.sleep(1); shot('07_select_part')
    check('copy menu in Arabic', find('نسخ') is not None and find('مشاركة') is not None)
    sh('input keyevent 4'); time.sleep(.5)
def ink_in(png):
    from PIL import Image
    m = Image.open(f'{OUT}/{png}.png').convert('L').crop((40, int(H * .16), int(W * .8), int(H * .42))); h = m.histogram(); return sum(h[:110]) / sum(h)
def slide(label, part):
    """Drag a slider to a part of its length; it grows from right to left."""
    n = [n for n in nodes() if n['desc'] == label and n['cls'] == 'android.widget.SeekBar'][0]; x0, y0, x1, y1 = n['b']; pad = 60
    now = find(label, [m for m in nodes() if m['cls'] != 'android.widget.SeekBar']); y = (y0 + y1) // 2
    sh(f'input swipe {(x0 + x1) // 2} {y} {int(x1 - pad - (x1 - x0 - 2 * pad) * part)} {y} 500'); time.sleep(.6)
def customise():
    tap('الشكل'); shot('08_custom_text'); right_side('customise'); check('tabs on the bar', find('الألوان') is not None and find('الشريط') is not None)
    before = {n['text']: n['b'] for n in nodes() if len(n['text']) > 200}
    slide('سُمك الخط', 0); shot('08a_thin'); slide('سُمك الخط', 1); shot('08b_thick'); a, c = ink_in('08a_thin'), ink_in('08b_thick')
    after = {n['text']: n['b'] for n in nodes() if len(n['text']) > 200}
    check('thickness slider darkens the letters', c > a * 1.12, (round(a, 4), round(c, 4))); check('thicker, not bigger', before == after, (list(before.values()), list(after.values())))
    tap('خط أعرض'); shot('08c_wide_face'); tap('خط أميري')
    tap('الشريط'); shot('08d_custom_bar'); w0 = find('النص')['b']; slide('عرض الشريط', 0); shot('08e_slim'); w1 = find('النص')['b']; slide('عرض الشريط', 1); slide('حجم الأيقونات', 1); shot('08f_wide'); w2 = find('النص')['b']
    check('bar width follows the slider', w1[2] - w1[0] < w0[2] - w0[0] < w2[2] - w2[0], (w0, w1, w2)); c0 = find('عرض الشريط', [n for n in nodes() if n['cls'] == 'android.widget.SeekBar'])['b']; check('card stays on screen beside a wide bar', c0[0] >= 40 and c0[2] <= w2[0], c0); slide('البعد عن أسفل الشاشة', .6); shot('08g_lift'); check('buttons lift', find('النص')['b'][1] < w2[1] - 100)
    tap('استعادة الشكل الأول', wait=1.5); size = lambda: (lambda t, c: (t['b'][2] - t['b'][0], c['b'][1] - t['b'][1]))(find('النص'), find('الألوان'))
    s0 = size(); slide('طول الشريط', .6); s1 = size(); shot('08l_long'); check('bar gets longer', s1[1] > s0[1] * 1.2 and s1[0] == s0[0], (s0, s1)); slide('طول الشريط', .1)
    s0 = size(); slide('حجم الشريط كله', .7); s1 = size(); shot('08m_whole'); check('whole bar grows', s1[0] > s0[0] * 1.2 and s1[1] > s0[1] * 1.15, (s0, s1)); slide('حجم الشريط كله', .3)
    s0 = size(); g = mid(find('تغيير حجم الشريط بالسحب')); sh(f'input swipe {g[0]} {g[1]} {g[0] - 70} {g[1] - 200} 700'); time.sleep(.6); s1 = size(); shot('08n_grip'); g2 = mid(find('تغيير حجم الشريط بالسحب'))
    check('dragging the corner resizes the bar', s1[0] > s0[0] + 50 and s1[1] > s0[1] + 60, (s0, s1)); check('handle stays under the finger', abs(g2[0] - g[0] + 70) < 14 and abs(g2[1] - g[1] + 200) < 30, (g, g2))
    tap('الألوان'); shot('08h_colours'); tap('فجر'); shot('08i_dawn'); tap('استعادة الشكل الأول', wait=1.5); shot('08j_reset'); tap('تم'); time.sleep(.6); shot('08k_after')
    check('back to reading', find('نسخ') is not None and find('الفهرس') is not None)
def pearl():
    sh('settings put global animator_duration_scale 1; settings put global transition_animation_scale 1; settings put global window_animation_scale 1'); start(); time.sleep(2)
    from PIL import Image, ImageChops
    f0 = int(re.search(r'Total frames rendered: (\d+)', sh(f'dumpsys gfxinfo {PKG}')).group(1)); shot('41_pearl_0'); time.sleep(1); shot('41_pearl_1'); time.sleep(40); shot('41_pearl_41')
    f1 = int(re.search(r'Total frames rendered: (\d+)', sh(f'dumpsys gfxinfo {PKG}')).group(1))
    box = (0, int(H * .1), int(W * .8), H - 100); im = [Image.open(f'{OUT}/41_pearl_{k}.png').convert('RGB').crop(box) for k in (0, 1, 41)]
    d = lambda a, b: max(e[1] for e in ImageChops.difference(a, b).getextrema()); check('colour drift unseen in a second', d(im[0], im[1]) <= 2, d(im[0], im[1])); check('colour drift over 40 s', 1 <= d(im[0], im[2]) <= 14, d(im[0], im[2]))
    def spread(m):  # difference between the two tones across the page, blank margin only
        m = m.crop((2, 0, 12, m.height)); t, b = m.crop((0, 0, 10, 40)).resize((1, 1)).getpixel((0, 0)), m.crop((0, m.height - 40, 10, m.height)).resize((1, 1)).getpixel((0, 0)); return t, b
    say('tones', spread(im[0]), spread(im[2]))
    check('drift costs few redraws', f1 - f0 < 200, f1 - f0); sh('settings put global animator_duration_scale 0; settings put global transition_animation_scale 0; settings put global window_animation_scale 0')
def order():
    return [n['desc'].replace('تغيير ترتيب ', '') for n in nodes() if n['desc'].startswith('تغيير ترتيب ')]
def edit_shortcuts():
    start(); tap('المختصرات'); tap('تعديل القائمة'); shot('09_edit'); right_side('edit'); a = order(); say('before', a)
    tap('إضافة'); tap('سورة الناس'); tap('أدعية من القرآن') if find('أدعية من القرآن') else None; shot('10_pick'); tap('تم')
    b = order(); say('added', b); check('added to list', 'سورة الناس' in b and len(b) > len(a))
    h1, h3 = find('تغيير ترتيب ' + b[0]), find('تغيير ترتيب ' + b[2]); (x, y1), (_, y3) = mid(h1), mid(h3)
    sh(f'input motionevent DOWN {x} {y1}')
    for k in range(1, 9): sh(f'input motionevent MOVE {x} {y1 + (y3 - y1) * k // 8}')
    time.sleep(.3); shot('11_dragging'); sh(f'input motionevent UP {x} {y3}'); time.sleep(.6)
    c = order(); say('dragged', c); check('drag reorders', c[2] == b[0] and c[0] == b[1])
    tap(c[0]); shot('12_item_menu'); right_side('item menu'); tap('تغيير الرمز'); shot('13_icons'); tap('نجمة')
    tap(c[0]); tap('تغيير الاسم', wait=1.5); sh('input text X1'); time.sleep(.4); shot('14_rename'); tap('حفظ الاسم')
    d = order(); say('renamed', d); check('rename', d[0].endswith('X1'))
    tap(d[1]); tap('حذف', wait=.3); tap('تراجع'); check('undo delete', order() == d)
    tap(d[1]); tap('حذف'); shot('15_deleted'); d = d[:1] + d[2:]; check('delete', order() == d)
    start(); tap('المختصرات'); shot('16_panel_after'); t = texts(); check('kept after restart', all(s in t for s in d), d)
    s = sh('dumpsys shortcut'); check('launcher shortcuts follow', 'X1' in s)
def add_from_reader():
    start(); tap('سورة الفلق'); tap('المختصرات'); shot('17_reader_panel'); tap('إضافة هذا الفصل'); time.sleep(.5); tap('المختصرات')
    check('add from reader', find('إزالة هذا الفصل') is not None); sh('input keyevent 4'); time.sleep(.5)
def lists():
    start(); tap('المحفوظات'); shot('18_saved'); right_side('saved'); check('bookmark listed', find('سورة الملك', exact=False) is not None)
    tap('الملاحظات'); shot('19_notes'); right_side('notes'); check('note listed', find('test note', exact=False) is not None)
    sh('input keyevent 4'); time.sleep(.6); check('back returns to index', find('آية الكرسي') is not None)
def search():
    for q in ('الكتاب', 'السماوات', 'ربنا'):
        start(f'--es q {q}'); time.sleep(1); n = find('عدد الصفحات', exact=False); check(f'search {q}', n is not None, n and n['text'])
    shot('20_search'); sh('input keyevent 111'); time.sleep(.5)
    tap('دعاء الثبات على الهدى'); check('opens the result', find('١ من ١') is not None); time.sleep(1); shot('21_from_search')
def others():
    start(); tap('الإعدادات'); shot('22_settings'); right_side('settings'); tap('الخلفية: فاتح أو داكن أو بيج أو مخطوطة'); tap('داكن', wait=2); shot('23_settings_dark'); tap('تم'); time.sleep(.6)
    sh('input keyevent 4'); time.sleep(.7); shot('24_home_dark'); tap('المختصرات'); shot('25_panel_dark'); tap('آية الكرسي'); shot('26_reader_dark')
    sh('cmd uimode night yes'); start('--ei theme 0'); time.sleep(1); shot('30_follow_dark'); sh('cmd uimode night no'); time.sleep(1.5); shot('31_follow_light')
def other_sizes():
    sh('wm size 720x1280; wm density 320'); start(); tap('آية الكرسي'); shot('32_small_reader'); tap('المختصرات'); shot('33_small_panel'); sh('wm size reset; wm density reset')
    sh('settings put system accelerometer_rotation 0; settings put system user_rotation 1'); start(); time.sleep(1); shot('34_landscape'); b = find('المختصرات')['b']; check('buttons clear of the status bar on its side', b[1] >= 60 and find('الإعدادات') is not None, b); sh('settings put system user_rotation 0'); time.sleep(1)
def grounds():
    start(); tap('الإعدادات'); tap('الخلفية: فاتح أو داكن أو بيج أو مخطوطة'); tap('بيج مريح للعين', wait=1.5); shot('45_beige_panel'); tap('تم'); time.sleep(.5); start(); shot('45_beige_home'); tap('آية الكرسي'); shot('45_beige_reader')
    tap('الشكل'); tap('الألوان'); tap('مخطوطة قديمة', wait=1.5); shot('46_scroll_panel'); tap('تم'); time.sleep(.5); shot('46_scroll_reader'); start(); shot('46_scroll_home'); tap('المختصرات'); shot('46_scroll_shortcuts'); tap('سورة الملك'); time.sleep(.5); shot('46_scroll_mulk')
    start('--es q الصلاة'); time.sleep(1.5); sh('input keyevent 111'); time.sleep(.5); shot('46_scroll_search'); start(); tap('الإعدادات'); shot('46_scroll_settings')
    from PIL import Image
    px = lambda n: Image.open(f'{OUT}/{n}.png').convert('RGB').crop((int(W * .3), int(H * .75), int(W * .6), int(H * .8))); b, s = px('45_beige_reader'), px('46_scroll_reader')
    m = b.resize((1, 1)).getpixel((0, 0)); check('beige ground', m[0] > 235 and 20 < m[0] - m[2] < 60, m); m = s.resize((1, 1)).getpixel((0, 0)); check('scroll ground', 200 < m[0] < 245 and 45 < m[0] - m[2] < 100, m)
    r = [h - l for l, h in s.getextrema()]; check('texture there but calm', 6 <= max(r) <= 60, r)
    sh('settings put system accelerometer_rotation 0; settings put system user_rotation 1'); start(); time.sleep(1); shot('46_scroll_landscape'); sh('settings put system user_rotation 0'); time.sleep(1); start('--ei theme 0')
def scroll_bar():
    start(); time.sleep(1); x, down = 34, int(H * .3); bar = find('المختصرات')['b'][0]
    first = lambda: min(int(re.match(r'\d+', n['text']).group()) for n in nodes() if re.match(r'\d+- .*تجريبي$', n['text']))
    sh(f'input swipe {W // 2} {int(H * .7)} {W // 2} {int(H * .5)} 200; input swipe {bar - 45} 230 {bar - 45} {230 + down} 600'); time.sleep(.8); a = texts(); shot('47_right_side'); check('nothing to grab beside the buttons', find('145- باب تجريبي') is None and find('المختصرات') is not None and any('مقدمة' in t or 'أذكار' == t for t in a), a[:6])
    start(); time.sleep(1); sh(f'input swipe {W // 2} {int(H * .7)} {W // 2} {int(H * .55)} 200; screencap -p /sdcard/s.png; input swipe {x} 215 {x} {int(H * .985)} 900'); time.sleep(.8); open(f'{OUT}/48_left_thumb.png', 'wb').write(adb('exec-out', 'cat', '/sdcard/s.png', raw=True)); shot('48_left_end')
    check('left scroll bar reaches the end', find('145- باب تجريبي') is not None, texts()[:4])
def logged(k): return re.findall(k + r' (\S+)', sh('logcat -d -s ADHKAR'))
def daily():
    sh('logcat -c'); start(); tap('الإعدادات'); tap('إشعار من «كتاب جامع الدعاء»: متوقف'); shot('50_daily_off'); right_side('daily'); slide('عدد المرات', .25); time.sleep(1.5); shot('51_daily_ask')
    check('permission asked only now', find('Allow') is not None); tap('Allow', wait=1.5); shot('52_daily_on'); t = texts(); check('times shown', any(x.startswith('الأوقات تقريبًا: ٨ ص، ') and x.endswith('، ٩ م') for x in t), t); say(logged('DAILY NEXT'))
    check('alarm set', 'SHOW_HADITH' in sh('dumpsys alarm')); tap('أظهر حديثًا الآن', wait=1.5); ids = logged('DAILY SHOWN'); check('shown now', len(ids) == 1, ids)
    import json; c = json.loads(adb('exec-out', 'run-as', PKG, 'cat', 'files/content.json', raw=True).decode('utf-8')); page = {f"{h['id']}#{i}": (b['title'], h['title'], p) for b in c['books'] for h in b['chapters'] for i, p in enumerate(h['pages'])}
    b, h, p = page[ids[0]]; check('from the right book', b == 'كتاب جامع الدعاء', (b, h)); sh('input keyevent 3; cmd statusbar expand-notifications'); time.sleep(2); shot('53_shade')
    flat = lambda s: re.sub(r'\s+', ' ', s).strip(); n = [x for x in nodes() if x['text'] and (flat(x['text']) in flat(p['body']) or flat(p['body']) in flat(x['text'])) and len(x['text']) > 8]; check('text in the notification is the text of the page', bool(n), [x['text'][:60] for x in n])
    x, y = mid(find(p['title'] or h)); sh(f'input tap {x} {y}'); time.sleep(2.5); shot('54_opened'); check('tap opens the page', any(flat(x) == flat(p['body']) for x in texts()))
    sh('input keyevent 3'); adb('root'); time.sleep(4); adb('wait-for-device'); at = logged('DAILY NEXT')[-1]; sh('settings put global auto_time 0'); d = re.match(r'(\d+)-(\d+)-(\d+)T(\d+):(\d+)', at).groups(); import datetime as dt
    w = dt.datetime(*map(int, d)) - dt.timedelta(minutes=2); say('alarm', at, 'clock now', sh(f'date {w:%m%d%H%M%Y}.30').strip())
    for _ in range(30):
        time.sleep(10)
        if len(logged('DAILY SHOWN')) > 1: break
    ids = logged('DAILY SHOWN'); say(sh('date').strip(), ids, logged('DAILY NEXT')); check('arrives by itself at its time', len(ids) == 2 and ids[0] != ids[1], ids)
    k = len(logged('DAILY NEXT')); check('next time set after showing', logged('DAILY NEXT')[-1] > at, logged('DAILY NEXT')[-2:]); sh(f'am broadcast -a android.intent.action.BOOT_COMPLETED -p {PKG}'); time.sleep(3); check('set again after a restart', len(logged('DAILY NEXT')) == k + 1)
    start(); tap('الإعدادات'); tap('إشعار من «كتاب جامع الدعاء»', exact=False); tap('الكتاب: كتاب جامع الدعاء'); shot('55_daily_books'); sh('input keyevent 4'); time.sleep(.5); tap('إشعار من «كتاب جامع الدعاء»', exact=False); slide('عدد المرات', -.05); time.sleep(.6); check('off cancels the alarm', find('متوقف') is not None and 'SHOW_HADITH' not in re.sub(r'(?s)(Past-due|Alarm Stats|Recent|Top).*', '', sh('dumpsys alarm').split('Alarm Stats')[0]))
def original():
    start(); tap('لم تُنقل بعد', exact=False); shot('27_import_missing'); check('says original is missing', find('المتجر') is not None)
    say(adb('install', 'stub.apk', t=120).strip())
    sh(f'am force-stop {PKG}'); sh('logcat -c'); sh(f'am start -W -n {PKG}/com.ab0x.adhkar.MainActivity')  # opening the app is all the user does
    for _ in range(20):
        if find('اكتمل نقل «حصن المؤمن»'): break
        time.sleep(1)
    shot('28_imported'); check('import runs by itself', find('اكتمل نقل «حصن المؤمن»') is not None); say(sh('logcat -d -s ADHKAR'))
    import json, sqlite3
    c = json.loads(adb('exec-out', 'run-as', PKG, 'cat', 'files/content.json', raw=True).decode('utf-8'))
    got = {int(p['no']): (p['title'], p['body'], p['notes'], int(h['id'][1:]), h['title'], b['title']) for b in c['books'] for h in b['chapters'] for p in h['pages']}
    d = sqlite3.connect('tests/stub/src/main/assets/hisnulmumin.sqlite')
    want = {r[0]: r[1:] for r in d.execute("select c.id, c.title, c.content, ifnull(c.footnote,''), c.category_id, k.name, k.section from contents c join category k on k.id=c.category_id")}
    bad = [i for i in want if i not in got or got[i][:5] != want[i][:5]]
    check('every page identical to the source', len(got) == len(want) == 383 and not bad, (len(got), bad[:5]))
    import re as r2
    heads = dict(r2.findall(r'name="header(\d+)">([^<]*)<', open('tests/stub/src/main/res/values/strings.xml', encoding='utf-8').read()))
    wrong = [i for i in want if got[i][5] != heads[str(int(want[i][5]))]]
    check('every chapter under its own book', not wrong, wrong[:5])
    tap('تم'); shot('35_book_index'); check('notice gone', find('لم تُنقل بعد', exact=False) is None); right_side('book index')
    tap('المختصرات'); shot('36_book_shortcuts'); t = texts(); check('new shortcuts', 'أذكار الصباح والمساء' in t and 'أذكار الصلاة' in t and 'أذكار النوم' in t, t)
    tap('أذكار الصلاة'); time.sleep(.5); shot('37_book_section'); check('book shortcut opens its section', find('3- أذكار الركوع') is not None or find('كتاب أذكار الصلاة') is not None)
    tap('3- أذكار الركوع'); shot('38_book_page'); tap('رجوع')
    tap('الإعدادات'); [sh(f'input swipe {W//3} {int(H*.8)} {W//3} {int(H*.2)} 150') for _ in range(2)]; time.sleep(1); shot('39_settings_end'); tap('رموز مصادر الأحاديث'); shot('40_symbols'); sh('input keyevent 4'); time.sleep(.5)
    for q, want in (('أذان', '10- ما يقول من سمع المؤذن'), ('الاذان', '10- ما يقول من سمع المؤذن'), ('سيارة', '6- تكبير المسافر إذا صعد وتسبيحة إذا هبط'), ('مكتئب', '2- دعاء الكرب والدعاء عند الأمور المهمة'), ('صداع', '1- ما يقوله المريض وما يقال عنده ويُقرأ عليه')):
        start(f'--es q {q}'); time.sleep(2.5); t = [n['text'] for n in nodes() if n['text'] and n['pkg'] == PKG]; check(f'search by meaning: {q}', bool(t) and t[0] == want, t[:2])
        if q == 'مكتئب': check('both chapters on sorrow listed', '3- دعاء الهم' in t and any('قريب في المعنى' in x for x in t), t)
        if q in ('أذان', 'مكتئب'): sh('input keyevent 111'); time.sleep(.5); shot('42_search_' + ('adhan' if q == 'أذان' else 'mood'))
    ready = re.findall(r'SEARCH READY (\d+) ms, (\d+) words', sh('logcat -d -s ADHKAR')); check('search ready quickly', bool(ready) and int(ready[-1][0]) < 5000, ready[-3:])
    adb('uninstall', 'com.alburaawi.hisnulmumin'); start(); check('texts stay after removing the original', find('ترجمة المؤلف') is not None)
def old_report():
    say(adb('install', 'stub.apk', t=120).strip()); start('--ez report true'); time.sleep(5)
    r = sh(f'run-as {PKG} cat cache/share/hisn-almumin-report.txt'); check('report built', 'contents rows=383' in r, len(r))

say('screen', W, H, adb('install', '-r', 'app/build/outputs/apk/debug/app-debug.apk', t=180).strip())
sh('settings put secure immersive_mode_confirmations confirmed; settings put global hide_error_dialogs 1'); time.sleep(20); start(); sh('input keyevent 4')
for f in (home, pearl, home, shortcuts_panel, paging, bookmark_note, select_part, customise, edit_shortcuts, add_from_reader, lists, search, others, grounds, other_sizes, original, scroll_bar, daily, old_report): step(f)
c = sh('logcat -d -b crash'); open(f'{OUT}/crash.txt', 'w').write(c); check('no crash', PKG not in c)
say('FAILS', fails)
