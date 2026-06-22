fname = 'D:/assists/simple/src/main/java/com/ven/assists/simple/step/DouyinFlowV2.kt'
with open(fname, 'r', encoding='utf-8') as f:
    lines = f.readlines()

# Track depth and show the last few points where depth changes
depth = 0
snapshots = []
for i, line in enumerate(lines, 1):
    opens = line.count('{')
    closes = line.count('}')
    delta = opens - closes
    if delta != 0:
        depth += delta
        snapshots.append((i, depth, delta, line.rstrip()))

# Show last 30 snapshots
print("Last 40 depth changes:")
for lnum, d, delta, text in snapshots[-40:]:
    print(f"L{lnum:5d} depth={d:3d} ({'+' if delta>0 else ''}{delta})  {text[:80]}")
print(f"\nFinal depth: {depth}")
