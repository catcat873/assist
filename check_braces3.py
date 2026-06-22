fname = 'D:/assists/simple/src/main/java/com/ven/assists/simple/step/DouyinFlowV2.kt'
with open(fname, 'r', encoding='utf-8') as f:
    lines = f.readlines()

# Show all depth changes from line 986 onwards where depth <= 4
depth = 0
# First compute depth at line 986
for i, line in enumerate(lines[:985], 1):
    depth += line.count('{') - line.count('}')

print(f"Depth at start of onImpl (line 986): {depth}")

# Now trace from 986 showing depth changes from 2 to 3 and back
for i, line in enumerate(lines[985:], 986):
    opens = line.count('{')
    closes = line.count('}')
    delta = opens - closes
    if delta != 0:
        old_depth = depth
        depth += delta
        # Show transitions involving depth 2-3 (outer structure)
        if old_depth <= 4 or depth <= 4:
            print(f"L{i:5d} {old_depth}->{depth}  {line.rstrip()[:100]}")
    if i > 1020 and depth > 3:
        break  # skip the deep stuff for now
    if i > 1020:
        print(f"  ... skipping to end (depth={depth}) ...")
        break
