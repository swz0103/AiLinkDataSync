"""Research-only ELF section fingerprint check. No vendor binary is stored."""
import hashlib
import pathlib
import struct
import sys

EXPECTED = {
    ".dynsym": "e17091935168b85859bcd73a8f6ddbfd129ec4a02b3e6ba15859609c203f3c00",
    ".dynstr": "f5377956aa9629aed596ac882986e6bffea7b411ddd57889cae6347735cd93d6",
    ".rela.dyn": "3341a2145a6c43eae853f35ac131ed39bff888efe0ed0ffd6583e2838998a893",
    ".text": "58c10da14cc290e05898e30e26b24555514b94ea5b0c61d0834705fbab2195f2",
    ".rodata": "0fb3616ea9d6f1afce1d5990d573de70ca5a1f6f2b7f46189d69644ccafd5c3a",
    ".got": "f882f8241b24b2e45e8225abd2bbb5c12d76f4e8e91608a7512f89d8a2ca0fb3",
    ".data": "345434f8ec050a714a00aa15fff1d34cb778901cbf8398cef2d6b8a406eab485"
}

def sections(data):
    if data[:6] != b'\x7fELF\x02\x01':
        raise ValueError("expected little-endian ELF64")
    if struct.unpack_from('<H', data, 18)[0] != 183:
        raise ValueError("expected AArch64")
    offset = struct.unpack_from('<Q', data, 40)[0]
    entry, count, names = struct.unpack_from('<HHH', data, 58)
    if entry != 64 or not 0 <= names < count or offset + entry * count > len(data):
        raise ValueError("invalid section table")
    def header(i):
        return struct.unpack_from('<IIQQQQIIQQ', data, offset + i * entry)
    names_header = header(names)
    if names_header[4] + names_header[5] > len(data):
        raise ValueError("invalid names")
    strings = data[names_header[4]:names_header[4] + names_header[5]]
    result = {}
    for i in range(count):
        name, typ, flags, addr, start, size, *_ = header(i)
        end = strings.find(b'\0', name)
        if end < 0:
            raise ValueError("invalid section name")
        name = strings[name:end].decode('ascii')
        if name in EXPECTED:
            if typ == 8 or start + size > len(data) or name in result:
                raise ValueError("invalid section: " + name)
            result[name] = hashlib.sha256(data[start:start+size]).hexdigest()
    return result

def main():
    data = pathlib.Path(sys.argv[1]).read_bytes()
    actual = sections(data)
    failed = False
    for name, expected in EXPECTED.items():
        match = actual.get(name) == expected
        print(name, actual.get(name, "missing"), "MATCH" if match else "MISMATCH")
        failed |= not match
    return int(failed)

if __name__ == '__main__':
    sys.exit(main())
