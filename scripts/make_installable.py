#!/usr/bin/env python3
"""Make a Gradle debug preview APK installable by system installers.

Root cause: AGP injects android:testOnly="true" into debug-variant manifests.
System package installers reject such APKs with INSTALL_FAILED_TEST_ONLY (-15),
which vivo/OriginOS surfaces as "软件包似乎无效 / 应用程序安装异常 (-15)".

This script patches the binary (AXML) AndroidManifest.xml in place:
  * set the typed value of android:testOnly to false (0) — same byte length,
    so ZIP entry sizes, offsets and alignment are preserved;
  * drop stale v1 signature files (META-INF/*.SF/*.RSA/*.DSA/MANIFEST.MF);
  * rewrite the ZIP with recalculated CRCs, keeping compression types.

The output is UNSIGNED. Run zipalign then apksigner afterwards, e.g.
  zipalign -f 4 unsigned.apk aligned.apk
  apksigner sign --ks ... --out installable.apk aligned.apk

Exit code 0 = patched (or already installable), 2 = no testOnly found,
1 = error. --check prints the manifest state without writing anything.
"""
import argparse
import struct
import sys
import zipfile
from pathlib import Path

RES_STRING_POOL_TYPE = 0x0001
RES_XML_START_ELEMENT_TYPE = 0x0102
RES_XML_TYPE = 0x0003
UTF8_FLAG = 0x00000100
NO_ENTRY = 0xFFFFFFFF
ANDROID_NS = "http://schemas.android.com/apk/res/android"


def u16(b, o):
    return struct.unpack_from("<H", b, o)[0]


def u32(b, o):
    return struct.unpack_from("<I", b, o)[0]


def decode_utf8_len(b, o):
    """Decode a pooled UTF-8 string length (1 or 2 bytes)."""
    first = b[o]
    if first & 0x80:
        return ((first & 0x7F) << 8) | b[o + 1], o + 2
    return first, o + 1


def parse_string_pool(b, off):
    assert u16(b, off) == RES_STRING_POOL_TYPE, "not a string pool"
    header_size = u16(b, off + 2)
    size = u32(b, off + 4)
    count = u32(b, off + 8)
    flags = u32(b, off + 16)
    strings_start = u32(b, off + 20)
    utf8 = bool(flags & UTF8_FLAG)
    offsets = [u32(b, off + header_size + 4 * i) for i in range(count)]
    base = off + strings_start
    out = []
    for p in offsets:
        o = base + p
        if utf8:
            _, o = decode_utf8_len(b, o)          # utf16 length
            n, o = decode_utf8_len(b, o)          # utf8 byte length
            out.append(b[o:o + n].decode("utf-8", "replace"))
        else:
            n = u16(b, o)
            o += 2
            if n & 0x8000:
                n = ((n & 0x7FFF) << 16) | u16(b, o)
                o += 2
            out.append(b[o:o + 2 * n].decode("utf-16le", "replace"))
    return out, off + size


def attribute_chunks(b):
    """Yield (chunk_offset, attr_count, attrs_offset, header_fields) for start elements."""
    assert u16(b, 0) == RES_XML_TYPE, "not a binary XML (AXML) file"
    off = u16(b, 2)          # header size, normally 8
    total = u32(b, 4)
    end = min(total, len(b))
    while off + 8 <= end:
        ctype = u16(b, off)
        hsize = u16(b, off + 2)
        csize = u32(b, off + 4)
        if csize < hsize or off + csize > end:
            break
        if ctype == RES_STRING_POOL_TYPE:
            strings, _ = parse_string_pool(b, off)
            yield ("strings", strings)
        elif ctype == RES_XML_START_ELEMENT_TYPE:
            # ResXMLTree_node: header(8) + lineNumber(4) + comment(4)
            ext = off + hsize
            attr_start = u16(b, ext + 8)      # relative to attrExt
            attr_size = u16(b, ext + 10)
            attr_count = u16(b, ext + 12)
            attrs = ext + attr_start
            yield ("element", off, attrs, attr_size, attr_count)
        off += csize


def scan(b):
    """Return list of (data_offset, raw_value_offset, current_value, name)."""
    strings = []
    hits = []
    for item in attribute_chunks(b):
        if item[0] == "strings":
            strings = item[1]
            continue
        _, _coff, attrs, attr_size, count = item
        if attr_size != 20:
            continue
        for i in range(count):
            a = attrs + 20 * i
            ns, name, raw = u32(b, a), u32(b, a + 4), u32(b, a + 8)
            ns_s = strings[ns] if ns != NO_ENTRY and ns < len(strings) else ""
            name_s = strings[name] if name < len(strings) else ""
            if name_s == "testOnly" and (ns_s == ANDROID_NS or ns_s == ""):
                # Res_value: size(2) res0(1) dataType(1) data(4)
                data_off = a + 16
                hits.append((data_off, a + 8, u32(b, data_off), name_s))
    return strings, hits


def patch(manifest: bytes):
    strings, hits = scan(manifest)
    if not hits:
        return None, [], "未发现 testOnly 属性"
    out = bytearray(manifest)
    notes = []
    for data_off, raw_off, old, name in hits:
        struct.pack_into("<I", out, data_off, 0)          # TYPE_INT_BOOLEAN false
        if raw_off is not None and u32(out, raw_off) != NO_ENTRY:
            idx = u32(out, raw_off)
            if idx < len(strings) and strings[idx].lower() in ("true", "1"):
                struct.pack_into("<I", out, raw_off, NO_ENTRY)  # use typed value
        notes.append("android:testOnly 值 %d -> 0 (false) @ offset %d" % (old, data_off))
    return bytes(out), notes, "已处理 %d 处" % len(hits)


def rewrite(src: Path, dst: Path, new_manifest: bytes):
    zin = zipfile.ZipFile(src, "r")
    skip = []
    with zipfile.ZipFile(dst, "w", allowZip64=True) as zout:
        for info in zin.infolist():
            n = info.filename
            if n.startswith("META-INF/") and (
                n.upper().endswith((".SF", ".RSA", ".DSA", ".EC")) or n.endswith("MANIFEST.MF")
            ):
                skip.append(n)
                continue
            data = new_manifest if n == "AndroidManifest.xml" else zin.read(n)
            zi = zipfile.ZipInfo(n, date_time=info.date_time)
            zi.compress_type = info.compress_type
            zi.external_attr = info.external_attr
            zi.internal_attr = info.internal_attr
            zi.create_system = info.create_system
            zi.extra = info.extra
            zi.comment = info.comment
            zout.writestr(zi, data)
    return skip, len(zin.infolist())


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("src")
    ap.add_argument("dst", nargs="?", default="")
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    src = Path(a.src)
    with zipfile.ZipFile(src) as z:
        m = z.read("AndroidManifest.xml")
    _, hits = scan(m)
    print("AndroidManifest.xml: %d bytes, testOnly 属性 %d 处" % (len(m), len(hits)))
    for data_off, _raw, old, name in hits:
        print("  %s = %d (1=true 会导致 INSTALL_FAILED_TEST_ONLY / -15)" % (name, old))
    if a.check:
        return 0
    if not a.dst:
        print("需要输出路径或 --check", file=sys.stderr)
        return 1
    patched, notes, status = patch(m)
    if patched is None:
        print(status + "，无需修改（原包可能已是可安装的 release 包）")
        return 2
    for n in notes:
        print("  " + n)
    skip, total = rewrite(src, Path(a.dst), patched)
    print("重写 %d 条 ZIP 条目，移除旧签名 %s" % (total, skip))
    print("状态：%s；输出为未签名包，请继续 zipalign + apksigner sign" % status)
    return 0


if __name__ == "__main__":
    sys.exit(main())
