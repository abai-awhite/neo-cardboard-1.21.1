import os
import re

root = r'G:\Desktop\neo-cardboard-1.21.1\cardboard-neoforge-1.21.1\src\main\java'

replacements = [
    # Fix double BuiltInRegistries
    (r'BuiltInBuiltInRegistries', 'BuiltInRegistries', False),
    (r'ReloadableServerBuiltInRegistries', 'ReloadableServerRegistries', False),

    # Revert Paper API RegistryEntry -> Holder replacements
    (r'EnchantmentHolder', 'EnchantmentRegistryEntry', True),
    (r'GameEventHolder', 'GameEventRegistryEntry', True),
    (r'PaperGameEventHolder', 'PaperGameEventRegistryEntry', True),
    (r'PaperEnchantmentHolder', 'PaperEnchantmentRegistryEntry', True),
    (r'Holder\.Addable', 'RegistryEntry.Addable', False),
    (r'Holder\.Modifiable', 'RegistryEntry.Modifiable', False),
    (r'Holder\.Writable', 'RegistryEntry.Writable', False),
    (r'Holder\.BuilderHolder', 'RegistryEntry.BuilderHolder', False),
    (r'Holder\.writable', 'RegistryEntry.writable', False),

    # Fix package paths that were wrongly changed by World. -> Level.
    (r'net\.minecraft\.world\.Level', 'net.minecraft.world.level.Level', False),
    (r'net\.minecraft\.world\.ExplosionInteraction', 'net.minecraft.world.level.ExplosionInteraction', False),

    # Fix loot package path
    (r'net\.minecraft\.loot\.context\.LootParams', 'net.minecraft.world.level.storage.loot.LootParams', False),
]

changed = 0
total = 0
for dirpath, dirnames, filenames in os.walk(root):
    for fn in filenames:
        if not fn.endswith('.java'):
            continue
        path = os.path.join(dirpath, fn)
        with open(path, 'r', encoding='utf-8') as f:
            text = f.read()
        new_text = text
        file_replacements = 0
        for pattern, repl, use_wb in replacements:
            if use_wb:
                pat = r'\b' + pattern + r'\b'
            else:
                pat = pattern
            count = len(re.findall(pat, new_text))
            if count:
                new_text = re.sub(pat, repl, new_text)
                file_replacements += count
        if new_text != text:
            with open(path, 'w', encoding='utf-8') as f:
                f.write(new_text)
            changed += 1
            total += file_replacements

print(f'Changed {changed} files, {total} replacements')
