import re

def fix(s):
    try:
        return s.encode('latin-1').decode('utf-8')
    except:
        return s

fname = 'D:/assists/抖音首页.xml'
with open(fname, 'r', encoding='utf-8') as f:
    content = f.read()

pattern = re.compile(
    r'<node\b[^>]+className="([^"]*)"[^>]+packageName="([^"]*)"[^>]+viewId="([^"]*)"'
    r'[^>]+text="([^"]*)"[^>]+des="([^"]*)"[^>]+hintText="([^"]*)"'
    r'[^>]+isClickable="([^"]*)"[^>]+isEnabled="([^"]*)"[^>]*>'
)

print("=== 抖音首页 可点击节点 ===\n")
seen = set()
for m in pattern.finditer(content):
    cls, pkg, vid, text, des, hint, clickable, enabled = m.groups()
    if pkg != 'com.ss.android.ugc.aweme': continue
    if enabled != 'True': continue
    t = fix(text); d = fix(des); h = fix(hint)
    cls_short = cls.split('.')[-1]
    key = (cls_short, vid, t[:15], d[:15])
    if key in seen: continue
    seen.add(key)
    
    pos = m.end()
    bm = re.search(r'centerX="(\d+)" centerY="(\d+)"', content[pos:pos+300])
    center = f"center=({bm.group(1)},{bm.group(2)})" if bm else ""
    
    if clickable == 'True':
        print(f"[{cls_short}] clickable=True  id={vid}")
        if t: print(f"  text: '{t}'")
        if d: print(f"  des:  '{d}'")
        if h: print(f"  hint: '{h}'")
        print(f"  {center}\n")

print("\n=== 抖音首页 有文字/描述的不可点击节点（用于页面识别）===\n")
seen2 = set()
for m in pattern.finditer(content):
    cls, pkg, vid, text, des, hint, clickable, enabled = m.groups()
    if pkg != 'com.ss.android.ugc.aweme': continue
    if enabled != 'True': continue
    if clickable == 'True': continue
    t = fix(text); d = fix(des)
    if not (t.strip() or d.strip()): continue
    cls_short = cls.split('.')[-1]
    key = (cls_short, vid, t[:15], d[:15])
    if key in seen2: continue
    seen2.add(key)
    print(f"[{cls_short}] id={vid}")
    if t: print(f"  text: '{t}'")
    if d: print(f"  des:  '{d}'")
    print()
