# Android release reproducibility

The build workflow assembles and tests the release, then runs a clean second build with the Gradle build cache disabled and tasks forced to run again. Compare these files from the same commit and runner. A different version or source revision should normally change the hash.

- Check the commit and SHA-256 in `build-provenance.txt` against the extracted APK.
- Require identical SHA-256 values and a final `MATCH` in `reproducibility.txt`. The two APKs are also compared byte for byte.
- Require an empty `apk-diff.txt` and inspect the ZIP order and signing block hashes in `apk-metadata-diff.txt`.
- Check successful v2 signature verification, a single signer, and certificate SHA-256 `8280d01969ce8128fdb5940eea83010ec69385e9fdb6dc6ecfdeed07974106c9`.
- Check the expected application ID, release version, icon and non-debuggable manifest, no INTERNET permission, and zero failures, errors or skipped tests in all release XML reports.

## Evidence

RC2 run 46067353553 showed identical decompressed entries but different signing blocks. The build now sets `dependenciesInfo.includeInApk = false` without changing the signing key. RC5 run 49659994914 and RC6 run 51547134466 each produced identical release APKs across both builds. RC6 APK SHA-256 was `c5e3b8c345f9b181ca431f2806ffec07e024adc84d697cf5fc9810ac38495015`.

The comparison checks repeatability on one runner. The Java patch version and runner image can change. Independent builds on other machines are not covered.
