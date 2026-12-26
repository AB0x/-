"""Test data with the original's layout (383 pages, 145 chapters) and placeholder texts full of awkward characters."""
import os, random, sqlite3
from xml.sax.saxutils import escape
HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'stub/src/main'); random.seed(7)
STARTS = [1, 5, 14, 24, 36, 38, 40, 43, 45, 47, 48, 60, 69, 76, 82, 86, 94, 97, 103, 106, 112, 119, 143]
NAMED = {1: 'ترجمة المؤلف', 2: 'مقدمة الطبعة الرابعة', 3: 'مقدمة الطبعة الثانية', 4: 'مقدمة الطبعة الأولى', 5: 'فضل الذكر', 6: '1- فضل التسبيح والتحميد والتكبير والتهليل',
         26: '3- أذكار الركوع', 49: '2- دعاء الكرب والدعاء عند الأمور المهمة', 60: '1- ما يقوله المريض وما يقال عنده ويُقرأ عليه',
         23: '10- ما يقول من سمع المؤذن', 92: '6- تكبير المسافر إذا صعد وتسبيحة إذا هبط', 101: '3- دعاء الهم'}
HEAD = {0: 'عنوان تجريبي لترجمة المؤلف', 1: 'المقدمة', 2: 'الذكر', 4: 'كتاب أذكار الصلاة', 6: 'كتاب أذكار الصباح والمساء', 7: 'كتاب أذكار النوم',
        11: 'كتاب الأذكار والدعوات للأمور العارضات', 12: 'كتاب أذكار المرض والموت وما يتعلق بهما', 16: 'كتاب أذكار المسافر', 20: 'كتاب السلام والاستئذان وتشميت العاطس وما يتعلق بها', 23: 'كتاب جامع الدعاء'}
BITS = ['نَصٌّ تَجْرِيبِيٌّ', 'نصّ للفحص', '«قوس»', '﴿قوس﴾', 'ﷺ', '(71)', '[44]-', '1438هـ', '"اقتباس"', "'مفرد'", 'خط\\مائل', '</div>', '&amp;', '{"a":1}', 'مـــد', 'ٱلرَّسۡمُ', 'هُدࣰى', '٣/٤', '\t', '\u200f', '\u00a0', '😀', '\n', '\r\n', '  ', 'لَا', 'الإِِعادة']
def text(n): return ''.join(random.choice(BITS) + random.choice([' ', '', '\n', '، ']) for _ in range(n))
p = f'{HERE}/assets/hisnulmumin.sqlite'; os.makedirs(os.path.dirname(p), exist_ok=True); os.makedirs(f'{HERE}/res/values', exist_ok=True)
if os.path.exists(p): os.remove(p)
d = sqlite3.connect(p)
d.executescript('''CREATE TABLE "properties" (`id` INTEGER, `property` TEXT, `value` INTEGER NOT NULL, PRIMARY KEY(id));
CREATE TABLE `category` (`id` INTEGER, `section` TEXT, `name` TEXT, PRIMARY KEY(`id`));
CREATE TABLE "contents" (`id` INTEGER, `title` TEXT, `title_id` INTEGER, `content` TEXT, `footnote` TEXT, `notes` INTEGER, `bookmarked` INTEGER, `category_id` INTEGER, `section_id` TEXT, PRIMARY KEY(`id`));''')
sec = lambda c: f'{sum(s <= c for s in STARTS):02d}'
for c in range(1, 146): d.execute('insert into category values(?,?,?)', (c, sec(c), NAMED.get(c, f'{c}- باب تجريبي')))
cats = sorted(list(range(1, 146)) + [random.randint(5, 145) for _ in range(238)])
for i, c in enumerate(cats, 1):
    t = NAMED.get(c, f'{c}- [باب تجريبي] (1)')
    d.execute('insert into contents values(?,?,?,?,?,0,0,?,?)', (i, t, 0, text(600 if i == 1 else random.randint(3, 60)), random.choice(['', None, text(6)]), c, sec(c)))
d.commit(); d.close()
q = lambda s: escape(s).replace("'", "\\'").replace('"', '\\"')
with open(f'{HERE}/res/values/strings.xml', 'w', encoding='utf-8') as f:
    f.write('<resources>\n' + ''.join(f'<string name="header{i}">{q(HEAD.get(i, f"كتاب تجريبي {i}"))}</string>\n' for i in range(24))
            + '<string name="question4">ماذا تعني الرموز؟</string>\n<string name="answer4">(خ) البخاري ، (م) مسلم</string>\n</resources>\n')
print(len(cats), 'pages', len(STARTS), 'sections')
