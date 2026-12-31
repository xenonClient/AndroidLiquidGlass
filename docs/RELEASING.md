# Releasing to Maven Central

Pushing a version tag makes GitHub Actions (`.github/workflows/publish.yml`) upload
`social.xenon.oss:liquidglass`. The version is the tag itself (`0.1.0`, `0.2.0-rc1`). The
`gradle-maven-publish-plugin` by vanniktech does the upload; the coordinates and the POM are in
`gradle.properties` and `liquidglass/gradle.properties`. `:catalog` is never published.

**The upload stops at VALIDATED** (`mavenCentralAutomaticPublishing=false`). A version that is public
on Central can never be deleted or overwritten, so a person takes the last step: check the contents
under Deployments in the [Central Portal](https://central.sonatype.com/publishing/deployments), then
press **Publish**, or **Drop** if something is wrong.

## Setup, once

The namespace `social.xenon` is already verified in the Central Portal, for Lynx-WebGPU. It covers
`social.xenon.oss`.

The workflow needs these secrets in the repository (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `MAVEN_CENTRAL_USERNAME` | Username of a Portal user token (Account → Generate User Token), not of the login |
| `MAVEN_CENTRAL_PASSWORD` | Password of that token |
| `SIGNING_KEY` | The whole ASCII-armored secret key (`gpg --armor --export-secret-keys <key id>`) |
| `SIGNING_KEY_PASSWORD` | The passphrase of that key |

To make a new signing key:

```sh
gpg --quick-gen-key "xenonClient Release <email>" rsa4096 sign 2y
gpg --keyserver keyserver.ubuntu.com --send-keys <key id>
```

Central looks the public key up on a key server, so it has to be there before the first upload. The
key is RSA because NIST deprecated Ed25519 on 2026-12-30 and disallows signing with it after 2027;
RSA of 2048 bits and more is acceptable through 2028
([timelines](https://csrc.nist.gov/projects/crypto-transitions/timelines)). GnuPG 2.4 has no
post-quantum signatures yet.

## Before the tag

1. Run the tests that need a device; CI does not. See [Tests](../README.md#tests).

   ```sh
   ./gradlew :liquidglass:connectedDebugAndroidTest
   ```

2. Look at what would be uploaded, without a key:

   ```sh
   ./gradlew :liquidglass:publishToMavenLocal -Dmaven.repo.local="$PWD/build/m2" \
     -PVERSION_NAME=0.1.0 -PsignAllPublications=false
   ```

3. Put the new version in the README's installation section.

CI runs the JVM tests and lint before it uploads.

## The tag

```sh
git tag 0.1.0
git push origin 0.1.0
```

Push a tag once. Every push of a tag uploads again: Central rejects a version that is already
public, and otherwise the Portal ends up with two deployments of the same version. If something has
to change after the upload, drop the deployment and release a new version.
