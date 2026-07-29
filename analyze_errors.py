import re
from collections import defaultdict
import os

log_path = r'C:\Users\17137\AppData\Local\Temp\trae-agent-toolhost\jobs\job-0192d6e565b04d14921fe910602d6a37\output.log'

# Regex for error lines like: G:\...\File.java:123: 错误: ...
error_re = re.compile(r'^(.*\\([^\\]+\.java)):(\d+):\s*错误:\s*(.+)$')

errors_by_file = defaultdict(list)
category_keywords = {
    'BuiltInBuiltInRegistries|BuiltInRegistries double': [],
    'EnchantmentHolder|GameEventHolder|Paper.*Holder|RegistryEntry': [],
    'Holder\.': [],
    'CommandManager|Commands dispatcher': [],
    'RegistryAccess|CommandRegistryAccess': [],
    'net\.minecraft\.world\.Level|net\.minecraft\.world\.World|DimensionTypes|MultiNoiseUtil': [],
    'LootParams|LootContext': [],
    'PlayerDataStorage|playerDir': [],
    'Settings properties|FeatureFlags|FeatureFlagSet|FeatureFlag': [],
    'getPlayerList|getPlayers|players in PlayerList|PlayerList': [],
    'MinecraftServer|playerIdleTimeout|save': [],
    'isOp|isWhitelisted|getGameProfile': [],
    'getAbilities|getFlyingSpeed|FlySpeed': [],
    'method not override|abstract method|abstract class': [],
    'private/protected access|访问控制': [],
    'incompatible type|不兼容的类型': [],
    'other': []
}

with open(log_path, 'r', encoding='utf-8', errors='ignore') as f:
    for line in f:
        m = error_re.match(line.strip())
        if m:
            file_path, lineno, msg = m.group(1), int(m.group(3)), m.group(4)
            errors_by_file[file_path].append((lineno, msg))

print(f"Total files with errors: {len(errors_by_file)}")
print(f"Total error lines parsed: {sum(len(v) for v in errors_by_file.values())}")
print("\nTop 30 files by error count:")
for fp, errs in sorted(errors_by_file.items(), key=lambda x: -len(x[1]))[:30]:
    print(f"{len(errs):4d}  {fp}")

# Categorize messages
categories = defaultdict(list)
for fp, errs in errors_by_file.items():
    for ln, msg in errs:
        assigned = False
        if 'BuiltInBuiltInRegistries' in msg or 'BuiltInRegistries' in msg:
            categories['BuiltInRegistries double'].append((fp, ln, msg))
            assigned = True
        elif 'EnchantmentHolder' in msg or 'GameEventHolder' in msg or 'PaperEnchantmentHolder' in msg or 'PaperGameEventHolder' in msg or 'RegistryEntry' in msg:
            categories['Paper RegistryEntry/Holder classes'].append((fp, ln, msg))
            assigned = True
        elif msg.startswith('程序包Holder不存在') or 'Holder.' in msg or 'Holder' in msg:
            categories['Paper Holder API'].append((fp, ln, msg))
            assigned = True
        elif 'CommandManager' in msg or 'dispatcher' in msg or 'Commands' in msg:
            categories['CommandManager/Commands'].append((fp, ln, msg))
            assigned = True
        elif 'RegistryAccess' in msg or 'CommandRegistryAccess' in msg:
            categories['RegistryAccess'].append((fp, ln, msg))
            assigned = True
        elif 'net.minecraft.world.Level' in msg or 'net.minecraft.world.World' in msg or 'DimensionTypes' in msg or 'MultiNoiseUtil' in msg:
            categories['Level/World/Dimension/MultiNoiseUtil'].append((fp, ln, msg))
            assigned = True
        elif 'LootParams' in msg or 'LootContext' in msg:
            categories['LootParams/LootContext'].append((fp, ln, msg))
            assigned = True
        elif 'PlayerDataStorage' in msg or 'playerDir' in msg:
            categories['PlayerDataStorage'].append((fp, ln, msg))
            assigned = True
        elif 'Settings' in msg or 'properties' in msg or 'FeatureFlagSet' in msg or 'FeatureFlag' in msg or 'FeatureFlags' in msg:
            categories['Settings/FeatureFlags'].append((fp, ln, msg))
            assigned = True
        elif 'PlayerList' in msg or 'getPlayerList' in msg or 'getPlayers' in msg or 'players in PlayerList' in msg:
            categories['PlayerList'].append((fp, ln, msg))
            assigned = True
        elif 'MinecraftServer' in msg or 'playerIdleTimeout' in msg:
            categories['MinecraftServer'].append((fp, ln, msg))
            assigned = True
        elif 'isOp' in msg or 'isWhitelisted' in msg or 'getGameProfile' in msg:
            categories['PlayerList isOp/whitelist'].append((fp, ln, msg))
            assigned = True
        elif 'FlySpeed' in msg or 'getFlyingSpeed' in msg or 'getAbilities' in msg:
            categories['Player abilities/fly speed'].append((fp, ln, msg))
            assigned = True
        elif '不会覆盖' in msg or 'abstract' in msg.lower():
            categories['Abstract/override methods'].append((fp, ln, msg))
            assigned = True
        elif '访问控制' in msg or 'private' in msg.lower() or 'protected' in msg.lower():
            categories['Access control'].append((fp, ln, msg))
            assigned = True
        elif '不兼容' in msg or 'incompatible' in msg.lower() or '无法转换' in msg:
            categories['Type incompatibility'].append((fp, ln, msg))
            assigned = True
        if not assigned:
            categories['other'].append((fp, ln, msg))

print("\n\nError categories:")
for cat, items in sorted(categories.items(), key=lambda x: -len(x[1])):
    print(f"{len(items):4d}  {cat}")

# Print samples for each category
print("\n\nSample errors per category:")
for cat, items in sorted(categories.items(), key=lambda x: -len(x[1])):
    print(f"\n--- {cat} ({len(items)}) ---")
    seen_files = set()
    for fp, ln, msg in items:
        if fp not in seen_files:
            print(f"  {fp}:{ln}: {msg[:120]}")
            seen_files.add(fp)
        if len(seen_files) >= 5:
            break

# Save summary
with open(r'g:\Desktop\neo-cardboard-1.21.1\error_summary.txt', 'w', encoding='utf-8') as f:
    f.write(f"Total files with errors: {len(errors_by_file)}\n")
    f.write(f"Total error lines parsed: {sum(len(v) for v in errors_by_file.values())}\n\n")
    f.write("Top files by error count:\n")
    for fp, errs in sorted(errors_by_file.items(), key=lambda x: -len(x[1])):
        f.write(f"{len(errs):4d}  {fp}\n")
    f.write("\n\nError categories:\n")
    for cat, items in sorted(categories.items(), key=lambda x: -len(x[1])):
        f.write(f"{len(items):4d}  {cat}\n")

print("\nSummary saved to error_summary.txt")
