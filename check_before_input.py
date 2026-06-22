fname = 'D:/assists/simple/src/main/java/com/ven/assists/simple/step/DouyinFlowV2.kt'
with open(fname, 'r', encoding='utf-8') as f:
    lines = f.readlines()

# Find depth at line 3134 (just before INPUT_DM)
depth = 0
for i, line in enumerate(lines[:3134], 1):
    depth += line.count('{') - line.count('}')
print(f"Depth at line 3135 (before INPUT_DM): {depth}")

# Also check where the depth first becomes 2 after 986 (i.e. onImpl closes collector.next)
# and look for any odd depth jumps between 986 and 3134
depth2 = 0
for i, line in enumerate(lines[:985], 1):
    depth2 += line.count('{') - line.count('}')
print(f"Depth at line 986 (start of onImpl): {depth2}")

# look for depth anomalies: find lines that create unusually deep nesting
depth3 = depth2
prev_d = depth3
for i, line in enumerate(lines[985:3134], 986):
    opens = line.count('{')
    closes = line.count('}')
    delta = opens - closes
    if abs(delta) > 1:
        prev_d = depth3
        depth3 += delta
        print(f"L{i}: large delta={delta:+d} depth={prev_d}->{depth3}: {line.rstrip()[:100]}")
    else:
        depth3 += delta
