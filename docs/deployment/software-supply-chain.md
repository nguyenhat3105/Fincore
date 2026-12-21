# Software supply chain security

FINCORE treats dependencies, build automation, container bases and published artifacts as part of the release trust boundary. A successful application test alone is not sufficient to publish a release.

## Controls

- The Gradle Wrapper is validated before builds and dependencies resolve from Maven Central.
- CycloneDX records the resolved runtime dependency graph in JSON and XML.
- Builder and runtime images in `Dockerfile` are pinned by immutable registry digest.
- Trivy runs from a pinned container digest rather than a mutable GitHub Action tag.
- Source, dependency SBOM and release image scans block fixable `CRITICAL` findings.
- Full filesystem and image findings are retained as SARIF and uploaded to GitHub code scanning.
- BuildKit attaches maximal provenance and an image SBOM to the published digest.
- Cosign signs the immutable GHCR digest with the GitHub Actions OIDC identity and immediately verifies it.
- Dependabot proposes weekly Gradle, GitHub Actions and Docker updates.

`HIGH` findings are reported and tracked but are initially non-blocking. This allows a baseline to be established without weakening the `CRITICAL` release gate. Scanner output is evidence, not proof that an artifact is vulnerability-free.

## Generate and inspect the dependency SBOM

```powershell
.\gradlew.bat cyclonedxBom
```

Outputs:

```text
build/reports/cyclonedx-direct/bom.json
build/reports/cyclonedx-direct/bom.xml
```

The CI job requires a CycloneDX document whose root component is `fincore` and whose component list is non-empty. Successful SBOM artifacts are retained for 30 days. The release image also has a separate BuildKit SBOM attestation.

## Scan locally

Build the same candidate that is scanned before publishing:

```powershell
docker build -t fincore:security-local .
docker run --rm `
  -v /var/run/docker.sock:/var/run/docker.sock `
  aquasec/trivy@sha256:ab70a02200597efa04748f210f793936eb647cbcdb0ea69cc30b226d6f5a22c7 `
  image --timeout 15m --severity CRITICAL --ignore-unfixed --exit-code 1 fincore:security-local
```

The pinned scanner is intentionally shared with the Terraform scan. Update it only through a reviewed change that records the new version and digest.

## Verify a published image

Always verify by digest, never only by a mutable tag:

```bash
cosign verify \
  --certificate-identity-regexp \
  '^https://github.com/nguyenhat3105/Fincore/.github/workflows/cd.yml@refs/(heads/main|tags/v.*)$' \
  --certificate-oidc-issuer 'https://token.actions.githubusercontent.com' \
  ghcr.io/nguyenhat3105/fincore@sha256:<digest>
```

The release workflow writes the exact image digest and verification result to its job summary. Deployment inputs must use that immutable digest.

## Respond to a finding

1. Confirm the affected package and whether the vulnerable path exists in FINCORE.
2. Prefer upgrading the direct dependency or pinned base image.
3. Rebuild because a tag update does not change an already published digest.
4. Re-run tests, SBOM generation and all three security gates.
5. Replace deployment references with the newly signed digest.
6. If the old artifact is unsafe, stop deploying it and document its affected digest.

Do not add broad scanner exclusions. A temporary exception must use the [vulnerability exception template](../security/vulnerability-exceptions.md), identify one CVE and package, document mitigation and expire on a specific date.

## Updating pinned inputs

Dependabot proposes base image and action updates. During review, confirm the upstream release, immutable digest or action commit, generated SBOM delta, vulnerability delta and successful signature verification. A tag comment beside an action SHA is documentation only; the SHA is the security boundary.
