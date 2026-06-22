import re

def fix(s):
    try:
        return s.encode('latin-1').decode('utf-8')
    except:
        return s

def parse_with_bounds(path, target_vids):
    with open(path, encoding='utf-8', errors='replace') as f:
        content = f.read()

    # Find node + its bounds child
    node_pat = re.compile(
        r'(<node\s[^>]+?>)\s*<boundsInScreen([^/]*)/>', re.DOTALL)
    
    for m in node_pat.finditer(content):
        attrs = m.group(1)
        bounds_attrs = m.group(2)
        
        def ga(key, src=attrs):
            r = re.search(key + r'="([^"]*)"', src)
            return fix(r.group(1)) if r else ''
        
        vid = ga('viewId')
        vid_short = vid.split(':')[-1] if ':' in vid else vid
        
        if not any(t in vid_short for t in target_vids):
            continue
        
        cls = ga('className').split('.')[-1]
        text = ga('text')[:30]
        hint = ga('hintText')[:30]
        des = ga('des')[:30]
        enabled = ga('isEnabled')
        clickable = ga('isClickable')
        visible = ga('isVisibleToUser')
        
        def gb(key):
            r = re.search(key + r'="([^"]*)"', bounds_attrs)
            return r.group(1) if r else ''
        
        cx = gb('centerX')
        cy = gb('centerY')
        left = gb('left')
        top = gb('top')
        right = gb('right')
        bottom = gb('bottom')
        
        print(f"vid={vid_short:<15} cls={cls:<15} en={enabled} click={clickable} vis={visible}")
        print(f"  text={text} hint={hint} des={des}")
        print(f"  bounds=({left},{top},{right},{bottom}) center=({cx},{cy})")
        print()

print("=== 视频详情_评论弹出页面.xml ===")
parse_with_bounds(r'D:/assists/视频详情_评论弹出页面.xml',
                  ['id/enx', 'id/er7', 'id/fzs', 'id/title'])

print("=== 视频详情页面底部评论.xml ===")
parse_with_bounds(r'D:/assists/视频详情页面底部评论.xml',
                  ['id/enx', 'id/er7', 'id/fzs', 'id/title'])
