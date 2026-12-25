"""Read only the isolated R14 lab HPROF and prove its named static-reference path.

This is not a general MAT replacement: no dominator computation or retained-size claim.
Format reference: https://cr.openjdk.org/~rpatil/webrev.01/raw_files/new/src/share/demo/jvmti/hprof/manual.html
"""
import json
import struct
import sys
from pathlib import Path


def inspect(path):
    path = Path(path).resolve()
    if path.name != "lab-retained.hprof" or path.stat().st_size > 128 * 1024 * 1024:
        raise ValueError("Only bounded lab-retained.hprof files are accepted")
    data = path.read_bytes()
    p = data.index(b"\0") + 1
    id_size = struct.unpack_from(">I", data, p)[0]
    if id_size not in (4, 8):
        raise ValueError("Unsupported identifier size")
    p += 12
    strings, names, classes, instances, arrays, primitives, roots = {}, {}, {}, {}, {}, {}, set()
    loaders = {}
    sizes = {2: id_size, 4: 1, 5: 2, 6: 4, 7: 8, 8: 1, 9: 2, 10: 4, 11: 8}

    def number(offset, size):
        return int.from_bytes(data[offset:offset + size], "big")

    while p < len(data):
        tag, length = data[p], number(p + 5, 4)
        q, end = p + 9, p + 9 + length
        if tag == 1:
            strings[number(q, id_size)] = data[q + id_size:end].decode("utf-8", "replace")
        elif tag == 2:
            names[number(q + 4, id_size)] = number(q + 8 + id_size, id_size)
        elif tag in (0x0C, 0x1C):
            while q < end:
                kind = data[q]; q += 1
                if kind in (0xFF, 0x05, 0x07, 0x89, 0x8A, 0x8B, 0x8C, 0x8D, 0x90):
                    roots.add(number(q, id_size)); q += id_size
                elif kind == 0x01:
                    roots.add(number(q, id_size)); q += id_size * 2
                elif kind in (0x02, 0x03, 0x08, 0x8E):
                    roots.add(number(q, id_size)); q += id_size + 8
                elif kind in (0x04, 0x06):
                    roots.add(number(q, id_size)); q += id_size + 4
                elif kind == 0xFE:
                    q += 4 + id_size
                elif kind == 0x20:
                    cid = number(q, id_size); q += id_size + 4
                    parent = number(q, id_size)
                    loaders[cid] = number(q + id_size, id_size)
                    q += id_size * 6 + 4
                    count = number(q, 2); q += 2
                    for _ in range(count):
                        q += 2; typ = data[q]; q += 1 + sizes[typ]
                    count = number(q, 2); q += 2
                    static = {}
                    for _ in range(count):
                        name = number(q, id_size); q += id_size
                        typ = data[q]; q += 1
                        static[name] = (typ, number(q, sizes[typ])); q += sizes[typ]
                    count = number(q, 2); q += 2
                    fields = []
                    for _ in range(count):
                        fields.append((number(q, id_size), data[q + id_size])); q += id_size + 1
                    classes[cid] = (parent, static, fields)
                elif kind == 0x21:
                    oid = number(q, id_size); q += id_size + 4
                    cid = number(q, id_size); q += id_size
                    count = number(q, 4); q += 4
                    instances[oid] = (cid, q, count); q += count
                elif kind == 0x22:
                    oid = number(q, id_size); q += id_size + 4
                    count = number(q, 4); q += 4 + id_size
                    arrays[oid] = [number(q + i * id_size, id_size) for i in range(count)]
                    q += count * id_size
                elif kind == 0x23:
                    oid = number(q, id_size); q += id_size + 4
                    count = number(q, 4); q += 4
                    typ = data[q]; q += 1
                    primitives[oid] = (typ, count)
                    q += count * sizes[typ]
                else:
                    raise ValueError(f"Unsupported heap tag {kind:#x}; no proof produced")
            if q != end:
                raise ValueError("Heap record boundary mismatch")
        p = end

    def fields(oid):
        cid, q, count = instances[oid]
        end = q + count
        values = {}
        while cid:
            parent, _, declared = classes[cid]
            for name, typ in declared:
                values[strings[name]] = (typ, number(q, sizes[typ])); q += sizes[typ]
            cid = parent
        if q != end:
            raise ValueError("Instance field boundary mismatch")
        return values

    lab = next(cid for cid, name in names.items() if strings[name] == "R14JvmLab")
    loader = loaders[lab]
    root_thread = next((oid for oid in roots if oid in instances
                        and fields(oid).get("contextClassLoader", (0, 0))[1] == loader), None)
    if root_thread is None and lab not in roots:
        raise ValueError("Neither a class root nor a root-thread class-loader path was found")
    static = {strings[name]: value for name, value in classes[lab][1].items()}
    root = static["retained"][1]
    chunk_array = fields(root)["chunks"][1]
    chunks = arrays[chunk_array]
    payloads = [fields(chunk)["payload"][1] for chunk in chunks]
    if len(chunks) != 16 or any(primitives[oid] != (8, 1024 * 1024) for oid in payloads):
        raise ValueError("Unexpected lab retention graph")
    return {
        "scope": "specific reference path in isolated lab heap, not a general retained-size analysis",
        "root_path": ("GC root Thread -> contextClassLoader -> loaded class R14JvmLab (VM class-loader association) -> "
                      if root_thread else "GC root class R14JvmLab -> ")
                     + "static retained -> RetentionRoot.chunks -> RetainedChunk[16] -> payload byte[1048576]",
        "chunks": len(chunks), "payload_bytes": sum(primitives[oid][1] for oid in payloads),
        "root_thread_id": hex(root_thread) if root_thread else None,
        "class_loader_id": hex(loader), "class_id": hex(lab), "retention_root_id": hex(root),
        "first_payload_id": hex(payloads[0]),
    }


if __name__ == "__main__":
    print(json.dumps(inspect(sys.argv[1]), ensure_ascii=False, indent=2))
