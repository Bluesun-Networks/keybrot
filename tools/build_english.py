"""Regenerate the packaged English supplement. Only maintainers need network access."""
import hashlib
import json
import math
from pathlib import Path
import re
import struct
from urllib.request import urlopen

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
SCOWL = "https://raw.githubusercontent.com/en-wl/wordlist-diff/rel-2026.02.25/"
SYM = "https://raw.githubusercontent.com/wolfgarbe/SymSpell/91fe939e9c1259813ee817e95239629c5badf8ec/"


def fetch(url, digest):
    with urlopen(url, timeout=60) as stream:
        data = stream.read()
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError(f"Unexpected source data from {url}")
    return data.decode("utf-8-sig")


def main():
    us = fetch(SCOWL + "en_US-large.txt", "fa1f9a1382df724be887d3a5d2d743095e6f33fc0949ebb22415c1554bb42fa7")
    uk = fetch(SCOWL + "en_GB-large.txt", "cde5031d8719181cb03c045c4af1e7c20052e9afe09118c5a5e616beed95ea61")
    counts = fetch(SYM + "SymSpell/frequency_dictionary_en_82_765.txt",
                   "c604e1121e398ae7c7fbf777f11e0a0f2fa66eda932cb9fba1321466cf3acd7b")
    # Compress frequency differences to keep the original shortcuts competitive
    # and let several personal uses outweigh a more common alternative.
    scores = {w: min(75, max(1, math.isqrt(int(n) // 30000))) for w, n in
              (line.split() for line in counts.splitlines())}
    words = {w.lower() for w in (us + "\n" + uk).splitlines()
             if re.fullmatch("[a-zA-Z]{2,}", w) and not w.isupper()}
    # Curate contractions separately to avoid giving every noun a possessive branch.
    contractions = """
        ain't aren't can't couldn't could've didn't doesn't don't hadn't hasn't haven't
        he'd he'll he's here's how's i'd i'll i'm i've isn't it'd it'll it's let's
        might've mustn't must've o'clock she'd she'll she's shouldn't should've
        that's there's they'd they'll they're they've wasn't we'd we'll we're we've
        weren't what's where's who's won't wouldn't would've y'all you'd you'll you're you've
    """
    for word in contractions.split():
        words.add(word)
        scores[word] = 55
    # Common phone vocabulary and informal spellings absent from the speller lists.
    for word in """
        gmail reddit whatsapp screenshotting homescreen covid unmute unmuted unmuting
        keybrot uber lyft spotify ecommerce omg btw lol haha idk lmao brb tbh ttyl
        thx pls yall cuz rn smh imho fyi wfh dm wifi sms usb gps pdf vpn url tv
    """.split():
        words.add(word)
        scores[word] = max(scores.get(word, 1), 25)
    seeds = {entry["word"] for entry in json.loads((ASSETS / "dictionary.json").read_text())}
    seeds.update(entry["triggerWord"] for entry in json.loads((ASSETS / "concepts.json").read_text()))
    words.difference_update(seeds)

    # Big-endian header, one packed offset/score per spelling, sentinel, ASCII payload.
    offsets = bytearray()
    text = bytearray()
    for word in sorted(words):
        offsets.extend(struct.pack(">I", len(text) << 8 | scores.get(word, 1)))
        text.extend(word.encode("ascii"))
    offsets.extend(struct.pack(">I", len(text) << 8))
    (ASSETS / "english.kbd").write_bytes(struct.pack(">4sI", b"KBD1", len(words)) + offsets + text)
    print(f"{len(seeds)} core + {len(words)} supplemental = {len(seeds) + len(words)} spellings")

    copyright = fetch(SCOWL + "Copyright", "090575a131b4260926c7a6b30a90aca0f5db5fbb5c46778e0c5855227bf6ebc3")
    license_text = fetch(SYM + "LICENSE", "858e5c7e7a38824f33cf466719509884f2ee5e35992dbfce377fec0656545814")
    (ASSETS / "english-notices.txt").write_text(
        f"English spellings adapted from SCOWL, US and GB large lists, release 2026.02.25.\n"
        f"{SCOWL}README.md\n\n{copyright.split('===')[0]}"
        f"Scores adapted from the SymSpell English frequency dictionary by Wolf Garbe.\n"
        f"{SYM}SymSpell/frequency_dictionary_en_82_765.txt\n"
        "Derived from Google Books Ngram data (Google, CC BY 3.0) and SCOWL.\n"
        "https://storage.googleapis.com/books/ngrams/books/datasetsv2.html\n"
        "https://creativecommons.org/licenses/by/3.0/\n"
        "Keybrot filters and combines the lists, normalizes case and rescales counts.\n\n"
        + license_text)


if __name__ == "__main__":
    main()
