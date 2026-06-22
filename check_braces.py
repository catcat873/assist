fname = 'D:/assists/simple/src/main/java/com/ven/assists/simple/step/DouyinFlowV2.kt'
with open(fname, 'r', encoding='utf-8') as f:
    lines = f.readlines()

depth = 0
for i, line in enumerate(lines, 1):
    # skip string contents roughly
    opens = line.count('{') - line.count('\\{')
    closes = line.count('}') - line.count('\\}')
    depth += opens - closes
    if depth < 0:
        print(f"LINE {i}: depth went negative! ({depth})  => {line.rstrip()}")
        break

print(f"Final depth after {len(lines)} lines: {depth}")
if depth != 0:
    print(f"PROBLEM: unbalanced braces, net open = {depth}")
