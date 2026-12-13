"""Generate independent segment references by executing the fingerprinted native code.

Inputs include independently supplied synthetic body-fat mass. This is a standalone
segment-function oracle, not the complete vendor pipeline or physiological validation.
"""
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
ENTRY = BASE + 0x5868
END = BASE + 0x5d58
STOP = BASE + 0x30000
# GOT offsets and data addresses from the pinned SDK ELF relocations.
INPUTS = {
    "height_cm": (114320,116728),
    "weight_kg": (114456,116720),
    "fat_kg": (114104,117008),
    "body_ohm": (113984,116752),
    "left_arm_ohm": (113896,116776),
    "left_leg_ohm": (114552,116760),
    "right_arm_ohm": (113920,116784),
    "right_leg_ohm": (113952,116768),
}
OUTPUTS = {
    "fat_pct_trunk": (114472,116792),
    "fat_pct_left_arm": (113888,116816),
    "fat_pct_left_leg": (114072,116800),
    "fat_pct_right_arm": (114112,116824),
    "fat_pct_right_leg": (114616,116808),
    "muscle_pct_trunk": (114248,116832),
    "muscle_pct_left_arm": (114376,116856),
    "muscle_pct_left_leg": (114328,116840),
    "muscle_pct_right_arm": (114608,116864),
    "muscle_pct_right_leg": (114016,116848),
    "fat_kg_trunk": (114424,116872),
    "fat_kg_left_arm": (114656,116896),
    "fat_kg_left_leg": (114432,116880),
    "fat_kg_right_arm": (114240,116904),
    "fat_kg_right_leg": (114672,116888),
    "muscle_kg_trunk": (114640,116912),
    "muscle_kg_left_arm": (114264,116936),
    "muscle_kg_left_leg": (114680,116920),
    "muscle_kg_right_arm": (113960,116944),
    "muscle_kg_right_leg": (114568,116928),
}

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
    for slot,target in [*INPUTS.values(),*OUTPUTS.values()]:
        uc.mem_write(BASE+slot,struct.pack('<Q',BASE+target))
    def guard(uc,address,size,user_data):
        if not ENTRY <= address < END:
            raise RuntimeError("execution left isolated segment function")
    uc.hook_add(UC_HOOK_CODE,guard)
    def evaluate(values):
        for (_,address),value in zip(INPUTS.values(),values):
            uc.mem_write(BASE+address,struct.pack('<d',value))
        for _,address in OUTPUTS.values():
            uc.mem_write(BASE+address,struct.pack('<d',float('nan')))
        uc.reg_write(UC_ARM64_REG_SP,BASE+0x3f000)
        uc.reg_write(UC_ARM64_REG_LR,STOP)
        uc.emu_start(ENTRY,STOP,count=1024)
        if uc.reg_read(UC_ARM64_REG_PC)!=STOP:
            raise RuntimeError("native segment function did not return")
        actual=[struct.unpack('<d',uc.mem_read(BASE+a,8))[0] for _,a in OUTPUTS.values()]
        if any(not math.isfinite(x) for x in actual):
            raise RuntimeError("nonfinite native segment result: "+repr(values))
        return actual
    minima=[float('inf')]*len(OUTPUTS)
    maxima=[float('-inf')]*len(OUTPUTS)
    n=0
    with open(sys.argv[2],'w',newline='') as output:
        writer=csv.writer(output)
        writer.writerow([*INPUTS,*OUTPUTS])
        for h,w,fraction in itertools.product([150,190],[50,100],[0.15,0.35]):
            for impedances in itertools.product([200,500,900],repeat=5):
                values=[h,w,w*fraction,*impedances]
                result=evaluate(values)
                writer.writerow([*values,*result])
                minima=[min(a,b) for a,b in zip(minima,result)]
                maxima=[max(a,b) for a,b in zip(maxima,result)]
                n+=1
    if n!=1944:
        raise RuntimeError("unexpected coverage")
    print("Native segment reference profiles=",n,"outputs per profile=",len(OUTPUTS))
    for name,lo,hi in zip(OUTPUTS,minima,maxima):
        print(name,"min=",lo,"max=",hi)
if __name__=='__main__':
    main()
