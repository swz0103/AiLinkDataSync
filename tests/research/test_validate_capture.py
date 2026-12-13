import tempfile, zipfile, json, pathlib, unittest
from validate_capture import validate

class CaptureTest(unittest.TestCase):
    def test_archive(self):
        uid="12345678-1234-1234-1234-123456789abc"
        time="2025-01-01T00:00:00Z"
        raw=f"{time} SESSION kg=70.0 algorithm=1 singleFrequencyReady=true algorithmInput=[1024, 768, 512, 768, 512] recordId={uid} source=foreground"
        m=dict(schema="ailink-research-pair-v1",recordId=uid,capturedAt=time,source="foreground",algorithmId=1,weightKg=70,cid="unknown",vid="unknown",pid="unknown",adc=[1024,768,512,768,512],adcOrder=["body","leftArm","leftLeg","rightArm","rightLeg"],frequencyHz=None,physicalQuantity="UNVERIFIED",pathVerified=False,referenceRelation="REPEAT_MEASUREMENT",referenceFile=None)
        with tempfile.TemporaryDirectory() as d:
            p=pathlib.Path(d)/"synthetic.zip"
            def write(meta):
                with zipfile.ZipFile(p,"w") as z:
                    z.writestr("measurement.json",json.dumps(meta))
                    z.writestr("raw-session.txt",raw)
            write(m)
            self.assertEqual(validate(p)["structure"],"PASS")
            for changes in (dict(adc=[1]*5),dict(frequencyHz=50000),dict(referenceRelation="SAME_SESSION_USER_CONFIRMED"),dict(cid="0013")):
                write(dict(m,**changes))
                with self.assertRaises(ValueError): validate(p)

if __name__=="__main__": unittest.main()
