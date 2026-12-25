"""Check physical-side isolation and mandatory license metadata for built JARs."""
import pathlib
import tomllib
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
PKG = "io/github/brooswitminecraft/observability/"
LICENSE = (ROOT / "LICENSE").read_bytes()
artifacts = {}
for side in ("server", "client"):
    files = list((ROOT / side / "build/libs").glob(f"sickos-observability-{side}-*.jar"))
    assert len(files) == 1, (side, files)
    with zipfile.ZipFile(files[0]) as z:
        names = set(z.namelist())
        metadata = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())
        assert metadata["license"] == "Apache-2.0"
        assert metadata["mods"][0]["modId"] == "sickosobservability"
        assert z.read("META-INF/LICENSE.txt") == LICENSE
        assert "META-INF/THIRD_PARTY_NOTICES.md" in names
        assert PKG + "ObservabilityApi.class" in names
        artifacts[side] = (metadata["mods"][0]["version"], z.read(PKG + "ObservabilityApi.class"))
        if side == "client":
            assert PKG + "client/ClientStart.class" in names
            assert not any(n.endswith(".jar") or n.startswith(("com/launchdarkly/", "io/opentelemetry/")) for n in names)
            assert not any(n.startswith(PKG + p) for n in names for p in ("TelemetryRuntime", "ObservabilityConfig", "DedicatedServerObservability"))
        else:
            assert PKG + "DedicatedServerObservability.class" in names
            assert PKG + "TelemetryRuntime.class" in names
            assert not any(n.startswith(PKG + "client/") for n in names)
            assert "META-INF/jarjar/metadata.json" in names
        print(f"{side}: same mod ID, correct side, complete license, expected API")
assert artifacts["server"] == artifacts["client"], "API bytes or versions differ across physical sides"
