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
