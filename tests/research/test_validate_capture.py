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
            def write(meta, raw_record=raw, json_text=None):
                with zipfile.ZipFile(p,"w") as z:
                    z.writestr("measurement.json",json.dumps(meta) if json_text is None else json_text)
                    z.writestr("raw-session.txt",raw_record)
            write(m)
            self.assertEqual(validate(p), dict(structure="PASS", relation="REPEAT_MEASUREMENT", physicalCalibration="UNVERIFIED", vendorEquivalence="UNVERIFIED", rawAdcCoverage=dict(status="NOT_PRESENT",channelIds=[],missingObserved=None,markerChannels=[],algorithmInputMatches=None)))
            for changes in (dict(adc=[1]*5),dict(frequencyHz=50000),dict(referenceRelation="SAME_SESSION_USER_CONFIRMED"),dict(cid="0013"),dict(algorithmId=True),dict(algorithmId=1.0),dict(adc=[1024.0,768,512,768,512]),dict(weightKg=True)):
                write(dict(m,**changes))
                with self.assertRaises(ValueError): validate(p)

            for suffix in (" kg=70.0", " algorithmInput=[1024,768,512,768,512]", " source=foreground"):
                with self.subTest(suffix=suffix):
                    write(m, raw_record=raw+suffix)
                    with self.assertRaises(ValueError): validate(p)
            write(m, json_text=json.dumps(m)[:-1]+', "algorithmId": 1}')
            with self.assertRaises(ValueError): validate(p)
            # Equal numeric values must not permit bool to masquerade as ADC.
            one=dict(m, adc=[True,768,512,768,512])
            write(one, raw_record=raw.replace("[1024,", "[1,"))
            with self.assertRaises(ValueError): validate(p)
            write(dict(m,weightKg=True), raw_record=raw.replace("kg=70.0","kg=1"))
            with self.assertRaises(ValueError): validate(p)
            # Same format as the app's Java TreeMap; these are fictional ADC words.
            def channels(payload, cid="0013", vector=None):
                record=raw.replace(" SESSION ", " SESSION adc={"+payload+"} ")
                if cid!="unknown":
                    record+=" identityCID="+cid
                meta=dict(m,cid=cid)
                if vector is not None:
                    meta["adc"]=vector
                    record=record.replace("[1024, 768, 512, 768, 512]",str(vector))
                write(meta,raw_record=record)
                return validate(p)

            good="0=123, 1=456, 2=768, 3=768, 4=512, 5=512, 7=1024"
            full=channels(good)
            self.assertEqual(full["rawAdcCoverage"],dict(
                status="ALL_SEVEN_OBSERVED_PATHS_PRESENT",channelIds=[0,1,2,3,4,5,7],
                missingObserved=[],markerChannels=[],algorithmInputMatches=True))
            self.assertEqual(full["physicalCalibration"],"UNVERIFIED")
            self.assertEqual(full["vendorEquivalence"],"UNVERIFIED")
            self.assertNotIn("1024",json.dumps(full))
            self.assertEqual(channels(good.replace("0=123, 1=456, ",""))["rawAdcCoverage"]["missingObserved"],[0,1])
            self.assertEqual(channels(good,cid="unknown")["rawAdcCoverage"]["status"],"PROFILE_UNCONFIRMED")
            self.assertEqual(channels(good.replace("1=456","1=-2"))["rawAdcCoverage"]["status"],"OBSERVED_PATHS_INCLUDE_MARKERS")
            self.assertEqual(channels(good.replace("7=1024","6=-1, 7=1024"))["rawAdcCoverage"]["markerChannels"],[6])
            self.assertEqual(channels(good.replace("7=1024","6=2048, 7=1024"),vector=[2048,768,512,768,512])["rawAdcCoverage"]["algorithmInputMatches"],True)
            for payload in (good.replace("2=768","2=769"),good+", 2=768",good+", 11=0",
                            good.replace("0=123","0=2147483648"),good.replace("0=123","0=-2147483649"),
                            good.replace("7=1024","6=2048, 7=1024"),good.replace("7=1024","7=-1"),""):
                with self.subTest(payload=payload),self.assertRaises(ValueError):
                    channels(payload)
            write(m,raw_record=raw+" adc={"+good+"} adc={"+good+"}")
            with self.assertRaises(ValueError): validate(p)

            # Signature screening is not proof of report integrity or pairing.
            signatures = (
                ("report.pdf", b"%PDF-1.7\n", True),
                ("report.pdf", b"%PDF-2.0\r\n", True),
                ("report.image", b"\x89PNG\r\n\x1a\n", True),
                ("report.image", b"\xff\xd8\xff", True),
                ("report.image", b"RIFF\x00\x00\x00\x00WEBP", True),
                ("report.image", b"GIF87a", True),
                ("report.image", b"GIF89a", True),
                ("report.pdf", b"%PDF-1.7", False),
                ("report.pdf", b"plain text", False),
                ("report.pdf", b"\x89PNG\r\n\x1a\n", False),
                ("report.image", b"%PDF-1.7\n", False),
                ("report.image", b"RIFF\x00\x00\x00\x00WAVE", False),
                ("report.image", b"", False),
            )
            for name, payload, accepted in signatures:
                with self.subTest(name=name, payload=payload):
                    write(dict(m, referenceFile=name))
                    with zipfile.ZipFile(p, "a") as z:
                        z.writestr(name, payload)
                    if accepted:
                        result = validate(p)
                        self.assertEqual(result["relation"], "REPEAT_MEASUREMENT")
                        self.assertEqual(result["physicalCalibration"], "UNVERIFIED")
                        self.assertEqual(result["vendorEquivalence"], "UNVERIFIED")
                    else:
                        with self.assertRaisesRegex(ValueError, "unsupported report signature"):
                            validate(p)

            write(m)
            self.assertEqual(validate(p)["vendorEquivalence"],"UNVERIFIED")

if __name__=="__main__": unittest.main()
