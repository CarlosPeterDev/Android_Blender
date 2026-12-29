# Phase A: research report (2026-12-29)

Nothing below was built or run. Claims come from reading source on GitHub and
from project web pages.

## 1. Summary
- The port already exists. Blender has an official `android` branch, and
  community forks publish installable APKs. Do not port from scratch.
- Full desktop parity is not available today. The biggest gaps found are GPU
  rendering in Cycles, platform-specific extensions and device coverage.
- This project's useful work: a reproducible CI build, verified parity testing,
  extension compatibility and MCP setup.

## 2. Existing work
| Source | What it is | Notes |
|---|---|---|
| github.com/blender/blender, branch `android` (2ca6aa7, 2026-11-30) | Official work in progress, PR #164188 | SDL window backend, Gradle project in `release/android`, minSdk 29, targetSdk 36, release APK still debug-signed and debuggable |
| github.com/simfeo/blender, tag `v5.3.0-android.20261130` (ee5957e) | Community port: official branch plus Blender 5.3.0 and device fixes | Publishes APKs; arm64, Android 12+, Vulkan |
| github.com/Wanderson-Magalhaes/blender_for_android (741f7f7) | Fork enabling more features, tuned for Galaxy S24 Ultra | Work in progress; has on-device render regression tests worth reusing |
| github.com/YEMENI-modder/kronos3D | Fork with two GitHub Actions workflows (native, APK) | Useful CI reference; workflow success not checked |

Official plan (code.blender.org, "Blender on Tablet: Path to Release",
2026-11-18): high-end tablets first, keyboard and mouse needed at first, touch
and compact UI later. Seen through search results only.

## 3. Proposed architecture
- **Base:** import the simfeo tag (stable 5.3.0, known to produce APKs). Track
  `blender/blender` `android` as `upstream` and merge it regularly. Keep our
  changes small and offer them upstream.
  - Alternative: official branch directly. Cleaner, but it is a moving
    development branch and lacks the community device fixes.
- **Dependencies:** Blender's prebuilt `lib/android_arm64` (Git LFS on
  projects.blender.org), cached in CI. Pin its commit.
- **Toolchain:** NDK r30 (required by the prebuilt libraries according to the
  fork's BUILDING.md), arm64-v8a, Vulkan only. There is no OpenGL fallback.
- **Build:** host code generators on the runner, then cross-compile
  `libblender.so`, then package.
- **Identity:** use our own application ID and name, not `org.blender.blender`
  with Blender branding.
- **Storage:** app-private home plus shared-storage access; SAF is preferable
  for Play distribution.
- **Signing:** debug key for development builds; release keystore from Actions
  Secrets, verified with `apksigner verify`.
- **Releases:** APK plus SHA-256, clearly marked development or stable. AAB
  later: Play has size limits that need checking first.

## 4. Extensions
- The official branch already handles a key restriction: Android cannot spawn
  the bundled Python, so extension commands run in a thread
  (`bl_extension_utils.py`). Downloads do the same (`downloader.py`).
- Inference, not tested: the platform string will resolve to `android-arm64`.
  Extensions that declare only Windows, macOS or Linux, or ship native wheels
  for those, will not install or load. Each needs Android wheels.
- Add-ons that launch external programs or use `multiprocessing` need changes.
- Google Play forbids downloading native code from outside Play. Extensions with
  native wheels are therefore a risk for a Play build; sideloaded builds are not
  subject to that policy. Python-only add-ons must still obey Play policies.

## 5. Official Blender Lab MCP
- Two parts: an add-on inside Blender listening on TCP (default
  `localhost:9876`, per secondary sources) and a separate `blender-mcp` server
  that the MCP client starts over stdio.
- The PyPI package named `blender-mcp` is a different, community project. Install
  the official one from projects.blender.org/lab/blender_mcp.
- Options, to be tested in this order:
  1. MCP server and client in Termux on the same device, connecting to the
     add-on over loopback. No Blender changes expected.
  2. Server on a PC, reaching the device with `adb forward tcp:9876 tcp:9876`.
  3. Server packaged with the app. Most work; only if 1 and 2 fall short.
- Do not expose the port on the network: the add-on executes Python and one
  third-party write-up reports it has no authentication.
- Open: official dependency list (the Python MCP SDK needs native
  `pydantic-core`; check it installs on Android), and the add-on source itself.

## 6. Risks and blockers
| Risk | Detail |
|---|---|
| Cycles is CPU only | The fork's feature files turn off CUDA, OptiX, HIP and oneAPI; none targets mobile GPUs |
| Other disabled features | OSL, Hydra, XR, NDOF; the fork's common config also lists KTX, Jolt, OpenTimelineIO as off in some configurations |
| GPU drivers | Mali and older Adreno need workarounds; known Grease Pencil bug on some Mali |
| Memory | Android can kill the app; the fork caps textures and shadow memory on low-RAM devices, which differs from desktop |
| Stale docs in the fork | `build_files/android/BUILDING.md` describes a native GHOST backend, release notes say SDL. Both code paths are in the tree. Confirm which one is built |
| CI limits | Very large native build; 6 h per GitHub-hosted job. Needs ccache and dependency caching |
| Licensing | GPL: publish matching source with every APK and track dependency licenses |

## 7. Plan
1. **Baseline build:** import the base, add a workflow that builds a signed
   development APK. Done when it installs and opens on a real device.
2. **Confirm the config:** record the CMake feature flags actually built.
3. **Smoke tests:** headless tests in CI where possible; device checklist for
   open/save, modeling, EEVEE, Cycles, Python, crash recovery.
4. **Extensions:** install, enable, update, remove; test a sample list.
5. **MCP:** option 1, with real scene operations.
6. **Parity gaps:** work through the matrix; upstream the fixes.
7. **Release:** release keystore, checksums, notes, AAB decision.

## 8. Not checked
- No build, no APK install, no device test.
- projects.blender.org was not reachable from the research shell, and several
  blender.org pages refuse automated reading. The MCP source and tracking issue
  #164191 were not read.
- Feature flags of the official branch.

## Sources
- https://github.com/blender/blender/tree/android
- https://github.com/simfeo/blender
- https://github.com/Wanderson-Magalhaes/blender_for_android
- https://github.com/YEMENI-modder/kronos3D
- https://blenderandroid.github.io/
- https://code.blender.org/2026/11/tablet-path-to-release/
- https://projects.blender.org/lab/blender_mcp
- https://support.google.com/googleplay/android-developer/answer/9888379
