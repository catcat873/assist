import re

def fix(s):
    try:
        return s.encode('latin-1').decode('utf-8')
    except:
        return s

pattern = re.compile(
    r'<node\s+className="([^"]*)"\s+packageName="([^"]*)"\s+viewId="([^"]*)"\s+'
    r'text="([^"]*)"\s+des="([^"]*)"\s+hintText="([^"]*)"\s+'
    r'drawingOrder="[^"]*"\s+isCheckable="[^"]*"\s+isChecked="[^"]*"\s+'
    r'isClickable="([^"]*)"\s+isEnabled="([^"]*)"\s+isFocusable="([^"]*)"\s+'
    r'isFocused="([^"]*)"\s+isLongClickable="[^"]*"\s+isPassword="[^"]*"\s+'
    r'isScrollable="[^"]*"\s+isSelected="([^"]*)"'
)

fname = 'D:/assists/私信页面.xml'
with open(fname, 'r', encoding='utf-8') as f:
    content = f.read()

print(f"节点总数: {content.count('<node ')}")

seen = set()
rows = []
for m in pattern.finditer(content):
    cls, pkg, vid, text, des, hint, clickable, enabled, focusable, focused, selected = m.groups()
    t = fix(text); d = fix(des); h = fix(hint)
    if enabled != 'True': continue
    cls_short = cls.split('.')[-1]
    pos = m.end()
    bm = re.search(r'<boundsInScreen left="(\d+)" top="(\d+)" right="(\d+)" bottom="(\d+)"', content[pos:pos+400])
    if bm:
        l,tp,r,bot = int(bm.group(1)),int(bm.group(2)),int(bm.group(3)),int(bm.group(4))
        bounds = f"[{l},{tp}→{r},{bot}] center=({(l+r)//2},{(tp+bot)//2})"
        bdata = (l,tp,r,bot)
    else:
        bounds = "?"; bdata = None

    key = (cls_short, vid, t[:20], d[:20], clickable)
    if key in seen: continue
    seen.add(key)
    rows.append((cls_short, vid, t, d, h, clickable, bounds, bdata))

print(f"去重有效节点: {len(rows)}\n")

print("=" * 65)
print("【可点击节点】")
print("=" * 65)
for cls_short, vid, t, d, h, clickable, bounds, bdata in rows:
    if clickable != 'True': continue
    print(f"[{cls_short}]  viewId={vid or '(无)'}")
    if t: print(f"  text  : '{t}'")
    if d: print(f"  des   : '{d}'")
    if h: print(f"  hint  : '{h}'")
    print(f"  {bounds}")
    print()

print("=" * 65)
print("【不可点击但有文字/描述（识别用）】")
print("=" * 65)
for cls_short, vid, t, d, h, clickable, bounds, bdata in rows:
    if clickable == 'True': continue
    if not (t.strip() or d.strip() or h.strip()): continue
    print(f"[{cls_short}]  clickable={clickable}  viewId={vid or '(无)'}")
    if t: print(f"  text  : '{t}'")
    if d: print(f"  des   : '{d}'")
    print(f"  {bounds}")
    print()
