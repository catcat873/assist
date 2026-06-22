fname = 'D:/assists/simple/src/main/java/com/ven/assists/simple/step/DouyinFlowV2.kt'
with open(fname, 'r', encoding='utf-8') as f:
    lines = f.readlines()

# check lines 3275 to end
depth = 3  # depth at line 3135 = 3, INPUT_DM block is balanced, so depth at 3275 = 3
print(f"Starting from depth {depth} at line 3275")
for i, line in enumerate(lines[3274:], 3275):
    opens = line.count('{')
    closes = line.count('}')
    delta = opens - closes
    if delta != 0:
        old = depth
        depth += delta
        print(f"L{i:5d} {old}->{depth} ({delta:+d})  {line.rstrip()[:100]}")

print(f"\nFinal depth: {depth}")
