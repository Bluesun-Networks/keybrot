"""Reproduce static inventory and prefix-collision measurements. No Android runtime."""
import json
from pathlib import Path
root = Path(__file__).resolve().parents[1]
assets = root / 'app/src/main/assets'
entries = json.loads((assets / 'dictionary.json').read_text())
suites = json.loads((assets / 'concepts.json').read_text())
words = {entry['word'].lower() for entry in entries}
collisions = {word: next((word[:i] for i in range(1, len(word)) if word[:i] in words), None) for word in sorted(words)}
collisions = {word: prefix for word, prefix in collisions.items() if prefix}
result = {'method': 'Proper-prefix intersection of dictionary words; predicts interrupted direct letter paths under unconditional end-of-word commit. Not a device test or a measure of all autocomplete paths.', 'dictionary_entries': len(entries), 'unique_words': len(words), 'prefix_collisions': len(collisions), 'concept_suites': len(suites), 'concept_entries': sum(len(s['concepts']) for s in suites), 'kotlin_source_files': len(list((root / 'app/src/main').rglob('*.kt'))), 'declared_unit_tests': sum(p.read_text().count('@Test') for p in (root / 'app/src/test').rglob('*.kt')), 'collisions': collisions}
print(json.dumps(result, indent=2))
