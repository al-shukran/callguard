# Cut a release

Pushing a tag that starts with `v` builds a signed APK and publishes it as a GitHub Release. You need write access to the repository, a release keystore, and the four signing secrets already stored in the `release` environment.

The release workflow builds and publishes; it does not run the tests. Merge to `master` and let CI pass on the commit you tag first, since CI is what runs `ktlintCheck`, `detekt`, `lint`, `testDebugUnitTest`, and `assembleDebug`. The instrumented tests run on the push to `master`, from `instrumented.yml`.

## 1. Bump the version

Edit `app/build.gradle.kts` and raise `versionCode`, then set `versionName` to the version you are tagging, without the `v`. Both live in `defaultConfig`. The release job stops when the tag is not `v` followed by `versionName`.

In `CHANGELOG.md`, move the `## [Unreleased]` entries under a new `## [<versionName>] - <date>` heading. That section becomes the release notes, and the release job stops when it has no `- ` entry.

## 2. Create the release keystore, once

```bash
keytool -genkeypair -v \
  -keystore callguard-release.jks \
  -alias callguard \
  -keyalg RSA -keysize 2048 -validity 10000
```

Keep the alias you type here; it becomes `CALLGUARD_KEY_ALIAS`. `keytool` prompts for the store password and the key password, and then for your name and organization.

## 3. Turn the keystore into a base64 blob

```bash
base64 -i callguard-release.jks > keystore.b64
```

On macOS this writes a single unwrapped line, which is what the workflow expects to decode with `base64 -d`. GNU base64 wraps at 76 columns by default, so use `base64 -w0 callguard-release.jks > keystore.b64` on Linux.

`.gitignore` covers `*.jks` and `*.keystore`, and it does not cover `keystore.b64`. Delete the blob after step 4.

## 4. Store the four secrets

Create the `release` environment under **Settings**, **Environments**. Give it required reviewers, and limit its deployment tags to `v*`. Add these as environment secrets, not repository secrets:

| Secret | Value |
|---|---|
| `CALLGUARD_KEYSTORE_BASE64` | The contents of `keystore.b64`. |
| `CALLGUARD_KEYSTORE_PASSWORD` | The store password you gave `keytool`. |
| `CALLGUARD_KEY_ALIAS` | The alias, `callguard` in the example above. |
| `CALLGUARD_KEY_PASSWORD` | The key password. |

With the GitHub CLI, the blob never touches your clipboard:

```bash
gh secret set CALLGUARD_KEYSTORE_BASE64 --env release < keystore.b64
rm keystore.b64
```

## 5. Tag and push

```bash
git tag -a v0.1.0 -m "CallGuard 0.1.0"
git push origin v0.1.0
```

`git push` does not push tags, so name the tag explicitly.

## What the workflow does

`.github/workflows/release.yml` runs on a pushed tag matching `v*`, with write access to the repository contents, in the `release` environment. A `Release checks` job runs first, before the environment asks a reviewer. It stops unless `master` already contains the tagged commit, unless `.github/scripts/release-ci-check.sh` finds a green `push` run of `ci.yml` on `master` for that commit, unless the tag matches `versionName`, and unless `.github/scripts/release-notes.sh` finds entries for the version in `CHANGELOG.md`. This catches a tag placed on the wrong commit or on a commit that CI did not pass. These checks are not a security boundary, because GitHub runs the workflow file of the tagged commit. The protected `release` environment is the boundary: required reviewers approve each release before the job can read the environment secrets.

It stops before building if any of the four signing secrets is empty, so a repository without signing secrets cannot publish an unsigned APK as a release. The release job does not read or write the Gradle cache, because another ref could have written it. It then decodes the blob into a temporary keystore, runs `./gradlew assembleRelease` with the four values as environment variables, and deletes the temporary keystore whether the build passed or not.

Before it publishes, `.github/scripts/release-cert-check.sh` runs `apksigner verify --print-certs` on the new APK and on the APK of the latest published release. The job stops unless both verify and carry the same signer certificates, because a phone refuses an update signed with another key. It then writes `SHA256SUMS` and uploads `app-release.apk` and `SHA256SUMS` to a published GitHub Release. The release notes are the `CHANGELOG.md` section of the version.

CI runs `.github/scripts/release-workflow-check.sh` on every push. It fails when `release.yml` loses one of these gates: a job that reads a secret outside the `release` environment, the checks job, the tag checks, the `CHANGELOG.md` notes, or the disabled Gradle cache.

`app/build.gradle.kts` leaves the release APK unsigned when `CALLGUARD_KEYSTORE` is unset, so a laptop `assembleRelease` still works and writes `app-release-unsigned.apk`. A release build is never signed with the debug key.

## If you lose the keystore

Every update to an installed app has to carry the same signing key, so losing the keystore ends your ability to ship updates to the existing install base. Play App Signing is the exception: when it is enabled, Google holds the app signing key and you can upload a new upload key instead. Back up the `.jks` file and both passwords somewhere you can reach without the laptop.

## Troubleshooting

- **The job fails at "Check signing secrets"**: one of the four `CALLGUARD_*` secrets is missing or empty. Secrets do not travel with a fork, so add all four to the `release` environment of the repository you are tagging.
- **The job fails at "Check the tag is on master"**: the tag points at a commit that `master` does not contain. Merge the release PR first, then tag the merge commit on `master`.
- **The job fails at "Check CI passed on the tagged commit"**: CI has no green push run on `master` for the tagged commit. A later push to `master` cancels the CI run of an earlier commit, so tag the commit whose CI passed. Once CI is green on it, re-run the failed jobs.
- **The job fails at "Check the tag matches versionName"**: the tag and `versionName` differ. Fix `versionName` in a PR, or delete the tag and tag the right version.
- **The job fails at "Check CHANGELOG.md has notes for the tag"**: `CHANGELOG.md` has no `## [<version>]` heading with `- ` entries for the tag. Add the section in a PR, then tag the merge commit.
- **The job fails at "Check the signing certificate against the previous release"**: the secrets hold another keystore than the one that signed the latest release. Store the original keystore in the `release` environment.
- **Pushing the tag starts nothing**: the tag has to begin with `v`. A tag named `0.1.0` triggers no workflow; `v0.1.0` does.
- **Gradle reports a keystore error during signing**: the alias or a password does not match the keystore. Check `CALLGUARD_KEY_ALIAS` first, then both passwords.

## Related

- [Build CallGuard and run it on a device](../tutorials/get-started.md)
