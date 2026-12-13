"""Offline bridge: validated capture + manually transcribed reference JSON.
No extraction, upload, or automatic claim of same-session equivalence.
"""
import json, math, pathlib, subprocess, sys
from validate_capture import validate

PATHS=("body","leftArm","leftLeg","rightArm","rightLeg")
METRICS=("fatPercent","fatKg","leanKg","boneKg","muscleKg","musclePercent","waterPercent","proteinPercent","bmi","bmr")

def properties(capture, ref):
    if ref["recordId"] != capture["recordId"]:
        raise ValueError("reference record mismatch")
    if not capture["referenceFile"]:
        raise ValueError("reference attachment required")
    def num(value):
        if type(value) not in (int,float) or not math.isfinite(value):
            raise ValueError("invalid numeric field")
        return str(value)
    p={k:num(ref[k]) for k in ("heightCm","weightKg","age","nativeSex")}
    for path in PATHS:
        p["reportZ."+path]=num(ref["impedance"][path])
    metrics=ref["metrics"]
    if not metrics or set(metrics)-set(METRICS):
        raise ValueError("unsupported metrics")
    for k,v in metrics.items():
        p["report."+k]=num(v)
    # Only use ADC for user-confirmed same session, never for a repeat.
    paired=capture["referenceRelation"]=="SAME_SESSION_USER_CONFIRMED"
    if paired:
        if abs(ref["weightKg"]-capture["weightKg"])>0.05:
            raise ValueError("same-session weight mismatch")
        p["adc"]=",".join(str(x) for x in capture["adc"])
        p["sameSessionConfirmed"]="true"
    return "\n".join(k+"="+v for k,v in p.items())+"\n",paired

def main():
    if len(sys.argv)!=3:
        raise ValueError("usage: compare_capture.py capture.zip reference.json")
    _,capture=validate(sys.argv[1],include_measurement=True)
    with open(sys.argv[2],encoding="utf-8") as f:
        ref=json.load(f)
    data,paired=properties(capture,ref)
    script=pathlib.Path(__file__).resolve().parents[1]/"compare-ailink-report.sh"
    print("Reference transcription is user supplied; physical calibration and vendor equivalence UNVERIFIED.",flush=True)
    print("ADC comparison enabled (user-confirmed pairing only)." if paired else "ADC comparison skipped: separate or unknown session.",flush=True)
    result=subprocess.run(["bash",str(script)],input=data,text=True)
    return result.returncode

if __name__=="__main__":
    try:
        sys.exit(main())
    except (ValueError,KeyError,TypeError,OSError):
        sys.exit("Invalid local comparison inputs.")
