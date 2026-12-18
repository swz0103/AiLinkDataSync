"""Offline structural validation of 0.44 exports; never uploads or extracts files."""
import json, re, sys, zipfile, uuid, math
from datetime import datetime

def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("duplicate JSON key")
        result[key] = value
    return result

# Channel IDs observed on the CID 0013 / algorithm 1 device. They are
# capture identifiers, not verified electrode topology or physical ohms.
OBSERVED_CHANNELS = (0, 1, 2, 3, 4, 5, 7)
MARKER_WORDS = {-1, -2}

def check_raw_adc(raw, algorithm_input, cid):
    """Check the Java TreeMap in raw-session.txt without outputting samples."""
    fields = re.findall(r"(?:^| )adc=", raw)
    if not fields:
        return {"status": "NOT_PRESENT", "channelIds": [], "missingObserved": None,
                "markerChannels": [], "algorithmInputMatches": None}
    match = re.search(r"(?:^| )adc=\{([^{}]*)\}(?= |$)", raw)
    if len(fields) != 1 or not match:
        raise ValueError("invalid raw ADC map")
    parts = {}
    for entry in match.group(1).split(","):
        pair = re.fullmatch(r" *(0|[1-9]|10)=(-?(?:0|[1-9][0-9]{0,9})) *", entry)
        if not pair:
            raise ValueError("invalid raw ADC channel")
        channel, value = map(int, pair.groups())
        if channel in parts or not -(2**31) <= value < 2**31:
            raise ValueError("duplicate or out of range raw ADC channel")
        parts[channel] = value

    # Match current EightSession selection exactly. Channel 6 wins when
    # present and not -1; the vector order is intentionally not numeric.
    body = 6 if 6 in parts and parts[6] != -1 else 7
    selected = [parts.get(ch) for ch in (body, 2, 4, 3, 5)]
    if selected != algorithm_input:
        raise ValueError("raw ADC channels do not match algorithm inputs")
    observed = cid.upper() == "0013"
    missing = [ch for ch in OBSERVED_CHANNELS if ch not in parts] if observed else None
    markers = sorted(ch for ch in parts if parts[ch] in MARKER_WORDS)
    if not observed:
        status = "PROFILE_UNCONFIRMED"
    elif missing:
        status = "OBSERVED_PATHS_INCOMPLETE"
    elif set(markers).intersection(OBSERVED_CHANNELS):
        status = "OBSERVED_PATHS_INCLUDE_MARKERS"
    else:
        status = "ALL_SEVEN_OBSERVED_PATHS_PRESENT"
    return {"status": status, "channelIds": sorted(parts),
            "missingObserved": missing, "markerChannels": markers,
            "algorithmInputMatches": True}

def validate(path, *, include_measurement=False):
    with zipfile.ZipFile(path) as z:
        names=z.namelist()
        if len(names)!=len(set(names)) or set(names)-{"measurement.json","raw-session.txt","report.pdf","report.image"}:
            raise ValueError("unexpected archive entries")
        for i in z.infolist():
            if i.file_size > (20*1024*1024 if i.filename.startswith("report.") else 32768):
                raise ValueError("entry too large")
        m=json.loads(z.read("measurement.json"), object_pairs_hook=unique_object)
        raw=z.read("raw-session.txt").decode("utf-8").strip()
        def field(k):
            matches=re.findall(r"(?:^| )"+re.escape(k)+r"=([^ ]+)",raw)
            if len(matches)>1: raise ValueError("duplicate raw field")
            return matches[0] if matches else None
        if m["schema"]!="ailink-research-pair-v1" or "\n" in raw or "\r" in raw:
            raise ValueError("schema or raw record")
        uuid.UUID(m["recordId"])
        datetime.fromisoformat(m["capturedAt"].replace("Z","+00:00"))
        if raw.split(" ",1)[0]!=m["capturedAt"] or field("recordId")!=m["recordId"] or field("source")!=m["source"]:
            raise ValueError("record mismatch")
        if field("singleFrequencyReady")!="true" or field("algorithm")!="1" or type(m["algorithmId"]) is not int or m["algorithmId"]!=1:
            raise ValueError("incomplete or unsupported measurement")
        if type(m["weightKg"]) not in (int, float) or not math.isfinite(m["weightKg"]) or not 0<m["weightKg"]<=500 or float(field("kg"))!=m["weightKg"]:
            raise ValueError("weight mismatch")
        for key in ("cid","vid","pid"):
            value=m[key]
            if value!="unknown" and not re.fullmatch("[0-9A-Fa-f]{4}",value):
                raise ValueError("identity format")
            if value!=(field("identity"+key.upper()) or "unknown"):
                raise ValueError("identity mismatch")
        if len(re.findall(r"(?:^| )algorithmInput=",raw))!=1:
            raise ValueError("missing or duplicate ADC")
        match=re.search(r" algorithmInput=\[([^\]]+)\]",raw)
        if not match: raise ValueError("missing ADC")
        adc=[int(x) for x in match.group(1).split(",")]
        if not isinstance(m["adc"], list) or any(type(x) is not int for x in m["adc"]) or len(adc)!=5 or any(not 0<=x<=0xffffffff for x in adc) or adc!=m["adc"]:
            raise ValueError("ADC mismatch")
        if m["adcOrder"]!=["body","leftArm","leftLeg","rightArm","rightLeg"]:
            raise ValueError("ADC order")
        raw_adc = check_raw_adc(raw, adc, m["cid"])
        if m["frequencyHz"] is not None or m["physicalQuantity"]!="UNVERIFIED" or m["pathVerified"] is not False:
            raise ValueError("unsupported physical claims")
        relation=m["referenceRelation"]
        if relation not in ("REPEAT_MEASUREMENT","SAME_SESSION_USER_CONFIRMED","UNKNOWN"):
            raise ValueError("reference relation")
        report=m["referenceFile"]
        attachments=set(names)-{"measurement.json","raw-session.txt"}
        if attachments!=({report} if report else set()) or (relation=="SAME_SESSION_USER_CONFIRMED" and not report):
            raise ValueError("reference attachment mismatch")
        if report:
            with z.open(report) as attachment:
                header = attachment.read(16)
            # Signature screening only; not a full parser or evidence of pairing.
            if report == "report.pdf":
                valid = re.match(rb"%PDF-[12]\.[0-9](?:\r|\n)", header) is not None
            else:
                valid = (header.startswith(b"\x89PNG\r\n\x1a\n")
                         or header.startswith(b"\xff\xd8\xff")
                         or (header.startswith(b"RIFF") and header[8:12] == b"WEBP")
                         or header.startswith((b"GIF87a", b"GIF89a")))
            if not valid:
                raise ValueError("unsupported report signature")
        result = {"structure":"PASS","relation":relation,"physicalCalibration":"UNVERIFIED","vendorEquivalence":"UNVERIFIED", "rawAdcCoverage":raw_adc}
        return (result, m) if include_measurement else result

if __name__=="__main__":
    try:
        print(json.dumps(validate(sys.argv[1])))
    except (ValueError, KeyError, TypeError, OSError, zipfile.BadZipFile):
        sys.exit("Invalid research archive; no measurement values printed.")
