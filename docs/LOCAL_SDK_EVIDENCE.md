# Local SDK evidence and integration gate (2026-12-13)

Pinned upstream: https://github.com/elinkthings/AiLinkSecretFlutter/tree/959d19d1604025b66abff6927004a9ab185df66f

- Repository metadata declares MIT; the bundled Holtek header explicitly retains Holtek copyright and all rights reserved. Do not infer redistribution rights for the native binary from repository metadata. No vendor binary is included here.
- ios/Classes/Algorithm/AlgorithmSDK.m dispatches algorithm 1 to a single-ADC local regression and algorithm 2 to Holtek. The wrapper repeats the same ADC into all five impedance inputs; this is not evidence of genuine segment-specific eight-electrode computation.
- ios/Classes/Algorithm/algori/HTBodyfat_SDK.h version 3.06 documents native sex code 0 female, 1 male, and five independent whole-body/limb impedance inputs. This is iOS interface evidence, not proof of Android binary or device algorithm equivalence.
- The eight-electrode HTTP SDK remains a distinct route. No private inputs may be sent to it.
- Next acceptance gate: authorized native library, synthetic independent output vectors, then same-session local comparison against AiLink. No Health Connect writes from candidates.

## AiLink 2.11.02 APK static call-path findings (2026-12-13)

User-supplied APK examined locally; SHA-256 `89f8ec9e9ec5842e43b5c6443ad24e1036781da2f94d185fd85c2c4717d0377e`. No APK, vendor binary, personal measurement, or extracted credentials committed.

DEX code-unit offsets (instruction-boundary traversal):
- `classes.dex`, `AlgorithmsUnit.getAlgorithmsData`: both branches invoke `getCalculateBodyfatData` (0x55, 0xac).
- `getCalculateBodyfatData`: 0x2b reads left body ADC; 0x2f const/4 -1; 0x30 compares; 0x32 reads right body if left is -1; 0x40 sets encoded body input. 0x7d calls EightHttpUtils.getOneEightBodyData. Preserve -1 as missing, not a valid input. Reject missing limbs locally as a conservative completeness gate.
- `AlgorithmsUnit$3.onSuccess`: checks response and 50 kHz ADC validity; `getEightOneDataBodyFatBean` maps response composition and decoded impedance fields. Failure callbacks report errors; one preserves existing scale-provided fields, not a Holtek recalculation.
- `OfflineRecordViewModel.uploadSingleAppData`: reads stored AppAlgorithmOffLineRecord impedance data at 0x173 and calls requestOneEightBodyData at 0x1b6; requestOneEightBodyData invokes EightHttpUtils at 0x19. Offline record handling is not proof of offline computation.
- No direct Holtek getBodyfatWithBasicInfo call found in the scanned aicare.net.eightscale namespace. Static scan does not rule out indirect dispatch, other versions, or other device paths.
- APK arm64 libBodyfat_SDK.so SHA-256 `5bcc8f0f3e2d2c56e710cb744f42d9455020ec100ac9f2d0a6162bab259c5561`; presence alone does not establish eight-electrode equivalence. Candidate output must remain diagnostic only.

Protocol fixture tests are not validation of the body-composition algorithm. No server request is made.

## Native ELF fingerprint comparison (2026-12-13)

The user-provided AiLink 2.11.02 ARM64 libBodyfat_SDK.so is 52,880 bytes, SHA-256 5bcc8f0f3e2d2c56e710cb744f42d9455020ec100ac9f2d0a6162bab259c5561. Public SDK pinned at 4b0e1825576b5e51328a7a8e34460310d500d595 is 235,280 bytes, SHA-256 61ac5f894bf72758eda97aca530f2c197b739131379658bd6b27457320c41438. The latter contains additional debug and symbol sections. Independently computed SHA-256 values match for .text (20000 bytes), .rodata (1120), .data (2024), .dynsym (5736), .dynstr (10490), .rela.dyn (2472), .got (872). This establishes byte identity for these sections only, not whole-file identity, runtime execution equivalence, or equivalence to the eight-electrode HTTP algorithm. The public SDK bytes were fetched through GitHub in base64 and their full hash matches the existing research CI log. APK bytes were inspected locally. No native binary or private measurement committed. tests/verify_holtek_elf.py enforces the seven observed APK fingerprints against the pinned public binary in research CI. No native execution or Health Connect integration is authorized by this check.

## Native regression execution

Research run 49089110506 at ecb4091164d339685a081758ae67ce721854da94 executed the fingerprinted ARM64 regression on 1600 synthetic profiles using Unicorn 2.1.4. Java differential result: 1600 cases, 0 mismatches, max delta 0.0. All five workflows passed. This is native implementation equivalence for tested profiles only, not physiological validation or evidence that AiLink HTTP uses Holtek.

Next gate executes _Z21peopleImpedanceCheck1ihi at 0x57f0, resolving the error flag GOT slot 0x1bd08 to _errorType1 at 0x1c808 (confirmed from native relocation logs). 65550 synthetic cases compare actual native integer output and accumulated error mask against Java. Includes 65536 high/middle byte pairs, sentinel and signed truncation cases, and raw-mode boundaries. This is a sampled differential test, not exhaustive 24-bit native execution. Results pending CI. No private inputs, network algorithm requests, or vendor binaries committed.

## Native decoder and JNI input validation

Research run 49089510906 at 606c6445dbaacaa153f74b1a358f10593fb9d6c7 passed all 65550 native impedance comparisons (zero mismatches) and 1600 regression comparisons (zero mismatches, max delta 0.0). All five CI workflows passed.

The native all-body JNI input order is body, left leg, right leg, left arm, right arm, whereas the AiLink SDK single-frequency order is body, left arm, left leg, right arm, right leg. Relocation logs confirm distinct impedance global addresses. New research-only Java mask mapping follows anatomical identity rather than array index. Native checkbody and getbodyfat are executed together for 1372 profile boundary combinations plus 128 five-path mask/mode/profile combinations. All five decoded outputs, profile mask and combined mask compared independently. Nonfinite profiles remain rejected by Java as an additional local safeguard, excluded from this finite-input oracle. Results pending CI. This does not establish AiLink server equivalence or authorize production Health Connect writes.

## Native segment reference oracle

Research run 49089863643 at de3f76a4c443aab4baa4c83346a88b1d62afbc2b passed 1500 native JNI input comparisons, zero mismatches; regression and impedance checks also passed (68650 total). All five CI workflows passed.

The native all-body calcu_bodys function spans 0x5868 through 0x5d54. Static instruction tracing and ELF relocation resolution identify eight read-only inputs (height, weight, body fat mass, and five impedances), and 20 double-valued segment output globals (fat and muscle, percentage and mass, trunk and four limbs). The new isolated Unicorn oracle seeds these inputs, initializes every output to NaN to detect missing writes, restricts instruction execution to this function, and exports 1944 synthetic input profiles with native reference values. Body fat mass is an independent synthetic input; this is not full end-to-end execution. No claimed Java segment equivalence yet. CI result pending. No private data or vendor binary committed.

## All-body metric reconstruction

Research run 49091182977 at 3cdea1d400fadb12328e8ca23c1878184e5bc86c successfully generated 1944 profiles with 20 native segment outputs each (38880 reference values); no Java segment equivalence claimed. All five workflows passed. Original APK ARM64 code and .rodata were inspected locally using llvm-objdump and readelf for the ten all-body numeric metrics. New research-only Java class reconstructs fat percent/mass, free mass, bone, muscle mass/percent, water, protein, BMI, and integer BMR. The oracle executes actual JNI numeric routines in dependency order, including native_bodyfat_percentage (not only the helper), checks return values against written globals, restricts control flow to each routine, and compares 3840 finite synthetic profiles / 38400 metrics. CI pending. No UI formatting, private measurement, real-world physiological validation, server equivalence or production Health Connect integration implied.

## Local original-report comparison

Research run 49091599822 at ab3bc15eaefba26511b3ca4c219920a35b6adaee passed 38400 all-body metric comparisons, zero mismatches, maximum delta 0.0. This verifies the tested Holtek implementation only.

A local review of a user-provided original AiLink report compared candidate composition using the report's own whole-body impedance and profile, bypassing ADC decoding. Several displayed composition metrics differed. Do not treat Holtek as the AiLink server algorithm. The available BLE log and report cannot be independently established as the exact same measurement; any ADC comparison is exploratory until confirmed. No report values, personal inputs, or raw ADCs are committed.

Run `bash tests/compare-ailink-report.sh < /path/outside/repository/private-report.properties` locally. Input keys: heightCm, weightKg, age, nativeSex (0 female, 1 male), reportZ.body, reportZ.leftArm, reportZ.leftLeg, reportZ.rightArm, reportZ.rightLeg; at least one of report.fatPercent, report.fatKg, report.leanKg, report.boneKg, report.muscleKg, report.musclePercent, report.waterPercent, report.proteinPercent, report.bmi, report.bmr. Optional adc is five decimal integers in SDK order, and sameSessionConfirmed defaults to false. Reference metrics are report-displayed values (one decimal except integer BMR); compare candidate rounded HALF_UP and show unrounded delta. A mismatch exits 1. Never place private report inputs in repository or CI. Even all displayed matches do not establish server equivalence. CI uses arbitrary nonpersonal comparator fixtures only.

## Vendor-specific algorithm identity (first-priority research)

Official AiLink APP-algorithm eight-electrode protocol: https://elinkthings.com/cn/help-detail-179.html ; sections 5.1.15 and 6.1.3. The algorithm ID is customer-specific (1–255), not a globally unique algorithm identifier. CID identifies the device category; VID is assigned by ElinkThings and PID by the vendor. Unset or zero IDs do not identify a vendor. The SDK HTTP request includes VID. Do not equate packet algorithm 1 with Holtek or Jinghuawei algorithm 1. Capture the full CID/VID/PID/algorithm tuple before attempting to identify the applicable implementation. Prior reports suggest Holtek mismatch, but one report cannot establish the exact server model. Current candidate remains research-only.

New foreground diagnostic sends only the documented A6 read command 0x1E after verified handshake and outstanding handshake writes have completed, parses the reply with checksum/length validation, records known identity fields with completed measurements. Unknown flags/zero fields remain unknown; no device configuration writes or server calls. If the reply is unavailable before measurement completion, the record explicitly states unknown. Background capture unchanged in this round; actual hardware identity still requires validation. Synthetic protocol tests exercise field order, flags, checksum and unknown values. No MAC, private measurement, credentials or device ID from user logs are committed. Vendor SDK contact information: https://www.elinkthings.com/cn/help-detail-152.html (service@inet-tek.com). No request sent.

## Paired impedance benchmark exit status audit

At 3c87d1565d22150a225f39d8a92962846593fafb all five triggered workflows passed. Audit found that ScaleImpedanceBenchmark previously returned success for sufficient coverage even if every decoded impedance differed substantially from reference. Require both coverage and every path within the existing exploratory 2-ohm diagnostic band for exit zero; print separate statuses. This is a conservative engineering screening rule, not a calibrated acceptance tolerance or evidence of AiLink HTTP equivalence. Added synthetic regression with 100-ohm body discrepancy. No change to BLE, SDK licensing restrictions, or production health writes. New CI pending.

## Offline capture-to-report bridge

All six workflows at d7d932c passed. Run `python3 tests/research/compare_capture.py /outside/capture.zip /outside/reference.json` locally. Reference JSON requires recordId, heightCm, weightKg, age, nativeSex (Holtek convention), impedance object with body,leftArm,leftLeg,rightArm,rightLeg, and metrics object using the comparator metric names above. Transcribe from the attached report; no OCR or automatic authenticity verification. Only user-confirmed same-session captures enable ADC comparison; repeats use report impedance alone. A provisional 0.05 kg weight consistency guard rejects conflicting same-session labels. Output contains private numeric comparisons: never run on private inputs in CI or share logs automatically. Display agreement is not physical calibration or HTTP equivalence. No SDK binary integration or new license evidence; existing pinned upstream findings remain the gate.

## End-to-end local bridge regression

All six workflows at c38216c passed. New synthetic test invokes the actual Python CLI, archive validator, shell compiler and Java comparator, checking a matching BMI, deliberate mismatch and wrong record ID. Repeat sessions must not invoke ADC comparison. BMI is a simple arithmetic control, not evidence of BIA or HTTP equivalence. CI explicitly provisions Java 17. Existing pinned SDK license and HTTP distinction reviewed; no new license grant or native evidence obtained. No private inputs or binary integration. New CI pending.
