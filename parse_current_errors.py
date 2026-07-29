import re
from collections import defaultdict
import os

log_path = r'g:\Desktop\neo-cardboard-1.21.1\cardboard-neoforge-1.21.1\compile_current.log'

error_re = re.compile(r'^(.*\\([^\\]+\.java)):(\d+):\s*错误:\s*(.+)$')

errors_by_file = defaultdict(list)

with open(log_path, 'r', encoding='utf-8', errors='ignore') as f:
    for line in f:
        m = error_re.match(line.strip())
        if m:
            file_path, lineno, msg = m.group(1), int(m.group(3)), m.group(4)
            errors_by_file[file_path].append((lineno, msg))

print(f"Total files with errors: {len(errors_by_file)}")
print(f"Total error lines parsed: {sum(len(v) for v in errors_by_file.values())}")
print("\nTop 50 files by error count:")
for fp, errs in sorted(errors_by_file.items(), key=lambda x: -len(x[1]))[:50]:
    print(f"{len(errs):4d}  {fp}")

with open(r'g:\Desktop\neo-cardboard-1.21.1\current_error_summary.txt', 'w', encoding='utf-8') as out:
    out.write(f"Total files with errors: {len(errors_by_file)}\n")
    out.write(f"Total error lines parsed: {sum(len(v) for v in errors_by_file.values())}\n\n")
    out.write("Top files by error count:\n")
    for fp, errs in sorted(errors_by_file.items(), key=lambda x: -len(x[1])):
        out.write(f"{len(errs):4d}  {fp}\n")
    out.write("\n\nAll errors:\n")
    for fp, errs in sorted(errors_by_file.items(), key=lambda x: -len(x[1])):
        out.write(f"\n--- {fp} ({len(errs)} errors) ---\n")
        for ln, msg in errs[:30]:
            out.write(f"  {ln}: {msg}\n")
