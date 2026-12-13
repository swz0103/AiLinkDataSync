"""Compare against the actual isolated AArch64 impedance function, not a formula."""
import csv
import pathlib
import struct
import sys
from unicorn import Uc, UC_ARCH_ARM64, UC_MODE_ARM, UC_HOOK_CODE
from unicorn.arm64_const import UC_ARM64_REG_LR, UC_ARM64_REG_PC, UC_ARM64_REG_SP, UC_ARM64_REG_W0, UC_ARM64_REG_W1, UC_ARM64_REG_W2
from verify_holtek_elf import sections, EXPECTED

BASE = 0x100000
ENTRY = BASE + 0x57f0
END = BASE + 0x5868
STOP = BASE + 0x30000
ERROR_SLOT = BASE + 0x1bd08
ERROR_WORD = BASE + 0x1c808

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
    uc.mem_write(ERROR_SLOT, struct.pack('<Q', ERROR_WORD))
    def guard(uc, address, size, user_data):
        if not ENTRY <= address < END:
            raise RuntimeError("execution left isolated impedance function")
    uc.hook_add(UC_HOOK_CODE, guard)
    # Cover every high/middle byte pair, with a varying low byte.
    encoded = ((hi<<16)|(mid<<8)|((hi+mid)&255) for hi in range(256) for mid in range(256))
    def evaluate(x, mode, n):
        flag = 16 << (n % 5)
        initial = 3
        uc.mem_write(ERROR_WORD,struct.pack('<I', initial))
        uc.reg_write(UC_ARM64_REG_SP, BASE+0x3f000)
        uc.reg_write(UC_ARM64_REG_LR, STOP)
        uc.reg_write(UC_ARM64_REG_W0, x & 0xffffffff)
        uc.reg_write(UC_ARM64_REG_W1, mode)
        uc.reg_write(UC_ARM64_REG_W2, flag)
        uc.emu_start(ENTRY, STOP, count=64)
        if uc.reg_read(UC_ARM64_REG_PC)!=STOP:
            raise RuntimeError("native impedance function did not return")
        val = uc.reg_read(UC_ARM64_REG_W0)
        if val >= 2**31:
            val -= 2**32
        errors = struct.unpack('<I', uc.mem_read(ERROR_WORD,4))[0]
        return [x,mode,val,initial,flag,errors]
    with open(sys.argv[2], 'w', newline='') as output:
        writer=csv.writer(output)
        n=0
        for x in encoded:
            writer.writerow(evaluate(x,1,n))
            n+=1
        for x in [0xffffff,0x000001,0x000003,0x000400,0x000401]:
            writer.writerow(evaluate(x,1,n))
            n+=1
        for x in [-1,0,74,75,76,1499,1500,1501,65535]:
            writer.writerow(evaluate(x,0,n))
            n+=1
    if n!=65550:
        raise RuntimeError("unexpected coverage")
    print("Native impedance function executed for",n,"synthetic cases")

if __name__=='__main__':
    main()
