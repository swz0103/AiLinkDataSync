"""Execute the original all-body JNI metric functions in dependency order.
Only synthetic profiles and a fingerprinted public SDK binary are used.
No JNI environment or external native calls are needed for these numeric functions.
"""
import csv
import itertools
import math
import pathlib
import struct
import sys
from unicorn import Uc, UC_ARCH_ARM64, UC_MODE_ARM, UC_HOOK_CODE
from unicorn.arm64_const import UC_ARM64_REG_LR, UC_ARM64_REG_PC, UC_ARM64_REG_SP, UC_ARM64_REG_D0, UC_ARM64_REG_W0
from verify_holtek_elf import sections, EXPECTED

BASE=0x100000
STOP=BASE+0x30000
SLOTS={
    0x1be90:0x1c7f8,0x1bf18:0x1c7f0,0x1bd40:0x1c810,
    0x1bf40:0x1c800,0x1bea8:0x1c804,
    0x1bd50:0x1c8f0,0x1bdb8:0x1c910,0x1bdb0:0x1c8f8,
    0x1be50:0x1c908,0x1bdd8:0x1c8e8,0x1be30:0x1c8e0,
    0x1be80:0x1c900,0x1bf50:0x1c930,0x1bd58:0x1c948,
    0x1bd38:0x1c960,0x1be10:0x1c990,0x1bd70:0x1c9b0,
    0x1bfc0:0x1c9a0,0x1be70:0x1c158,0x1bf70:0x1c008,
    0x1bfa0:0x1c970,
}
# Name, function entry/end, return type, optional native output address.
METRICS=[
    ("fat_percent",0x687c,0x6a58,"d",0x1c8f0),
    ("fat_kg",0x6bcc,0x6c04,"d",0x1c910),
    ("lean_kg",0x6040,0x6070,"d",None),
    ("bone_kg",0x6cf4,0x6e88,"d",0x1c8f8),
    ("muscle_kg",0x6ee0,0x6ff4,"d",0x1c908),
    ("muscle_percent",0x7108,0x7134,"d",None),
    ("water_percent",0x7430,0x74b0,"d",0x1c8e8),
    ("protein_percent",0x7508,0x7594,"d",0x1c8e0),
    ("bmi",0x65b8,0x6628,"d",0x1c900),
    ("bmr",0x6680,0x6824,"i",None),
]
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
            raise RuntimeError("execution left isolated metric")
    uc.hook_add(UC_HOOK_CODE,guard)
    def evaluate(h,w,z,age,sex):
        for addr,fmt,val in [(0x1c7f8,'d',h),(0x1c7f0,'d',w),
                             (0x1c810,'d',z),(0x1c800,'i',age),(0x1c804,'i',sex)]:
            uc.mem_write(BASE+addr,struct.pack('<'+fmt,val))
        results=[]
        for name,start,end,kind,addr in METRICS:
            allowed[:]=[BASE+start,BASE+end]
            if addr is not None:
                uc.mem_write(BASE+addr,struct.pack('<d',float('nan')))
            uc.reg_write(UC_ARM64_REG_SP,BASE+0x3f000)
            uc.reg_write(UC_ARM64_REG_LR,STOP)
            uc.emu_start(BASE+start,STOP,count=512)
            if uc.reg_read(UC_ARM64_REG_PC)!=STOP:
                raise RuntimeError(name+" did not return")
            if kind=='d':
                val=struct.unpack('<d',struct.pack('<Q',uc.reg_read(UC_ARM64_REG_D0)))[0]
            else:
                val=uc.reg_read(UC_ARM64_REG_W0)
            if not math.isfinite(val):
                raise RuntimeError(name+" nonfinite")
            if addr is not None and struct.unpack('<d',uc.mem_read(BASE+addr,8))[0]!=val:
                raise RuntimeError(name+" native return differs from state")
            results.append(val)
        return results
    n=0
    with open(sys.argv[2],'w',newline='') as output:
        writer=csv.writer(output)
        writer.writerow(['height','weight','body_ohm','age','sex',*[m[0] for m in METRICS]])
        for h,w,z,age,sex in itertools.product(
            [90,150,160,170,220],[10.1,45,49.9,50,60,61,75,199.9],
            [75,300,800,1500],[6,12,13,16,18,29,30,49,50,59,60,99],[0,1]):
            writer.writerow([h,w,z,age,sex,*evaluate(h,w,z,age,sex)])
            n+=1
    if n!=3840:
        raise RuntimeError("unexpected coverage")
    print("Native all-body metric profiles=",n,"metrics per profile=",len(METRICS))
if __name__=='__main__':
    main()
