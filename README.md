# W Notes (com.Wannoous.wnotes)

Build repo for the W Notes app (tasks + notes + notification log).

- Package: com.Wannoous.wnotes
- Version: 1.0 (versionCode 1)
- Signing: app/wnotes.jks (alias `wnnotes`, store/key password `android`). Fixed key, reused for every future build so updates install over the old copy.
  SHA-256: B3:C3:77:7A:4E:35:83:CA:8D:4B:82:85:B9:31:D3:E7:02:0C:90:F7:F2:B5:63:1A:92:3C:85:BA:2E:2A:26:3E
- CI: .github/workflows/build.yml builds `:app:assembleRelease` and pushes the APK to the `out` branch.
