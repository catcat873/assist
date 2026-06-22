import re

content = open('视频详情页面.xml', encoding='utf-8', errors='replace').read()
try:
    content = content.encode('latin-1').decode('utf-8')
except:
    pass

# Find all node elements
node_pattern = re.compile(r'<node\s[^>]+>', re.DOTALL)
bounds_pattern = re.compile(r'<boundsInScreen[^/]*/>')

nodes = list(node_pattern.finditer(content))

for i, m in enumerate(nodes):
    full = m.group(0)
    des = re.search(r'des="([^"]*)"', full)
    if not des or '评论' not in des.group(1):
        continue
    
    des_val = des.group(1)
    cls = re.search(r'className="([^"]+)"', full)
    vid = re.search(r'viewId="([^"]+)"', full)
    clickable = re.search(r'isClickable="([^"]+)"', full)
    visible = re.search(r'isVisibleToUser="([^"]+)"', full)
    
    # Find the boundsInScreen right after this node tag
    rest = content[m.end():m.end()+400]
    bounds = re.search(r'left="([^"]+)"[^/]*top="([^"]+)"[^/]*right="([^"]+)"[^/]*bottom="([^"]+)"', rest)
    
    print(f'des={des_val!r}')
    print(f'  class={cls.group(1) if cls else "?"}')
    print(f'  viewId={vid.group(1) if vid else "?"}')
    print(f'  clickable={clickable.group(1) if clickable else "?"}')
    print(f'  visible={visible.group(1) if visible else "?"}')
    if bounds:
        l,t,r,b = bounds.groups()
        cx = (int(l)+int(r))//2
        cy = (int(t)+int(b))//2
        print(f'  bounds: left={l} top={t} right={r} bottom={b}  center=({cx},{cy})')
    print()
