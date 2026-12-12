#!/usr/bin/env python3
"""Integrity gate for the bundled Quran JSON (QUL Warsh word-by-word format).
Checks structure only; it never edits text. Exit code 1 = do NOT ship."""
import argparse, hashlib, json, re, sys, unicodedata

ap = argparse.ArgumentParser()
ap.add_argument("path")
ap.add_argument("--expected-verses", type=int, required=True)
ap.add_argument("--manifest", default="tools/manifest.json")
a = ap.parse_args()

raw = open(a.path, "rb").read()
data = json.loads(raw.decode("utf-8"))
errors, per_surah, words_total = [], {}, 0

def arabic_only(s):
    for ch in s:
        o = ord(ch)
        ok = (ch in " \u200c\u200d\u200f" or 0x0600 <= o <= 0x06FF or 0x0750 <= o <= 0x077F
              or 0x08A0 <= o <= 0x08FF or 0xFB50 <= o <= 0xFDFF or 0xFE70 <= o <= 0xFEFF)
        if not ok:
            return f"U+{o:04X} {unicodedata.name(ch, '?')}"
    return None

for key, v in data.items():
    m = re.fullmatch(r"(\d+):(\d+)", key)
    if not m: errors.append(f"bad key {key}"); continue
    s, ay = int(m[1]), int(m[2])
    per_surah.setdefault(s, []).append(ay)
    t = v.get("text", "")
    if not t.strip(): errors.append(f"{key}: empty text")
    bad = arabic_only(t)
    if bad: errors.append(f"{key}: non-Arabic char {bad}")
    ws = v.get("words")
    if ws is not None:
        pos = [w["position"] for w in ws if "position" in w]
        if pos != list(range(1, len(pos) + 1)): errors.append(f"{key}: word positions not contiguous")
        for w in ws:
            if w.get("location") and w["location"] != f"{s}:{ay}:{w.get('position')}":
                errors.append(f"{key}: word location mismatch {w['location']}")
        words_total += len(ws)

if sorted(per_surah) != list(range(1, 115)): errors.append("surah set is not exactly 1..114")
for s, ays in per_surah.items():
    if sorted(ays) != list(range(1, len(ays) + 1)): errors.append(f"surah {s}: verse numbers not contiguous from 1")
total = sum(len(x) for x in per_surah.values())
if total != a.expected_verses: errors.append(f"verse total {total} != expected {a.expected_verses}")

manifest = {"file": a.path, "sha256": hashlib.sha256(raw).hexdigest(), "verses": total,
            "words": words_total, "per_surah": {str(k): len(v) for k, v in sorted(per_surah.items())}}
json.dump(manifest, open(a.manifest, "w"), indent=1)
print(f"verses={total} words={words_total} sha256={manifest['sha256'][:16]}…")
if errors:
    print(f"FAILED ({len(errors)} problems):"); [print(" -", e) for e in errors[:40]]; sys.exit(1)
print("OK: structure verified. Compare per_surah counts in tools/manifest.json with your printed Warsh mushaf.")
