fname = 'D:/assists/simple/src/main/java/com/ven/assists/simple/step/DouyinFlowV2.kt'
with open(fname, 'r', encoding='utf-8') as f:
    lines = f.readlines()

# Check just the INPUT_DM and SEND_DM section (lines 3135-3274)
print("Brace check for INPUT_DM + SEND_DM block (lines 3135-3275):")
depth = 0
for i, line in enumerate(lines[3134:3274], 3135):
    opens = line.count('{')
    closes = line.count('}')
    delta = opens - closes
    if delta != 0:
        depth += delta
        print(f"L{i:5d} delta={delta:+d} depth={depth:3d}  {line.rstrip()[:100]}")

print(f"\nNet brace balance for this block: {depth} (should be 0)")
