import unittest
import json, pathlib, tempfile, zipfile, subprocess, sys
from compare_capture import properties, PATHS, METRICS

class BridgeTest(unittest.TestCase):
    def setUp(self):
        self.c=dict(recordId="synthetic",referenceFile="report.pdf",weightKg=70,adc=[1024]*5,referenceRelation="REPEAT_MEASUREMENT")
        self.r=dict(recordId="synthetic",heightCm=180,weightKg=70,age=40,nativeSex=0,impedance=dict.fromkeys(PATHS,512),metrics={"bmi":21.6})
    def test_repeat(self):
        p,paired=properties(self.c,self.r)
        self.assertFalse(paired)
        self.assertNotIn("adc=",p)
        self.assertIn("report.bmi=21.6",p)
    def test_same(self):
        self.c["referenceRelation"]="SAME_SESSION_USER_CONFIRMED"
        p,paired=properties(self.c,self.r)
        self.assertTrue(paired)
        self.assertIn("adc=1024,1024,1024,1024,1024",p)
        self.r["weightKg"]=71
        with self.assertRaises(ValueError): properties(self.c,self.r)
    def test_wrong_record(self):
        self.r["recordId"]="other"
        with self.assertRaises(ValueError): properties(self.c,self.r)
    def test_injection(self):
        self.r["metrics"]["bmi"]="21\nadc=1"
        with self.assertRaises(ValueError): properties(self.c,self.r)

class EndToEndTest(unittest.TestCase):
    def test_direct_comparator_unconfirmed_adc_cannot_pass(self):
        script=pathlib.Path(__file__).resolve().parents[1]/"compare-ailink-report.sh"
        data="heightCm=180\nweightKg=70\nage=40\nnativeSex=0\nreport.bmi=21.6\nadc=1024,1280,1536,1792,2048\n"
        data+="".join(f"reportZ.{p}={z}\n" for p,z in zip(PATHS,[512,640,768,896,1024]))
        for flag,expected in [("",1),("sameSessionConfirmed=false\n",1),("sameSessionConfirmed=true\n",0)]:
            with self.subTest(flag=flag):
                result=subprocess.run(["bash",str(script)],input=data+flag,capture_output=True,text=True,timeout=60)
                self.assertEqual(result.returncode,expected,result.stderr+result.stdout)
                self.assertIn("Impedance compared=5 different=0",result.stdout)
                self.assertIn("Composition compared=1 different=0",result.stdout)

    def test_real_java_bridge(self):
        uid="12345678-1234-1234-1234-123456789abc"
        time="2025-01-01T00:00:00Z"
        adc=[1024]*5
        raw=f"{time} SESSION kg=70.0 algorithm=1 singleFrequencyReady=true algorithmInput={adc} recordId={uid} source=foreground"
        m=dict(schema="ailink-research-pair-v1",recordId=uid,capturedAt=time,source="foreground",algorithmId=1,weightKg=70,cid="unknown",vid="unknown",pid="unknown",adc=adc,adcOrder=list(PATHS),frequencyHz=None,physicalQuantity="UNVERIFIED",pathVerified=False,referenceRelation="REPEAT_MEASUREMENT",referenceFile="report.pdf")
        ref=dict(recordId=uid,heightCm=180,weightKg=70,age=40,nativeSex=0,impedance=dict.fromkeys(PATHS,512),metrics={"bmi":21.6})
        with tempfile.TemporaryDirectory() as d:
            archive=pathlib.Path(d)/"synthetic.zip"
            reference=pathlib.Path(d)/"reference.json"
            with zipfile.ZipFile(archive,"w") as z:
                z.writestr("measurement.json",json.dumps(m))
                z.writestr("raw-session.txt",raw)
                z.writestr("report.pdf",b"%PDF-1.7\n% synthetic signature only; not a real report")
            def run():
                reference.write_text(json.dumps(ref),encoding="utf-8")
                return subprocess.run([sys.executable,str(pathlib.Path(__file__).with_name("compare_capture.py")),str(archive),str(reference)],capture_output=True,text=True,timeout=60)
            result=run()
            self.assertEqual(result.returncode,0,result.stderr+result.stdout)
            self.assertIn("Composition compared=1 different=0",result.stdout)
            self.assertIn("ADC comparison skipped",result.stdout)
            self.assertNotIn("Impedance compared=",result.stdout)
            ref["metrics"]["bmi"]=99
            result=run()
            self.assertEqual(result.returncode,1,result.stderr+result.stdout)
            self.assertIn("Composition compared=1 different=1",result.stdout)
            ref["recordId"]="wrong"
            result=run()
            self.assertNotEqual(result.returncode,0)
            self.assertNotIn("Composition compared=",result.stdout)


    def test_paired_distinct_paths_and_all_metrics(self):
        uid="12345678-1234-1234-1234-123456789abc"
        time="2025-01-01T00:00:00Z"
        adc=[1024,1280,1536,1792,2048]
        raw=f"{time} SESSION kg=70.0 algorithm=1 singleFrequencyReady=true algorithmInput={adc} recordId={uid} source=foreground"
        m=dict(schema="ailink-research-pair-v1",recordId=uid,capturedAt=time,source="foreground",algorithmId=1,weightKg=70,cid="unknown",vid="unknown",pid="unknown",adc=adc,adcOrder=list(PATHS),frequencyHz=None,physicalQuantity="UNVERIFIED",pathVerified=False,referenceRelation="SAME_SESSION_USER_CONFIRMED",referenceFile="report.pdf")
        ref=dict(recordId=uid,heightCm=180,weightKg=70,age=40,nativeSex=0,impedance=dict(zip(PATHS,[512,640,768,896,1024])),metrics={"bmi":21.6})
        with tempfile.TemporaryDirectory() as d:
            archive=pathlib.Path(d)/"synthetic.zip"
            reference=pathlib.Path(d)/"reference.json"
            with zipfile.ZipFile(archive,"w") as z:
                z.writestr("measurement.json",json.dumps(m))
                z.writestr("raw-session.txt",raw)
                z.writestr("report.pdf",b"%PDF-1.7\n% synthetic signature only; not a real report")
            def run():
                reference.write_text(json.dumps(ref),encoding="utf-8")
                return subprocess.run([sys.executable,str(pathlib.Path(__file__).with_name("compare_capture.py")),str(archive),str(reference)],capture_output=True,text=True,timeout=60)
            result=run()
            self.assertEqual(result.returncode,0,result.stderr+result.stdout)
            self.assertIn("Impedance compared=5 different=0",result.stdout)
            ref["impedance"]["leftArm"],ref["impedance"]["rightArm"]=ref["impedance"]["rightArm"],ref["impedance"]["leftArm"]
            result=run()
            self.assertEqual(result.returncode,1,result.stderr+result.stdout)
            self.assertIn("Impedance compared=5 different=2",result.stdout)
            ref["impedance"]=dict(zip(PATHS,[512,640,768,896,1024]))
            # Deliberately impossible reference values test every metric's failure path,
            # not vendor numerical equivalence.
            ref["metrics"]=dict.fromkeys(METRICS, -9999)
            result=run()
            self.assertEqual(result.returncode,1,result.stderr+result.stdout)
            self.assertIn("Composition compared=10 different=10",result.stdout)
            self.assertIn("Impedance compared=5 different=0",result.stdout)
            for metric in METRICS:
                self.assertTrue(any(line.startswith(metric+",") and line.endswith(",DIFFERENT") for line in result.stdout.splitlines()),metric)

if __name__=="__main__": unittest.main()
