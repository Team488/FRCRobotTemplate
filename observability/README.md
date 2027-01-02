# Robot telemetry

An OpenTelemetry Collector, VictoriaLogs (logs), Prometheus (metrics) and Grafana. The robot code sends to the
collector; you look at Grafana. It is optional: the robot and simulator run fine without it.

Requires a SeriouslyCommonLib release with telemetry support.

## On your laptop, with the simulator

```
cd observability
docker compose up -d
```

Open <http://localhost:3000> and run the simulator. Stop the stack with `docker compose down`. Data is kept until
you add `-v`.

## On the robot's compute box

The box needs no internet once it is set up. One time only, on the box:

- Install Docker Engine 28 or later with the compose plugin, and let your user run `docker` without `sudo`.
- Enable SSH password login, and set the user and password to match `gradle.properties`.
- Give it the name `otel.local`, or set the `OtelEndpoint` robot Preference to its address.

Then, from the project root:

| When | Command | Needs |
|---|---|---|
| Image versions change | `./gradlew fetchObservabilityImages` | internet |
| After fetching | `./gradlew deployObservabilityImages` | connection to the box |
| Configs or dashboards change | `./gradlew deployObservability` | connection to the box |

Only images and files that differ from what is on the box are copied. A changed image is copied whole.

The box's `observabilityHost`, `observabilityPort`, `observabilityUser`, `observabilityPassword` and
`observabilityPlatform` (`linux/arm64`; use `linux/amd64` for an x86 box) are set in `gradle.properties`.
Override one for a single run with `-Pname=value`.

The password is checked into git on purpose, so don't reuse one that protects anything else.

## Dashboards

The files in `grafana/dashboards/` are the source of truth. To change one, edit it in Grafana, save it, then run
`./gradlew exportDashboards` and commit the result. Keep new dashboards in the **Robot** folder or they are not
exported. Unexported edits are overwritten when the file next changes. To export from the box, add
`-PgrafanaUrl=http://otel.local:3000`.

## Before you rely on it

- Anyone on the same network can view and edit dashboards without logging in, and Grafana still has its default
  `admin` / `admin` account. Change that password on the box.
- Viewing Grafana over the field radio may require a port the field allows. Check the current game manual.
- The box needs a correct clock, or recent data can be missing from dashboards.
- Logs and metrics are kept for 30 days.
