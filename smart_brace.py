"""
Smart brace counter that skips string contents (best-effort for Kotlin).
"""
import re

fname = 'D:/assists/simple/src/main/java/com/ven/assists/simple/step/DouyinFlowV2.kt'
with open(fname, 'r', encoding='utf-8') as f:
    lines = f.readlines()

def count_braces_smart(line):
    """Count { and } in a line, trying to skip string content."""
    opens = 0
    closes = 0
    i = 0
    in_line_comment = False
    in_string = False
    in_raw_string = False
    string_template_depth = 0  # nested ${} depth
    
    while i < len(line):
        c = line[i]
        
        # Line comment
        if not in_string and not in_raw_string and c == '/' and i+1 < len(line) and line[i+1] == '/':
            break  # rest of line is comment
        
        # Raw string triple-quote  
        if not in_string and not in_raw_string and c == '"' and i+2 < len(line) and line[i+1] == '"' and line[i+2] == '"':
            in_raw_string = True
            i += 3
            continue
        if in_raw_string and c == '"' and i+2 < len(line) and line[i+1] == '"' and line[i+2] == '"':
            in_raw_string = False
            i += 3
            continue
        
        # Regular string
        if not in_raw_string and c == '"' and not in_string:
            in_string = True
            i += 1
            continue
        if in_string and c == '"' and (i == 0 or line[i-1] != '\\'):
            in_string = False
            i += 1
            continue
        
        # Inside string: handle ${...} template
        if (in_string or in_raw_string) and c == '$' and i+1 < len(line) and line[i+1] == '{':
            string_template_depth += 1
            opens += 1
            i += 2
            continue
        
        if (in_string or in_raw_string) and string_template_depth > 0 and c == '{':
            opens += 1
            string_template_depth += 1
            i += 1
            continue
        if (in_string or in_raw_string) and string_template_depth > 0 and c == '}':
            closes += 1
            string_template_depth -= 1
            i += 1
            continue
        
        # Skip other chars inside string
        if in_string or (in_raw_string and string_template_depth == 0):
            i += 1
            continue
        
        # Outside string: count braces
        if c == '{':
            opens += 1
        elif c == '}':
            closes += 1
        
        i += 1
    
    return opens, closes

depth = 0
for i, line in enumerate(lines, 1):
    o, c = count_braces_smart(line)
    delta = o - c
    if delta != 0:
        depth += delta

print(f"Smart brace counter final depth: {depth}")
print()

# Show last 20 depth changes
depth = 0
snapshots = []
for i, line in enumerate(lines, 1):
    o, c = count_braces_smart(line)
    delta = o - c
    if delta != 0:
        depth += delta
        snapshots.append((i, depth, delta, line.rstrip()))

print("Last 20 depth changes:")
for lnum, d, delta, text in snapshots[-20:]:
    print(f"L{lnum:5d} depth={d:3d} ({'+' if delta>0 else ''}{delta})  {text[:100]}")
