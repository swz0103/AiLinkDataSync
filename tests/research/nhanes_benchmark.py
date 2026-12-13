"""Public-data engineering benchmark, not a population survey estimate or device validation."""
import hashlib
import io
import json
import pathlib
import subprocess
import sys
import urllib.request
import numpy as np
import pandas as pd

ROOT=pathlib.Path(__file__).resolve().parents[2]
BASE="https://wwwn.cdc.gov/Nchs/Data/Nhanes/Public/2003/DataFiles/"
FILES={
    "DEMO_C":["SEQN","RIDAGEYR","RIAGENDR","RIDRETH1"],
    "BMX_C":["SEQN","BMXHT","BMXWT"],
    "BIX_C":["SEQN","BIAEXSTS","BIDFIT","BIXS050K","BIXC050K","BIDFFM"],
    "DXX_C":["SEQN","_MULT_","DXAEXSTS","DXITOT","DXDTOLI","DXDTOFAT","DXDTOTOT","DXDTOPF"],
}
def load(name,cache):
    path=cache/(name+".xpt")
    if not path.exists():
        url=BASE+name+(".xpt" if name!="DXX_C" else ".xpt")
        with urllib.request.urlopen(urllib.request.Request(url,headers={"User-Agent":"Research NHANES benchmark"}),timeout=120) as response:
            data=response.read()
        if not data.startswith(b"HEADER RECORD"):
            raise ValueError("not a SAS transport file: "+name)
        path.write_bytes(data)
    data=path.read_bytes()
    print(name,len(data),hashlib.sha256(data).hexdigest(),flush=True)
    table=pd.read_sas(io.BytesIO(data),format="xport")
    missing=set(FILES[name])-set(table.columns)
    if missing: raise ValueError(f"{name} missing {missing}")
    table=table[FILES[name]].copy()
    # Pandas IBM-format XPORT decoder represents SAS numeric zero as this exact
    # positive underflow value in these two documented categorical columns.
    # Never normalize missing values, arbitrary near-zero measurements or code 1/2.
    for field in {"BIX_C":["BIDFIT"],"DXX_C":["DXITOT"]}.get(name,[]):
        encoded_zero=5.397605346934028e-79
        mask=table[field].eq(encoded_zero)
        print("Normalize XPT zero",field,int(mask.sum()),flush=True)
        table.loc[mask,field]=0.0
        allowed={"BIDFIT":[0,1,2,3,4,5,7],"DXITOT":[0,1,2]}[field]
        if not table[field].dropna().isin(allowed).all():
            raise ValueError("unexpected category "+field)
        expected_zero={"BIDFIT":3988,"DXITOT":29385}[field]
        if int(table[field].eq(0).sum())!=expected_zero:
            raise ValueError("zero category count disagrees with official codebook "+field)
    return table,hashlib.sha256(data).hexdigest()

def stats(pred,ref):
    err=np.asarray(pred)-np.asarray(ref)
    if len(err)<2: return {"n":len(err)}
    mean=float(np.mean(err)); sd=float(np.std(err,ddof=1))
    return {"n":len(err),"bias":mean,"mae":float(np.mean(np.abs(err))),
            "rmse":float(np.sqrt(np.mean(err**2))),"loa95":[mean-1.96*sd,mean+1.96*sd]}

def main():
    cache=pathlib.Path(sys.argv[1]);cache.mkdir(parents=True,exist_ok=True)
    loaded={}; hashes={}
    for name in FILES: loaded[name],hashes[name]=load(name,cache)
    dxa=loaded["DXX_C"]
    # One row, only fully measured scans. No averaging or use of imputed outcomes.
    for name,table in loaded.items():
        print("Loaded",name,"rows",len(table),flush=True)
    for name,table,fields in [("DXA",dxa,["_MULT_","DXAEXSTS","DXITOT"]),("BIA",loaded["BIX_C"],["BIAEXSTS","BIDFIT"])]:
        for field in fields:
            print(name,field,table[field].value_counts(dropna=False).to_dict(),flush=True)
    dxa=dxa[(dxa["_MULT_"]==1)&(dxa.DXAEXSTS==1)&(dxa.DXITOT==0)]
    print("Fully measured DXA rows",len(dxa),flush=True)
    joined=loaded["DEMO_C"].merge(loaded["BMX_C"],on="SEQN",validate="one_to_one").merge(loaded["BIX_C"],on="SEQN",validate="one_to_one")
    flow={"joined_bia":len(joined)}
    joined=joined[joined.RIDAGEYR.between(18,49)&joined.RIAGENDR.isin([1,2])]
    flow["adult_18_49"]=len(joined)
    joined=joined[(joined.BIAEXSTS==1)&joined.BIDFIT.isin([0,1,2])]
    flow["completed_bia_good_to_marginal_fit"]=len(joined)
    joined=joined.merge(dxa,on="SEQN",validate="one_to_one")
    flow["measured_dxa"]=len(joined)
    columns=["BMXHT","BMXWT","BIXS050K","DXDTOLI","DXDTOFAT","DXDTOTOT","DXDTOPF"]
    valid=np.isfinite(joined[columns]).all(axis=1)&(joined[columns]>0).all(axis=1)
    print("Cohort before finite/positive filtering",flow,flush=True)
    for col in columns:
        print(col,"finite",int(np.isfinite(joined[col]).sum()),"positive",int((joined[col]>0).sum()),flush=True)
    joined=joined[valid].copy()
    print("After finite/positive filters",len(joined),flush=True)
    for field in ["DXDTOPF","DXDTOLI","DXDTOFAT","DXDTOTOT"]:
        print(field,"min/max",joined[field].min(),joined[field].max(),flush=True)
    joined=joined[(joined.DXDTOPF<100)&(joined.DXDTOLI<joined.DXDTOTOT)&(joined.DXDTOFAT<joined.DXDTOTOT)]
    if len(joined)<100: raise ValueError("unexpectedly small real-data cohort")
    flow["eligible_measured_reference"]=len(joined)
    # Run shipped Java implementation, not a duplicate Python equation.
    build=cache/"java";build.mkdir(exist_ok=True)
    subprocess.run(["javac","-d",str(build),str(ROOT/"app/src/main/java/tw/local/ailinksync/PublishedBiaModels.java"),str(ROOT/"tests/research/NhanesSunRunner.java")],check=True)
    input_text="".join(f"{h},{w},{int(a)},{'MALE' if s==1 else 'FEMALE'},{r}\n" for h,w,a,s,r in joined[["BMXHT","BMXWT","RIDAGEYR","RIAGENDR","BIXS050K"]].itertuples(index=False,name=None))
    proc=subprocess.run(["java","-cp",str(build),"tw.local.ailinksync.NhanesSunRunner"],input=input_text,text=True,capture_output=True,check=True)
    predictions=np.loadtxt(io.StringIO(proc.stdout),delimiter=",",ndmin=2)
    if predictions.shape!=(len(joined),3): raise ValueError("prediction row mismatch")
    joined[["sun_ffm","sun_fat","sun_pct"]]=predictions
    joined["dxa_ffm"]=joined.DXDTOLI/1000
    joined["dxa_fat"]=joined.DXDTOFAT/1000
    joined["dxa_pct"]=joined.DXDTOPF
    joined["xitron_ffm"]=joined.BIDFFM
    joined["xitron_fat"]=joined.BMXWT-joined.BIDFFM
    joined["xitron_pct"]=100*joined.xitron_fat/joined.BMXWT
    sun=joined[np.isfinite(joined[["sun_ffm","sun_fat","sun_pct"]]).all(axis=1)]
    common=sun[np.isfinite(sun.xitron_ffm)&(sun.xitron_ffm>0)&(sun.xitron_ffm<sun.BMXWT)]
    flow["sun_valid"]=len(sun);flow["common_with_xitron"]=len(common)
    if len(common)<100: raise ValueError("insufficient paired comparator rows")
    def group(df):
        result={}
        for name,subset in [("all",df),("male",df[df.RIAGENDR==1]),("female",df[df.RIAGENDR==2])]+[(f"RIDRETH1_{int(code)}",df[df.RIDRETH1==code]) for code in sorted(df.RIDRETH1.dropna().unique())]:
            result[name]={m:{target:stats(subset[f"{m}_{target}"],subset[f"dxa_{target}"]) for target in ["ffm","fat","pct"]} for m in ["sun","xitron"]}
        return result
    output={"source":"NHANES 2003-2004; measured DXA only; unweighted engineering comparison",
            "files_sha256":hashes,"cohort_flow":flow,"sun_all_eligible":{t:stats(sun[f"sun_{t}"],sun[f"dxa_{t}"]) for t in ["ffm","fat","pct"]},
            "paired_comparison":group(common),
            "limitations":["Nonrandom complete-case selection","Xitron HYDRA resistance versus original RJL calibration; transfer exploratory","DXA published values include CDC lean/fat correction","No standing eight-electrode data, no MRI; no claim of AiLink compatibility","RIDRETH1 other/multiracial is not a distinct Asian validation cohort","No population inference or clinical acceptance threshold"]}
    result=pathlib.Path(sys.argv[2]);result.write_text(json.dumps(output,indent=2,allow_nan=False)+"\n")
    print(result.read_text())
if __name__=="__main__":main()
