import re

def fix(s):
    try:
        return s.encode('latin-1').decode('utf-8')
    except:
        return s

def parse_xml(path, keywords):
    with open(path, encoding='utf-8', errors='replace') as f:
        content = f.read()

    pattern = re.compile(r'<node\s([^>]+?)(?:/>|>)', re.DOTALL)
    bounds_pat = re.compile(r'<boundsInScreen[^/]*/>', re.DOTALL)
    
    results = []
    for m in pattern.finditer(content):
        attrs = m.group(1)
        def ga(key):
            r = re.search(key + r'="([^"]*)"', attrs)
            return fix(r.group(1)) if r else ''
        
        text = ga('text')
        des = ga('des')
        hint = ga('hintText')
        cls = ga('className').split('.')[-1]
        vid = ga('viewId').split(':')[-1] if ':' in ga('viewId') else ga('viewId')
        clickable = ga('isClickable')
        visible = ga('isVisibleToUser')
        enabled = ga('isEnabled')
        
        combined = text + des + hint
        if any(kw in combined for kw in keywords) and visible == 'True':
            results.append({
                'cls': cls, 'vid': vid, 'text': text[:40],
                'des': des[:40], 'hint': hint[:40],
                'click': clickable, 'visible': visible, 'enabled': enabled
            })
    
    return results

print("===== 视频详情_评论弹出页面.xml - 评论相关节点 =====")
kws = ['说点', '评论', '发布', '发送', '同时', '友善', '作品', '留下', '输入']
rows = parse_xml(r'D:/assists/视频详情_评论弹出页面.xml', kws)
for r in rows:
    print(f"cls={r['cls']:<20} vid={r['vid']:<20} click={r['click']} text={r['text']} des={r['des']} hint={r['hint']}")

print()
print("===== 视频详情页面底部评论.xml - 全部有效节点 =====")
kws2 = ['说点', '评论', '发布', '发送', '同时', '友善', '作品', '留下', '输入', '取消']
rows2 = parse_xml(r'D:/assists/视频详情页面底部评论.xml', kws2)
for r in rows2:
    print(f"cls={r['cls']:<20} vid={r['vid']:<20} click={r['click']} en={r['enabled']} text={r['text']} des={r['des']} hint={r['hint']}")
