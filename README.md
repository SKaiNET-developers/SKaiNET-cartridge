# SKaiNET-cartridge

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![REUSE status](https://api.reuse.software/badge/github.com/SKaiNET-developers/SKaiNET-cartridge)](https://api.reuse.software/info/github.com/SKaiNET-developers/SKaiNET-cartridge)
[![Docs](https://img.shields.io/badge/docs-skainet--developers.github.io-blue)](https://skainet-developers.github.io/SKaiNET-cartridge/)
[![DOI](https://zenodo.org/badge/DOI/10.5281/zenodo.23165734.svg)](https://doi.org/10.5281/zenodo.23165734)

The home of the **cartridge** concept in the [SKaiNET](https://github.com/SKaiNET-developers/SKaiNET)
universe — spec, schemas, runtime ABI, task profiles, and decision log, versioned together.

A *cartridge* is a self-contained, application-agnostic software package that runs one model on
given hardware, with a minimal input→output API any application — in any language — can call.
It is the deployment unit that bridges a SKaiNET model and a real application on real hardware:
`App → Adapter → Cartridge`, where the cartridge is public and HW-native and the adapter is the
app-specific (often closed) glue.

Start with the [MANIFESTO](MANIFESTO.md) (the short front door), then the spec.

> **Project status — normative draft.** Spec v0.6, ABI v0.1. Every section carries a maturity
> tag (*working* / *drafted* / *direction*). Expect the drafted parts to change through ADRs.

## The spec (v0.6)

Rendered documentation: **https://skainet-developers.github.io/SKaiNET-cartridge/**

The source is an [Antora](https://antora.org) component (`skainet-cartridge`), readable directly
as Asciidoc:

- [`index.adoc`](docs/modules/ROOT/pages/index.adoc) — the concept, contract, descriptor,
  integrity/licensing model, consumption modes, open questions
- [`abi.adoc`](docs/modules/ROOT/pages/abi.adoc) — the C Runtime ABI (normative header:
  [`cartridge-abi/include/cartridge_abi.h`](cartridge-abi/include/cartridge_abi.h))
- [`task-profiles.adoc`](docs/modules/ROOT/pages/task-profiles.adoc) — per-task consumer
  contracts (`asr/v1`, `yolo/v1`) and the typed facade
- [`blueprints.adoc`](docs/modules/ROOT/pages/blueprints.adoc) — **new in v0.4**: the open,
  weight-free recipe a cartridge is built from, and *materialization* — how a blueprint plus a
  profile becomes a signed cartridge. Guides:
  [tutorial](docs/modules/ROOT/pages/tutorials/build-cartridge-from-blueprint.adoc),
  [private materialization](docs/modules/ROOT/pages/how-to/materialize-privately.adoc),
  [explanation](docs/modules/ROOT/pages/explanation/blueprint-vs-cartridge.adoc);
  design record: [SKEEP-007](docs/modules/ROOT/pages/skeep/007-cartridge-blueprints.adoc)
- [`threat-model.adoc`](docs/modules/ROOT/pages/threat-model.adoc) — who verifies what, where
- [`roadmap.adoc`](docs/modules/ROOT/pages/roadmap.adoc) — phases 2–5
- [`adr/`](docs/modules/ROOT/pages/adr/index.adoc) — decision log

Worked, runnable examples (JSON schemas, signed example manifests, `verify_manifest.py` /
`sign_manifest.py`) live in [`docs/modules/ROOT/examples/`](docs/modules/ROOT/examples/):

```sh
cd docs/modules/ROOT/examples
python3 verify_manifest.py asr-whisper-tiny-npu.manifest.json \
    publisher-2026-09=demo-keys/publisher.pub
```

## Schemas as a Maven artifact

The JSON Schemas of each released spec version are published to Maven Central, so a cartridge
repository or a tool validates against the released schema without copying files:

```kotlin
testImplementation("sk.ainet.cartridge:cartridge-spec-schemas:0.6.0")
```

The artifact holds resources only. The first two numbers of its version are the spec version, and
the schemas sit under that version on the classpath:

```
sk/ainet/cartridge/spec/0.6/cartridge-descriptor.schema.json
sk/ainet/cartridge/spec/0.6/cartridge-manifest.schema.json
sk/ainet/cartridge/spec/0.6/cartridge-blueprint.schema.json
sk/ainet/cartridge/spec/0.6/materialization-profile.schema.json
sk/ainet/cartridge/spec/0.6/kpi-profile.schema.json
sk/ainet/cartridge/spec/0.6/kpis/asr/v1/kpis.json
```

One release holds one spec version: `0.5.0` has the schemas of v0.5 under `spec/0.5/`. A tool that
checks descriptors of several versions depends on one release per version.

Validate a descriptor against the schema of the `spec_version` it declares.

## Code

- [`cartridge-abi/`](cartridge-abi/) — the ABI header (C, FFI-clean)
- [`cartridge-spec-schemas/`](cartridge-spec-schemas/) — packages the schemas above as the Maven
  artifact; a version tag push (`0.6.0`) publishes it
- [`cartridge-task-profiles/`](cartridge-task-profiles/) — Kotlin Multiplatform module with the
  public task profiles: `asr/v1` (Flow-based core + callback bridge) and `yolo/v1`
  (single-shot), package `sk.ainet.cartridge.profile`

```sh
./gradlew build
```

## Reference cartridges

The spec was extracted from, and is validated against, two working cartridges: a batch
Whisper-tiny cartridge running natively on a vendor NPU (`asr-whisper-tiny-npu`) and a
streaming Moonshine cartridge on ONNX Runtime with VAD inside (`asr-moonshine-ort-cpu`).
Their descriptors and signed manifests are the worked examples; retrofitting both onto the
Runtime ABI is roadmap Phase 3.

## Building the docs locally

```sh
npx --yes antora@3.1 --stacktrace docs/antora-playbook.yml
open docs/build/site/index.html
```

## Contributing

Spec changes go through an ADR in `docs/modules/ROOT/pages/adr/` — see
[CONTRIBUTING.md](CONTRIBUTING.md). This project follows the SKaiNET
[Code of Conduct](CODE_OF_CONDUCT.md).

## Citing

If you reference the cartridge concept, the spec, the runtime ABI, or the task profiles in a
paper or an implementation, please cite this repository. Citation metadata lives in
[`CITATION.cff`](CITATION.cff) (GitHub's *Cite this repository* button exports BibTeX and APA
from it). Ready-to-paste BibTeX:

```bibtex
@misc{skainet_cartridge_spec,
  author       = {Harakal, Michal and {SKaiNET-developers contributors}},
  title        = {{SKaiNET} Cartridge Specification},
  year         = {2026},
  doi          = {10.5281/zenodo.23165734},
  note         = {Specification v0.6, Runtime ABI v0.1. MIT License},
  howpublished = {\url{https://github.com/SKaiNET-developers/SKaiNET-cartridge}}
}
```

When citing a specific normative statement, please include the spec version (the spec is a
living draft; sections carry maturity tags) and, ideally, the commit hash or a tagged release.

## License

MIT — see [LICENSE](LICENSE).
