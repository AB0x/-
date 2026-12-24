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
    bad = [(n['desc'] or n['text'], n['b']) for n in nodes() if n['click'] and n['pkg'] == PKG and n['b'][2] - n['b'][0] < W * .6 and mid(n)[0] < W / 2 and n['cls'] != 'android.widget.TextView']
    check(f'buttons on the right: {where}', not bad, bad)

def home():
    start(); shot('01_home'); right_side('home')
    check('sample notice shown', find('لم تُنقل بعد', exact=False) is not None)
def shortcuts_panel():
    tap('المختصرات'); shot('02_shortcuts_panel'); right_side('panel')
    tap('سورة الملك'); check('shortcut opens chapter', find('١ من ٣') is not None); shot('03_reader_mulk'); right_side('reader')
def paging():
    y = int(H * .4); sh(f'input swipe {int(W*.15)} {y} {int(W*.7)} {y} 180'); time.sleep(.8)
    check('swipe right goes to next page', find('٢ من ٣') is not None)
    tap('التالي'); check('next button', find('٣ من ٣') is not None)
    sh(f'input swipe {int(W*.7)} {y} {int(W*.15)} {y} 180'); time.sleep(.8)
    check('swipe left goes back a page', find('٢ من ٣') is not None)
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
def font():
    tap('الخط'); tap('تكبير'); tap('تكبير'); shot('08_font_panel'); tap('تصغير'); tap('تصغير'); sh('input keyevent 4'); time.sleep(.5)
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
    tap('أدعية من القرآن ‹ دعاء الثبات على الهدى'); check('opens the result', find('١ من ١') is not None); time.sleep(1); shot('21_from_search')
def others():
    start(); tap('الإعدادات'); shot('22_settings'); right_side('settings'); tap('داكن', wait=2.5); shot('23_settings_dark')
    sh('input keyevent 4'); time.sleep(.7); shot('24_home_dark'); tap('المختصرات'); shot('25_panel_dark'); tap('آيات في فضل الذكر'); shot('26_reader_dark')
    sh('cmd uimode night yes'); start('--ei theme 0'); time.sleep(1); shot('30_follow_dark'); sh('cmd uimode night no'); time.sleep(1.5); shot('31_follow_light')
def other_sizes():
    sh('wm size 720x1280; wm density 320'); start(); tap('آية الكرسي'); shot('32_small_reader'); tap('المختصرات'); shot('33_small_panel'); sh('wm size reset; wm density reset')
    sh('settings put system accelerometer_rotation 0; settings put system user_rotation 1'); start(); time.sleep(1); shot('34_landscape'); sh('settings put system user_rotation 0'); time.sleep(1)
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
    adb('uninstall', 'com.alburaawi.hisnulmumin'); start(); check('texts stay after removing the original', find('ترجمة المؤلف') is not None)
def old_report():
    say(adb('install', 'stub.apk', t=120).strip()); start('--ez report true'); time.sleep(5)
    r = sh(f'run-as {PKG} cat cache/share/hisn-almumin-report.txt'); check('report built', 'contents rows=383' in r, len(r))

say('screen', W, H, adb('install', '-r', 'app/build/outputs/apk/debug/app-debug.apk', t=180).strip())
sh('settings put secure immersive_mode_confirmations confirmed; settings put global hide_error_dialogs 1'); time.sleep(20); start(); sh('input keyevent 4')
for f in (home, shortcuts_panel, paging, bookmark_note, select_part, font, edit_shortcuts, add_from_reader, lists, search, others, other_sizes, original, old_report): step(f)
c = sh('logcat -d -b crash'); open(f'{OUT}/crash.txt', 'w').write(c); check('no crash', PKG not in c)
say('FAILS', fails)
