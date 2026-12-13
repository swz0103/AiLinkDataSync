# Local SDK evidence and integration gate (2026-12-13)

Pinned upstream: https://github.com/elinkthings/AiLinkSecretFlutter/tree/959d19d1604025b66abff6927004a9ab185df66f

- Repository metadata declares MIT; the bundled Holtek header explicitly retains Holtek copyright and all rights reserved. Do not infer redistribution rights for the native binary from repository metadata. No vendor binary is included here.
- ios/Classes/Algorithm/AlgorithmSDK.m dispatches algorithm 1 to a single-ADC local regression and algorithm 2 to Holtek. The wrapper repeats the same ADC into all five impedance inputs; this is not evidence of genuine segment-specific eight-electrode computation.
- ios/Classes/Algorithm/algori/HTBodyfat_SDK.h version 3.06 documents native sex code 0 female, 1 male, and five independent whole-body/limb impedance inputs. This is iOS interface evidence, not proof of Android binary or device algorithm equivalence.
- The eight-electrode HTTP SDK remains a distinct route. No private inputs may be sent to it.
- Next acceptance gate: authorized native library, synthetic independent output vectors, then same-session local comparison against AiLink. No Health Connect writes from candidates.
