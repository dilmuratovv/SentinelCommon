# SentinelCommon

Source shared by SentinelAC, SentinelAD, SentinelAE, SentinelAX-ray and SentinelGuard. It is not a plugin and has no jar
of its own: each plugin repo includes this repo as the git submodule `sentinel-common` and compiles `src/main/java` into
its own jar, so the plugins stay separate jars with no dependency on each other.

- `uz.sentinel.common.config.ConfigUpdate` - brings an old `config.yml` up to date on start.
- `uz.sentinel.common.chunk` - chunk packet rewriting, ray casting and world occlusion (SentinelAE, SentinelAX-ray).
- `uz.sentinel.common.nms.Reflect` - cached reflection over server internals.

Build and test: `mvn -B -ntp clean verify` (Java 21). GPL-3.0.
