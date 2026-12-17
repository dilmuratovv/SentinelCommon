# SentinelCommon

Source shared by SentinelAD, SentinelAE, SentinelAX-ray and SentinelGuard (SentinelAC keeps its engine's own command and config code). It is not a plugin and has no jar
of its own: each plugin repo includes this repo as the git submodule `sentinel-common` and compiles `src/main/java` into
its own jar, so the plugins stay separate jars with no dependency on each other.

- `uz.sentinel.common.config.ConfigUpdate` - brings an old `config.yml` up to date on start.
- `uz.sentinel.common.config.ConfigMigration` - moves an old `config.yml` to the 3.0.0 layout (`config-version: 3`, `debug`, `messages`), keeping the admin's values and the old file as `config.old.yml`.
- `uz.sentinel.common.Sched` - one scheduler API for Paper and Folia (global, region, entity and async tasks).
- `uz.sentinel.common.Msg` - shared prefix, colours and messages (`messages:` section).
- `uz.sentinel.common.SentinelCommand` - main command with the shared `help`, `version` and `reload` subcommands and `sentinel.<plugin>.<action>` permissions.
- `uz.sentinel.common.chunk` - chunk packet rewriting, ray casting and world occlusion (SentinelAE, SentinelAX-ray).
- `uz.sentinel.common.nms.Reflect` - cached reflection over server internals.

Build and test: `mvn -B -ntp clean verify` (Java 21). GPL-3.0.
