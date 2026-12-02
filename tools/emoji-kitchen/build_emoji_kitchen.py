"""Signal Keyboard: builds the compact Emoji Kitchen asset used by the GIF & sticker panel.

Input: metadata.json from https://github.com/xsalazar/emoji-kitchen-backend (app/metadata.json, ~100 MB).
Download it somewhere OUTSIDE the repo, then run:

    python -I tools/emoji-kitchen/build_emoji_kitchen.py <path/to/metadata.json> java/signal/assets/emoji_kitchen.bin

Output format (all integers big-endian, read by EmojiKitchenData.kt):
    4 bytes   magic "EKC1"
    u16       number of base emojis N
    N times:  u8 length + ASCII codepoint id, e.g. "1f642-200d-2195-fe0f" (sorted in Gboard order)
    u8        number of dates D
    D times:  8 ASCII bytes, e.g. "20201001"
    u32       number of combinations P
    P times:  u16 left emoji index, u16 right emoji index, u8 date index

Each combination exists only in one left/right order. Its sticker is at
    https://www.gstatic.com/android/keyboard/emojikitchen/{date}/u{left}/u{left}_u{right}.png
where {left}/{right} are the ids with "-" replaced by "-u". The script checks that pattern
against the metadata's gStaticUrl for every combination it writes.
"""
import json
import struct
import sys


def url_for(date, left, right):
    l = left.replace("-", "-u")
    r = right.replace("-", "-u")
    return f"https://www.gstatic.com/android/keyboard/emojikitchen/{date}/u{l}/u{l}_u{r}.png"


def main(src, dst):
    with open(src, encoding="utf-8") as f:
        meta = json.load(f)
    data = meta["data"]

    emojis = sorted(data.keys(), key=lambda e: (data[e].get("gBoardOrder", 1 << 30), e))
    index = {e: i for i, e in enumerate(emojis)}

    pairs = {}
    for v in data.values():
        for combos in v["combinations"].values():
            for c in combos:
                if not c.get("isLatest"):
                    continue
                left, right, date = c["leftEmojiCodepoint"], c["rightEmojiCodepoint"], c["date"]
                if left not in index or right not in index:
                    continue
                if url_for(date, left, right) != c["gStaticUrl"]:
                    raise SystemExit(f"URL pattern mismatch: {c['gStaticUrl']}")
                pairs[(index[left], index[right])] = date

    dates = sorted(set(pairs.values()))
    date_index = {d: i for i, d in enumerate(dates)}
    assert len(emojis) < 65536 and len(dates) < 256 and all(len(d) == 8 for d in dates)

    out = bytearray(b"EKC1")
    out += struct.pack(">H", len(emojis))
    for e in emojis:
        b = e.encode("ascii")
        out += struct.pack(">B", len(b)) + b
    out += struct.pack(">B", len(dates))
    for d in dates:
        out += d.encode("ascii")
    out += struct.pack(">I", len(pairs))
    for (l, r) in sorted(pairs):
        out += struct.pack(">HHB", l, r, date_index[pairs[(l, r)]])

    with open(dst, "wb") as f:
        f.write(out)
    print(f"{len(emojis)} emojis, {len(dates)} dates, {len(pairs)} combinations, {len(out)} bytes -> {dst}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2])
