import re

content = open('视频详情页面.xml', encoding='utf-8', errors='replace').read()
try:
    content = content.encode('latin-1').decode('utf-8')
except:
    pass

texts = re.findall(r'text="([^"]+)"', content)
descs = re.findall(r'des="([^"]+)"', content)

print('=== text属性 ===')
for t in texts:
    if t.strip():
        print(repr(t))

print()
print('=== des属性(contentDescription) ===')
for d in descs:
    if d.strip():
        print(repr(d))
