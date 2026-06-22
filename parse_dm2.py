import re

def fix(s):
    try:
        return s.encode('latin-1').decode('utf-8')
    except:
        return s

fname = 'D:/assists/私信页面.xml'
with open(fname, 'r', encoding='utf-8') as f:
    content = f.read()

print(f"文件大小: {len(content)} bytes")

pkgs = set(re.findall(r'packageName="([^"]+)"', content))
print(f"包名: {pkgs}")
print()

# Find all nodes with douyin package
douyin_nodes = re.finditer(r'<node[^>]+packageName="com\.ss\.android\.ugc\.aweme[^"]*"[^>]*/>', content)
count = 0
for m in douyin_nodes:
    node_text = m.group()
    cls = re.search(r'className="([^"]+)"', node_text)
    vid = re.search(r'viewId="([^"]+)"', node_text)
    text = re.search(r'text="([^"]+)"', node_text)
    des = re.search(r'des="([^"]+)"', node_text)
    hint = re.search(r'hintText="([^"]+)"', node_text)
    clickable = re.search(r'isClickable="([^"]+)"', node_text)
    
    cls_v = cls.group(1).split('.')[-1] if cls else ''
    vid_v = vid.group(1) if vid else ''
    text_v = fix(text.group(1)) if text else ''
    des_v = fix(des.group(1)) if des else ''
    hint_v = fix(hint.group(1)) if hint else ''
    click_v = clickable.group(1) if clickable else ''
    
    # Show all clickable nodes or nodes with meaningful text
    if text_v or des_v or hint_v or click_v == 'True':
        print(f"[{cls_v}] id={vid_v} clickable={click_v}")
        if text_v: print(f"  text: {text_v}")
        if des_v: print(f"  des: {des_v}")
        if hint_v: print(f"  hint: {hint_v}")
        count += 1
print(f"\n总计: {count} 个节点")
