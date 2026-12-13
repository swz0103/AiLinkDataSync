"""Isolated native JNI profile and five-path input validation; synthetic data only."""
import csv
import itertools
import pathlib
import struct
import sys
from unicorn import Uc, UC_ARCH_ARM64, UC_MODE_ARM, UC_HOOK_CODE
from unicorn.arm64_const import (
    UC_ARM64_REG_LR, UC_ARM64_REG_PC, UC_ARM64_REG_SP,
    UC_ARM64_REG_D0, UC_ARM64_REG_D1, UC_ARM64_REG_W0, UC_ARM64_REG_W2,
    UC_ARM64_REG_W3, UC_ARM64_REG_W4, UC_ARM64_REG_W5, UC_ARM64_REG_W6, UC_ARM64_REG_W7)
from verify_holtek_elf import sections, EXPECTED

BASE=0x100000
STOP=BASE+0x30000
SLOTS={0x1be90:0x1c7f8,0x1bf18:0x1c7f0,0x1bf40:0x1c800,
       0x1bea8:0x1c804,0x1bd08:0x1c808,0x1bd40:0x1c810,
       0x1bf78:0x1c818,0x1bd20:0x1c820,0x1bce8:0x1c828,0x1bd00:0x1c830}
SDK_ADDRESSES=[0x1c810,0x1c828,0x1c818,0x1c830,0x1c820]
REGS=[UC_ARM64_REG_W2,UC_ARM64_REG_W3,UC_ARM64_REG_W4,UC_ARM64_REG_W5,UC_ARM64_REG_W6]

def main():
    data=pathlib.Path(sys.argv[1]).read_bytes()
    if sections(data)!=EXPECTED:
        raise ValueError("unrecognized native library")
    uc=Uc(UC_ARCH_ARM64,UC_MODE_ARM)
    uc.mem_map(BASE,0x40000)
    off=struct.unpack_from('<Q',data,32)[0]
    size,count=struct.unpack_from('<HH',data,54)
    for i in range(count):
        typ,flags,start,va,pa,filesz,memsz,align=struct.unpack_from('<IIQQQQQQ',data,off+i*size)
        if typ==1:
            if va+memsz>0x30000 or start+filesz>len(data):
                raise ValueError("unexpected LOAD")
            uc.mem_write(BASE+va,data[start:start+filesz])
    for slot,target in SLOTS.items():
        uc.mem_write(BASE+slot,struct.pack('<Q',BASE+target))
    allowed=[0,0]
    def guard(uc,address,size,user_data):
        if not allowed[0]<=address<allowed[1]:
            raise RuntimeError("execution left isolated JNI function")
    uc.hook_add(UC_HOOK_CODE,guard)
    def run(start,end):
        allowed[:]=[BASE+start,BASE+end]
        uc.reg_write(UC_ARM64_REG_SP,BASE+0x3f000)
        uc.reg_write(UC_ARM64_REG_LR,STOP)
        uc.emu_start(BASE+start,STOP,count=512)
        if uc.reg_read(UC_ARM64_REG_PC)!=STOP:
            raise RuntimeError("native function did not return")
        result=uc.reg_read(UC_ARM64_REG_W0)
        if struct.unpack('<I',uc.mem_read(BASE+0x1c808,4))[0]!=result:
            raise RuntimeError("native error state differs from return")
        return result
    def evaluate(h,w,age,sex,mode,values):
        uc.mem_write(BASE+0x1c808,struct.pack('<I',0xffffffff))
        uc.reg_write(UC_ARM64_REG_D0,struct.unpack('<Q',struct.pack('<d',w))[0])
        uc.reg_write(UC_ARM64_REG_D1,struct.unpack('<Q',struct.pack('<d',h))[0])
        uc.reg_write(UC_ARM64_REG_W2,age&0xffffffff)
        uc.reg_write(UC_ARM64_REG_W3,sex&0xffffffff)
        profile=run(0x54ac,0x5544)
        for address in SDK_ADDRESSES:
            uc.mem_write(BASE+address,struct.pack('<d',float('nan')))
        for reg,i in zip(REGS,[0,2,4,1,3]):
            uc.reg_write(reg,values[i]&0xffffffff)
        uc.reg_write(UC_ARM64_REG_W7,mode)
        combined=run(0x5544,0x57f0)
        decoded=[int(struct.unpack('<d',uc.mem_read(BASE+a,8))[0]) for a in SDK_ADDRESSES]
        return [h,w,age,sex,mode,*values,profile,combined,*decoded]
    n=0
    with open(sys.argv[2],'w',newline='') as output:
        writer=csv.writer(output)
        for h,w,age,sex in itertools.product(
            [89.9,90,90.1,170,219.9,220,220.1],
            [9.9,10,10.1,70,199.9,200,200.1],
            [5,6,7,49,50,99,100],[-1,0,1,2]):
            writer.writerow(evaluate(h,w,age,sex,1,[0x400,0x300,0x500,0x600,0x700]))
            n+=1
        for mode,mask,bad_profile in itertools.product([0,1],range(32),[False,True]):
            valid=[512,384,640,768,896] if mode==0 else [0x400,0x300,0x500,0x600,0x700]
            values=[(65535 if mode==0 else 0xffffff) if mask&(1<<i) else valid[i] for i in range(5)]
            writer.writerow(evaluate(170,70,5 if bad_profile else 30,1,mode,values))
            n+=1
    if n!=1500:
        raise RuntimeError("unexpected coverage")
    print("Native JNI profile and five-path validation cases=",n)

if __name__=='__main__':
    main()
