"""Execute only the fingerprinted native Holtek regression on synthetic profiles."""
import csv
import itertools
import math
import pathlib
import struct
import sys
from unicorn import Uc, UC_ARCH_ARM64, UC_MODE_ARM, UC_HOOK_CODE
from unicorn.arm64_const import UC_ARM64_REG_LR, UC_ARM64_REG_PC, UC_ARM64_REG_SP
from verify_holtek_elf import sections, EXPECTED

BASE = 0x100000
ENTRY = BASE + 0x6a58
END = BASE + 0x6bcc
STOP = BASE + 0x30000
# The six GOT slots and their targets were checked against the APK's ELF relocations.
SLOTS = {0x1be90:0x1c7f8, 0x1bf18:0x1c7f0, 0x1bd40:0x1c810,
         0x1bf40:0x1c800, 0x1bea8:0x1c804, 0x1bd50:0x1c8f0}

def main():
    data = pathlib.Path(sys.argv[1]).read_bytes()
    if sections(data) != EXPECTED:
        raise ValueError("unrecognized native library")
    uc = Uc(UC_ARCH_ARM64, UC_MODE_ARM)
    uc.mem_map(BASE, 0x40000)
    off = struct.unpack_from('<Q', data, 32)[0]
    size, count = struct.unpack_from('<HH', data, 54)
    for i in range(count):
        typ, flags, start, va, pa, filesz, memsz, align = struct.unpack_from('<IIQQQQQQ', data, off + i*size)
        if typ == 1:
            if va + memsz > 0x30000 or start + filesz > len(data):
                raise ValueError("unexpected LOAD")
            uc.mem_write(BASE + va, data[start:start+filesz])
    for slot, target in SLOTS.items():
        uc.mem_write(BASE+slot, struct.pack('<Q', BASE+target))
    def guard(uc, address, size, user_data):
        if not ENTRY <= address < END:
            raise RuntimeError("execution left isolated regression")
    uc.hook_add(UC_HOOK_CODE, guard)
    profiles = itertools.product(
        [90,159.9,160,160.1,220],
        [10.1,49.9,50,60,60.1,60.9,61,199.9],
        [75,300,800,1500], [6,49,50,51,99], [0,1])
    count = 0
    with open(sys.argv[2], 'w', newline='') as output:
        writer = csv.writer(output)
        for h,w,z,age,sex in profiles:
            for address, fmt, val in [(0x1c7f8,'d',h),(0x1c7f0,'d',w),
                (0x1c810,'d',z),(0x1c800,'i',age),(0x1c804,'i',sex),
                (0x1c8f0,'d',float('nan'))]:
                uc.mem_write(BASE+address,struct.pack('<'+fmt,val))
            uc.reg_write(UC_ARM64_REG_SP,BASE+0x3f000)
            uc.reg_write(UC_ARM64_REG_LR,STOP)
            uc.emu_start(ENTRY,STOP,count=256)
            if uc.reg_read(UC_ARM64_REG_PC)!=STOP:
                raise RuntimeError("regression did not return")
            result=struct.unpack('<d',uc.mem_read(BASE+0x1c8f0,8))[0]
            if not math.isfinite(result) or not 5<=result<=75:
                raise RuntimeError("native result missing or invalid")
            writer.writerow([h,w,z,age,sex,repr(result)])
            count+=1
    if count!=1600:
        raise RuntimeError("unexpected coverage")
    print("Native regression executed for",count,"synthetic profiles")

if __name__=='__main__':
    main()
