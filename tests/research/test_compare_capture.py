import unittest
from compare_capture import properties, PATHS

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

if __name__=="__main__": unittest.main()
