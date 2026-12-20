"""Writes the word list stored inside an OpenFst file (e.g. Vosk's graph/Gr.fst) as words.txt.

Usage: python extract_words.py Gr.fst words.txt
Reads only the FST header and its symbol table, so it works for any FST type, "ngram" included.
"""
import struct
import sys

FST_MAGIC = 2125659606
SYMS_MAGIC = 2125658996


def main() -> None:
    f = open(sys.argv[1], "rb")

    def i32():
        return struct.unpack("<i", f.read(4))[0]

    def i64():
        return struct.unpack("<q", f.read(8))[0]

    def string():
        return f.read(i32()).decode("utf-8")

    def symbols():
        assert i32() == SYMS_MAGIC, "no symbol table where one was expected"
        string()  # name
        i64()  # available key
        return [(string(), i64()) for _ in range(i64())]

    assert i32() == FST_MAGIC, "not an OpenFst file"
    string(), string()  # fst type, arc type
    i32()  # version
    flags = i32()
    f.read(8 + 8 + 8 + 8)  # properties, start, states, arcs
    table = None
    if flags & 1:
        table = symbols()
    if flags & 2:
        table = symbols()  # output symbols are the words
    if not table:
        sys.exit("this FST stores no word list")
    with open(sys.argv[2], "w", encoding="utf-8") as out:
        for word, key in table:
            out.write(f"{word} {key}\n")
    print(f"{len(table)} words written")


if __name__ == "__main__":
    main()
