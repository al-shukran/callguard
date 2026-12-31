# How to audit CallGuard's defenses

This playbook shows which protections CallGuard has at one commit, which it does not have, and which nobody checked. It only reads. You need a clone of the repository, JDK 21, the Android SDK, [yq](https://github.com/mikefarah/yq) and the GitHub CLI (`gh`), signed in. REL-07 and REL-14 to REL-20 need admin access to the repository.

## Rules

| Rule | Detail |
|---|---|
| Read only | Change no code, setting, release or issue. |
| No attacks | Attack no app, phone, number or service. Every check is a build, a test, a search or a read. |
| No device | No check needs a phone or an emulator. |
| No secrets | Never print or copy a key, a password or a token. |
| Results | Record each check as `pass`, `fail` or `not checked`. Give a reason for `not checked`. |
| Critical paths | A path fails when one of its checks fails. It passes only when all of them pass. |
| Private reports | If a fail can be a security problem, report it in private: open the **Security** tab and select **Report a vulnerability**. Keep it out of issues, pull requests and commits. |

## Prepare the commit

Run all commands from the repository root. Check out the commit that you audit:

```bash
git fetch --tags origin
export COMMIT="$(git rev-parse origin/master)"
git switch --detach "$COMMIT"
git status --porcelain
```

The last command must print nothing. CI skips its code jobs on a push that changes only Markdown, `docs/`, `store/`, the license or issue templates, so REL-01 cannot pass on such a commit. To audit another commit, set `COMMIT` to its SHA and check it out.

Then set the paths that the checks use, and build:

```bash
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
MANIFEST=app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml
RESULTS=app/build/test-results/testDebugUnitTest
./gradlew --no-build-cache clean testDebugUnitTest lint assembleRelease
```

`clean` and `--no-build-cache` make each task run again on this commit. A check that reads build output passes only after this build succeeds.

Define `t`. It prints the result line of each unit test class that you name:

```bash
t() {
  for class in "$@"; do
    grep -ho '<testsuite name="[^"]*" tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' \
      "$RESULTS/TEST-com.callguard.$class.xml"
  done
}
```

The **test rule**: each class prints one line with `tests` above 0 and `skipped="0" failures="0" errors="0"`. A missing line or another value is a fail. Note that `git grep` prints nothing and exits 1 when nothing matches.

## 1. Exported entry points

Other apps can reach only what the manifest exports. EXP-01 reads the merged release manifest, so it also shows what libraries add.

```bash
# EXP-01
awk -v RS='<' '/^(activity|activity-alias|service|receiver|provider)[[:space:]]/ && /android:exported="true"/ {
  name = $0; sub(/.*android:name="/, "", name); sub(/".*/, "", name)
  permission = "none"
  if (/android:permission="/) {
    permission = $0; sub(/.*android:permission="/, "", permission); sub(/".*/, "", permission); sub(/.*\./, "", permission)
  }
  print name, permission }' "$MANIFEST"
# EXP-02
t messaging.SmsReceiverTest messaging.MessageActionReceiverTest call.DialActivityCallTest \
  MainActivityRequestTest MainActivityDeepLinkTest ui.screens.KeypadScreenTest
# EXP-03
git grep -n -e 'PendingIntent\.get' -e FLAG_IMMUTABLE -e MUTABLE_FLAG -- app/src/main/java
git grep -n -A6 'fun intent(' -- app/src/main/java/com/callguard/messaging/MessageActionReceiver.kt
# EXP-04
git grep -n -e 'placeCall(' -e 'placeOrDial(' -e 'SmsProvider\.send(' -e sendTextMessage -e sendMultipartTextMessage -- app/src/main/java
# EXP-05
git grep -n -e getUriForFile -e grantUriPermission -e FLAG_GRANT -- app/src/main/java
```

EXP-01 passes when its output is these lines, in any order:

| Exported component | Permission that the caller needs |
|---|---|
| `com.callguard.MainActivity` | none (launcher and links) |
| `com.callguard.call.DialActivity` | none (the dialer role) |
| `com.callguard.call.CallAlias` | `CALL_PHONE` |
| `com.callguard.messaging.HeadlessSmsSendService` | `SEND_RESPOND_VIA_MESSAGE` |
| `com.callguard.bridge.AppBridgeListener` | `BIND_NOTIFICATION_LISTENER_SERVICE` |
| `com.callguard.screening.CallGuardScreeningService` | `BIND_SCREENING_SERVICE` |
| `com.callguard.call.CallGuardInCallService` | `BIND_INCALL_SERVICE` |
| `com.callguard.messaging.SmsDeliverReceiver` | `BROADCAST_SMS` |
| `com.callguard.messaging.SmsReceiver` | `BROADCAST_SMS` |
| `com.callguard.messaging.MmsReceiver` | `BROADCAST_WAP_PUSH` |
| `androidx.profileinstaller.ProfileInstallReceiver` | `DUMP` |

| Check | Pass when | Fail when |
|---|---|---|
| EXP-01 | The output matches the table above | A component is not in the table, or needs another permission |
| EXP-02 | The test rule holds. Receivers need a permission and ignore other actions. A `CALL` to the class name only fills the number. Another app cannot open the incoming call screen. A dial link shows its number on the keypad | The test rule fails |
| EXP-03 | Each `PendingIntent` call has `FLAG_IMMUTABLE`. Only the message reply uses `MUTABLE_FLAG`, and its intent names `MessageActionReceiver` | A second mutable one, or a mutable one with no named class |
| EXP-04 | Each hit is a definition, a line inside `Dialer.placeCall` or `SmsProvider.send`, a tap in `ui/`, `HeadlessSmsSendService`, `MessageActionReceiver`, or `DialActivity` (a tap, or the `CallAlias` entry) | A call or a text starts with no tap and no permission on the caller |
| EXP-05 | No output | Any hit: a file goes to another app, and no check here covers that |

## 2. Screening and filtering decisions

See [why CallGuard answers a call in 2.5 seconds](explanation/screening.md) and [message filtering](explanation/message-filtering.md) for the rules.

```bash
# DEC-01
t screening.EmergencyScreeningTest screening.CallAnswerTest call.CallRulesTest call.DndRingingTest
# DEC-02
t screening.ScreeningPolicyTest screening.ScreeningVerdictsTest screening.RingExceptionsTest \
  screening.CallerIdCardTest screening.CallerIdChannelTest call.RingingPresentationTest
# DEC-03
git grep -n -A14 'fun answerFor' -- app/src/main/java/com/callguard/screening/CallAnswer.kt
# DEC-04
git grep -n -e respondToCall -e 'answer\.offer(' -- app/src/main/java
# DEC-05
git grep -n -A1 -e SCREENING_DEADLINE_MILLIS -e 'catch (t: Throwable)' -- app/src/main/java/com/callguard/screening
# DEC-06
git grep -n -A10 'fun unsureIsEmergency' -- app/src/main/java/com/callguard/screening/EmergencyCalls.kt
# DEC-07
t messaging.MessageFilterPolicyTest messaging.MessageDeliveryTest messaging.ShadeChannelTest \
  messaging.MessageListFilterTest messaging.ConversationModelTest messaging.SmsReceiverTest \
  messaging.SmsAddressTest messaging.MmsReceiverTest prefs.SettingsStoreTest
# DEC-08
git grep -n -A24 'fun handle(' -- app/src/main/java/com/callguard/messaging/MessageHandler.kt
git grep -n -A26 'private fun decide(' -- app/src/main/java/com/callguard/messaging/MessageHandler.kt
# DEC-09
git grep -n -A22 'fun send(' -- app/src/main/java/com/callguard/messaging/SmsProvider.kt
# DEC-10
git grep -n -e 'deleteMessage(' -e 'deleteConversation(' -e 'delete(Telephony' -- app/src/main/java
# DEC-11
git grep -n -A8 'class MmsReceiver' -- app/src/main/java/com/callguard/messaging/MmsReceiver.kt
# DEC-12
git grep -n -i -e 'store\.update' -e 'settingsStore\.block(' -e 'settingsStore\.allow(' -e 'settingsStore\.unlist(' \
  -e 'toggleSenderRing(' -e 'spamPolicy\.mark(' -e 'learnSms(' -- app/src/main/java
```

| Check | Pass when | Fail when |
|---|---|---|
| DEC-01 | The test rule holds. Emergency numbers and callbacks ring under every rule, also in Do Not Disturb | The test rule fails |
| DEC-02 | The test rule holds. It covers the rule order, the lists, the ring exceptions and silenced calls | The test rule fails |
| DEC-03 | The first two branches allow an outgoing call and an emergency call | A branch that blocks or silences comes before them |
| DEC-04 | `respondToCall` has one hit. Each `answer.offer` passes `answerWith(...)` or `ScreeningDecision.ALLOW` | There is another way to answer a call |
| DEC-05 | Each incoming call gets a deadline of 2500 ms, and a thrown error answers `ALLOW` | A slow or failed screening can block a call that is not on the block list |
| DEC-06 | A failed or empty emergency lookup counts as an emergency. The one exception is a phone that cannot call | Such a lookup counts as a normal call |
| DEC-07 | The test rule holds. It covers the filter order, the notices, the lists and the default settings | The test rule fails |
| DEC-08 | As default SMS app, CallGuard writes the text (`insertInbox`) for every outcome, right after `decide` and before the log and the notice. The lookups in `decide` catch their own errors, and PAR-02 passes | A `return`, a `throw` or a lookup with no catch comes before the write |
| DEC-09 | As default SMS app, the text that you send goes to the outbox before the send call | As default SMS app, a text is sent with no stored row |
| DEC-10 | Only a tap in `ui/` deletes a text from the phone | A receiver, a service or a background job deletes one |
| DEC-11 | The receiver stores the picture or group message | It only posts a notice. [The default SMS app guide](how-to/set-as-default-sms-app.md) says what users are told |
| DEC-12 | Apart from the definitions, each hit is in `ui/` | Code in `screening/`, `call/`, `messaging/` or `bridge/` changes a list, a rule or the classifier |

## 3. Spam classifier and parsers

The sender, the text of a message and the text of a notification come from outside.

```bash
# PAR-01
t spam.SpamPolicyTest spam.classify.SmsClassifierTest spam.classify.SenderParserTest spam.classify.OtpCodeTest \
  spam.classify.TextNormalizerTest spam.classify.EllipsisUrlTest spam.classify.TokenModelTest spam.classify.SmsModelFileTest
# PAR-02
t spam.classify.LongTextStackTest core.PhoneNumbersTest messaging.SmsAddressTest bridge.BridgeParserTest
# PAR-03
t ui.MessageLinksTest ui.LinkRowTest ui.LinkedTextTest
# PAR-04
git grep -n -e openUri -e LinkAnnotation -- app/src/main/java
# PAR-05
git grep -n -e WebView -e addJavascriptInterface -e DexClassLoader -e PathClassLoader -e InMemoryDexClassLoader \
  -e 'getRuntime().exec' -e ProcessBuilder -e 'System.loadLibrary' -- app/src/main/java
```

| Check | Pass when | Fail when |
|---|---|---|
| PAR-01 | The test rule holds. It covers message kinds, spam scores, one-time codes and the stored model | The test rule fails |
| PAR-02 | The test rule holds. Long or broken input does not stop a parser | The test rule fails |
| PAR-03 | The test rule holds. A link shows its real host, and text direction marks cannot change it | The test rule fails |
| PAR-04 | Each hit is in `ui/LinkedText.kt`, and a link opens only on a tap | A link opens with no tap |
| PAR-05 | No output | Any hit: text from outside can reach a web page, loaded code or a new process |

DEC-12 shows who can teach the classifier. `SmsClassifierEvalTest` skips without private data, so it is not evidence.

## 4. Caller identity

See [caller identity](explanation/caller-identity.md) and [the app bridge](explanation/app-bridge.md) for the sources of a name and their order.

```bash
# IDN-01
t identity.ResolutionPolicyTest identity.CacheSourceTest bridge.BridgeSignatureTest bridge.AppBridgeLearningTest \
  bridge.NoteProfileNameTest bridge.AppBridgeCallTest bridge.CardSlotTest ManifestQueriesTest \
  data.CallGuardDbUpgradeTest screening.CallAnswerTest screening.CallerIdCardTest
# IDN-02
git grep -n 'cache\.put(' -- app/src/main/java
# IDN-03
git grep -n 'DemoData\.' -- app/src/main/java
# IDN-04
git grep -n -e 'isGenuineBridgeApp(' -e SHELL_PACKAGE -e learnNames -- app/src/main/java/com/callguard/bridge
# IDN-05
git grep -n 'Intents\.Insert\.' -- app/src/main/java
```

| Check | Pass when | Fail when |
|---|---|---|
| IDN-01 | The test rule holds. It covers the source order, the signing certificates, what CallGuard learns, and the source on the card | The test rule fails |
| IDN-02 | Only `AppBridgeListener` and `DemoData` write names. The hit in `ui/Photos.kt` is a photo cache | Another writer saves names |
| IDN-03 | The one call is behind `BuildConfig.DEBUG` | A release build can load demo names |
| IDN-04 | CallGuard learns a name only from an app that is switched on and signed with a listed certificate. The shell package works only in debug builds | Another way makes a notification trusted |
| IDN-05 | Each hit passes a phone number (`Insert.PHONE`) only | A learned name goes into the contact editor. One tap then saves it as a contact name, which outranks other sources |

## 5. Data at rest and export

```bash
# DAT-01
grep -c -E 'android\.permission\.(INTERNET|ACCESS_NETWORK_STATE)' "$MANIFEST"
# DAT-02
grep '<uses-permission' "$MANIFEST" | grep -o 'android\.permission\.[A-Z_0-9]*' | sed 's/.*\.//' |
  while read -r name; do grep -q "\`$name\`" docs/reference/permissions-and-roles.md || echo "not documented: $name"; done
# DAT-03
git grep -n -E 'HttpURLConnection|java\.net\.|openConnection|okhttp|retrofit|Socket\(|DownloadManager' -- app/src/main
# DAT-04
t BackupRulesTest ui.screens.ExportLocationTest ui.screens.SettingsSectionsTest SyntheticNumbersTest
# DAT-05
git grep -n -e CreateDocument -e openOutputStream -e writeBytes -e writeText -e FileOutputStream -e openFileOutput -- app/src/main/java
# DAT-06
git grep -n -e getExternal -e externalCacheDir -e MediaStore -e MODE_WORLD -- app/src/main/java
# DAT-07
git grep -n -E 'Log\.[vdiwe]\(|println\(|printStackTrace' -- app/src/main/java
# DAT-08
git grep -n -e setPrimaryClip -e EXTRA_IS_SENSITIVE -- app/src/main/java
# DAT-09
git grep -n -A2 -e rawQuery -e execSQL -- app/src/main/java
```

| Check | Pass when | Fail when |
|---|---|---|
| DAT-01 | It prints `0` (and exits 1) | It prints another number |
| DAT-02 | No output. Each permission is in [the permissions reference](reference/permissions-and-roles.md) | A permission is not there. A library can add one |
| DAT-03 | No output | Any hit |
| DAT-04 | The test rule holds. No backup or device transfer, no source file that calls external storage, an export label that names texts, no real-looking number in the source | The test rule fails |
| DAT-05 | The hits are the export dialog, its write to the place you picked, and the classifier model in app storage | Another write |
| DAT-06 | No output | Any hit |
| DAT-07 | No line logs a number, a name or a message text | A line does |
| DAT-08 | Two `setPrimaryClip` hits, each after a tap: the one-time code, marked as sensitive, and a message that you copy | Another write, or a code with no mark |
| DAT-09 | In `rawQuery` and `execSQL`, values go in `?` arguments. The only variable in their SQL text is the constant origin prefix | Text from outside is joined into SQL |

## 6. CI, release and signing

The release workflow comes from the tagged commit. The reviewer of the `release` environment is the gate that a commit cannot change. See [how to cut a release](how-to/cut-a-release.md).

```bash
# REL-01
gh run view "$(gh run list --commit "$COMMIT" --workflow ci.yml --event push --json databaseId --jq '.[0].databaseId')" \
  --json jobs --jq '.jobs[] | "\(.name): \(.conclusion)"'
# REL-02
for script in .github/scripts/*-test.sh; do bash "$script" > /dev/null 2>&1 || echo "FAIL $script"; done
bash .github/scripts/pin-check.sh && bash .github/scripts/release-workflow-check.sh
# REL-03
git grep -n -e 'if: always()' -e 'rm -f' -e release-cert-check.sh -e sha256sum -e softprops/action-gh-release -- .github/workflows/release.yml
# REL-04
git ls-files | grep -i -E '\.(jks|keystore|p12|pfx|pem|key)$'
git grep -n -E 'storePassword|keyPassword' -- '*.kts' '*.properties'
# REL-05
git grep -n -E ': write$|write-all|pull_request_target:' -- .github/workflows
# REL-06
gh run list --commit "$COMMIT" --workflow codeql.yml --json conclusion --jq '.[].conclusion'
gh api "repos/{owner}/{repo}/code-scanning/analyses?ref=refs/heads/master&per_page=100" \
  --jq '.[] | select(.commit_sha == env.COMMIT) | "\(.category) error=\(.error)"'
# REL-07
for kind in code-scanning dependabot secret-scanning; do
  echo "$kind $(gh api "repos/{owner}/{repo}/$kind/alerts?state=open&per_page=100" --jq length)"
done
# REL-08
./gradlew -q :app:dependencies --configuration releaseRuntimeClasspath > app/build/dependencies.txt
grep -v -E '\((c|\*|n)\)$' app/build/dependencies.txt |
  sed -n -E \
    -e 's/^.*--- .* -> ([^ :]+:[^ :]+):([^ :]+)$/\1@\2/p' -e t \
    -e 's/^.*--- ([^ :]+:[^ :]+).* -> ([^ :]+)$/\1@\2/p' -e t \
    -e 's/^.*--- ([^ :]+:[^ :]+):([^ :]+)$/\1@\2/p' |
  sort -u > app/build/shipped.txt
wc -l < app/build/shipped.txt
xargs -n 60 < app/build/shipped.txt | while read -r batch; do
  gh api -X GET /advisories -f ecosystem=maven -f affects="$(echo "$batch" | tr ' ' ',')" -f per_page=100 \
    --jq '.[] | "\(.ghsa_id) \(.severity) \(.summary)"'
done
# REL-09
t DependencyVerificationTest InstrumentedWorkflowTest
git grep -n -e repositoriesMode -e 'maven {' -e 'url' -- '*.gradle.kts'
git grep -n -E '(\+|latest\.release|latest\.integration|-SNAPSHOT)"|"[[(][0-9]' -- gradle/libs.versions.toml '*.gradle.kts'
# REL-10
awk -v RS='<' '/^issue[[:space:]]/ { security = /category="Security"/; id = $0; sub(/.*[[:space:]]id="/, "", id); sub(/".*/, "", id) }
  security && /^location[[:space:]]/ { file = $0; sub(/.*file="/, "", file); sub(/".*/, "", file); sub(/.*\//, "", file); print id, file }' \
  app/build/reports/lint-results-debug.xml
# REL-11
TAG="$(gh release view --json tagName --jq .tagName)"; echo "$TAG"
git merge-base --is-ancestor "$TAG^{commit}" origin/master && echo "tag on master"
git rev-parse "$TAG^{commit}"
RUN="$(gh run list --workflow release.yml --branch "$TAG" --limit 1 --json databaseId --jq '.[0].databaseId')"
gh run view "$RUN" --json conclusion,headSha --jq '"\(.conclusion) \(.headSha)"'
gh run view "$RUN" --log | grep -o 'Signing certificate matches the previous release: .*'
# REL-12
gh api 'repos/{owner}/{repo}/releases/latest' \
  --jq '"draft=\(.draft) prerelease=\(.prerelease)", (.assets[] | "\(.name) \(.uploader.login) \(.digest)")'
APK="$(gh api 'repos/{owner}/{repo}/releases/latest' --jq '.assets[] | select(.name == "app-release.apk").digest')"
printf '%s  app-release.apk\n' "${APK#sha256:}" | shasum -a 256
# REL-13
TMP="$(mktemp -d)"
PREVIOUS="$(gh release list --exclude-drafts --limit 2 --json tagName --jq '.[1].tagName')"
gh release download "$TAG" --pattern app-release.apk --dir "$TMP/new"
gh release download "$PREVIOUS" --pattern app-release.apk --dir "$TMP/previous"
APKSIGNER="$(ls "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -n 1)" \
  bash .github/scripts/release-cert-check.sh "$TMP/new/app-release.apk" "$TMP/previous/app-release.apk"
# REL-14
gh api 'repos/{owner}/{repo}/environments/release' --jq '.protection_rules[].type'
gh api 'repos/{owner}/{repo}/environments/release/deployment-branch-policies' --jq '.branch_policies[] | "\(.type) \(.name)"'
# REL-15
echo "repository:"; gh secret list --json name --jq '.[].name'
echo "release environment:"; gh secret list --env release --json name --jq '.[].name'
echo "organization:"; gh api 'repos/{owner}/{repo}/actions/organization-secrets' --jq '.secrets[].name'
# REL-16
for id in $(gh api 'repos/{owner}/{repo}/rulesets' --jq '.[] | select(.target == "tag" and .enforcement == "active").id'); do
  gh api "repos/{owner}/{repo}/rulesets/$id" --jq '"\(.name): \(.conditions.ref_name.include) \([.rules[].type])"'
done
# REL-17
gh api 'repos/{owner}/{repo}/immutable-releases' --jq .enabled
# REL-18
gh api 'repos/{owner}/{repo}/actions/permissions/workflow' --jq '"\(.default_workflow_permissions) \(.can_approve_pull_request_reviews)"'
gh api 'repos/{owner}/{repo}/actions/permissions' --jq .sha_pinning_required
# REL-19
gh api 'repos/{owner}/{repo}/branches/master/protection' --jq '"strict=\(.required_status_checks.strict) checks=\(.required_status_checks.contexts) pr=\(.required_pull_request_reviews != null) force=\(.allow_force_pushes.enabled) delete=\(.allow_deletions.enabled)"'
# REL-20
gh api 'repos/{owner}/{repo}' --jq '.security_and_analysis | "\(.secret_scanning.status) \(.secret_scanning_push_protection.status)"'
gh api 'repos/{owner}/{repo}/private-vulnerability-reporting' --jq .enabled
```

| Check | Pass when | Fail when |
|---|---|---|
| REL-01 | `Detect code changes`, `Static checks`, `Unit tests`, `Android lint` and `Debug build` show `success`. `Scope` runs only on pull requests | One of the five shows another result. A skipped job is not a pass |
| REL-02 | No `FAIL` line, and the last line says that `release.yml` keeps its release gates | A `FAIL` line, or a command exits with an error |
| REL-03 | In file order: the keystore is removed with `if: always()`, then the certificate check, `sha256sum` and the publish action | A step is missing, or the removal or the certificate check comes after the publish action |
| REL-04 | The first command prints nothing. The second shows only values read from environment variables | A key file, or a password in a file |
| REL-05 | `security-events` in `codeql.yml`; `issues`, `pull-requests` and `statuses` in the jobs of `instrumented-comment.yml` that run no pull request code; `contents` in the publish job of `release.yml`. `pull_request_target` only in `outsider-scan.yml`, which starts with `permissions: {}` | Another write grant, or another `pull_request_target` |
| REL-06 | The run shows `success`. There are analyses for `/language:java-kotlin` and `/language:actions`, each with no error | A run or an analysis is missing or has an error |
| REL-07 | Each of the three kinds shows `0` | A higher number, or an error |
| REL-08 | The count is above 0, and the query prints no advisory | An advisory line. An error means that the check did not run |
| REL-09 | The test rule holds: every artifact and the Gradle wrapper have a checksum, and the instrumented job checks out the SHA that the acknowledge job reported. The second search prints only the `FAIL_ON_PROJECT_REPOS` line, and the third prints nothing | Another repository, or a moving version |
| REL-10 | Only `UnsafeProtectedBroadcastReceiver`, for the three message receivers. EXP-01 shows the permission of each | Another security issue, or another file |
| REL-11 | The tag is on master. The run shows `success` for the tag commit and logs one certificate line | A part is missing or differs |
| REL-12 | `draft=false prerelease=false`. Two assets, `app-release.apk` and `SHA256SUMS`, both uploaded by `github-actions[bot]`. The last hash equals the digest of `SHA256SUMS`, so that file lists the served APK | Any difference, or a third asset |
| REL-13 | The command prints that the certificate matches, with the digest from REL-11 | Any other result |
| REL-14 | The types include `required_reviewers`. The only policy is `tag v*` | No reviewer, or a branch or another tag pattern |
| REL-15 | No signing secret (`CALLGUARD_`) in the repository or the organization. The four are in the `release` environment | A signing secret outside the environment |
| REL-16 | An active ruleset for `refs/tags/v*` has `creation`, `update` and `deletion` rules | One of the three is missing |
| REL-17 | It prints `true` | It prints `false`: someone can replace a published file |
| REL-18 | `read false`, then `true` | Write access by default, approval by workflows, or actions with no SHA pin |
| REL-19 | `strict=true`, the five checks, `pr=true`, `force=false`, `delete=false` | Any other value |
| REL-20 | `enabled enabled`, then `true` | A part is off |

## Critical paths

| Critical path | Code | Checks | Test or CI evidence |
|---|---|---|---|
| Which calls ring. An emergency call or callback is never held back | `screening/`, `call/` | DEC-01 to DEC-06, EXP-01, REL-01 | DEC-01, DEC-02, REL-01 |
| No text is lost while CallGuard is the default SMS app | `messaging/` | DEC-07 to DEC-11, REL-01 | DEC-07 and REL-01 cover the filter and the receivers. No test writes a text to the phone's message store, so DEC-08 to DEC-11 read the code |
| The name on screen and its source | `identity/`, `contacts/`, `bridge/` | IDN-01 to IDN-05, REL-01 | IDN-01, REL-01 |
| Names, calls and messages stay on the phone. No `INTERNET` permission | `data/`, `prefs/`, the manifest | DAT-01 to DAT-09, REL-01 | DAT-04, REL-01. No test or CI job checks the permissions, so only DAT-01 and DAT-02 do |
| The published APK is the signed one | `release.yml` | REL-02, REL-03, REL-11 to REL-17 | REL-02 (release guard tests), REL-11 (release job) |

## Areas and checks

| Area | Authorization | Input validation | Dependencies and configuration | Scanners and policy | Not checked, and why |
|---|---|---|---|---|---|
| Exported entry points | EXP-01, EXP-03, EXP-04, EXP-05 | EXP-02 | EXP-01, REL-08 | REL-06, REL-07, REL-10 | What a hostile app can do on a phone: needs an attack and a device |
| Screening and filtering | DEC-03, DEC-04, DEC-10, DEC-12 | DEC-01, DEC-02, DEC-06 to DEC-09, DEC-11 | DEC-05, DEC-07 | REL-06, REL-07 | Ringing on a real phone and network: needs a device and a live service |
| Spam classifier and parsers | DEC-12 | PAR-01 to PAR-05 | REL-08, REL-09 | REL-06, REL-07 | Input that no test tries: needs an attack |
| Caller identity | IDN-02 to IDN-05 | IDN-01 | IDN-01 | REL-06, REL-07 | Carrier names and today's WhatsApp notifications: need a live service |
| Data at rest and export | DAT-05, DAT-06, DAT-08, EXP-05 | DAT-09 | DAT-01 to DAT-04 | DAT-07, REL-07, REL-10 | Reading the app's files on a lost or rooted phone: needs a device and an attack |
| CI, release and signing | REL-05, REL-14, REL-15, REL-16, REL-19 | REL-02, REL-03 | REL-04, REL-08, REL-09, REL-11, REL-12, REL-17, REL-18 | REL-01, REL-06, REL-07, REL-10, REL-20 | REL-13 if you cannot download the published APK: needs the live release service |

## What these checks cannot prove

- A pass is not proof that no attack works. No check runs one.
- A test covers the cases that someone wrote. It says nothing about other input.
- A search finds names. Code that does the same thing under another name passes it.
- Ringing, Do Not Disturb and the dialer and SMS roles differ between Android versions and phone makers.
- A carrier chooses the network name, and a WhatsApp user chooses the profile name. No check shows that a name is true.
- WhatsApp can change its notifications. The tests use fixed samples.
- A log call that prints an error prints its message too. DAT-07 cannot tell what that message holds.
- No check measures how often the classifier is right.
- Data on the phone relies on the Android app sandbox and device encryption. The export file is not encrypted.
- A GitHub setting is true only when you read it. An administrator can change it.
- REL-08 covers published advisories for the libraries in the app. It does not cover build tools, test libraries or unknown flaws.

## Report

Write the commit SHA and the date. Then add one row for each check, and one line for each critical path. Keep a report that has a security fail private.

| Check | Result | Evidence or reason |
|---|---|---|
| EXP-01 | pass, fail or not checked | Output, or why you did not run it |

## Keep this page true

When a pull request renames a class, path, job or setting that this page names, change the page in the same pull request. A test class that no longer exists prints no line, so its check fails. For the tests, see [testing](contributing/testing.md).
